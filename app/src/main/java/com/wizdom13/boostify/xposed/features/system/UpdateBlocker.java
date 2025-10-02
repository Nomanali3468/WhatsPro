package com.wizdom13.boostify.xposed.features.system;

import androidx.annotation.NonNull;

import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.xposed.core.Feature;
import com.wizdom13.boostify.util.PrefsCompat;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * Hardened Update Blocker (store-agnostic).
 *
 * Runs from FeatureLoader.doHook() in ANY process where the module is injected.
 * - In system_server (android): hooks PackageInstallerService#createSession and PackageInstallerSession#commit/commitTransferred
 * - In app processes (Play, Aurora, etc.): hooks android.content.pm.PackageInstaller#createSession
 *
 * Prefs read (package: BuildConfig.APPLICATION_ID, file: PrefsCompat.PREFS_NAME):
 *   - block_updates_whatsapp (boolean, default true)
 *   - block_updates_whatsapp_business (boolean, default true)
 *   - block_updates_extra_packages (string CSV)
 *   - block_updates_temp_until (long millis: if now < this → allow temporarily)
 */
public final class UpdateBlocker extends Feature {

    private static final String TAG = "Boostify/UpdateBlocker";

    private static final Set<String> DEFAULT_BLOCKED = new HashSet<>(Arrays.asList(
            "com.whatsapp",            // WhatsApp
            "com.whatsapp.w4b"         // WhatsApp Business
    ));

    private static final AtomicBoolean sInstalled = new AtomicBoolean(false);

    public UpdateBlocker(@NonNull ClassLoader classLoader, @NonNull XSharedPreferences preferences) {
        super(classLoader, preferences);
    }

    @NonNull @Override public String getPluginName() { return "Update Guard"; }

    @Override
    public void doHook() throws Throwable {
        XposedBridge.log("Boostify/UpdateBlocker: doHook entry");
        if (!sInstalled.compareAndSet(false, true)) return;

        // Ensure prefs are visible from this process (esp. system_server)
        try {
            XSharedPreferences sysPrefs = new XSharedPreferences(BuildConfig.APPLICATION_ID, PrefsCompat.PREFS_NAME);
            sysPrefs.makeWorldReadable();
            prefs.makeWorldReadable();
            prefs.reload();
        } catch (Throwable ignored) {}

        // Try server-side hooks
        boolean serverOk = hookServerSide(classLoader);
        // Always try client-side too
        boolean clientOk = hookClientSide();

        XposedBridge.log(TAG + ": init serverOk=" + serverOk + " clientOk=" + clientOk);
    }

    // ===================== SERVER SIDE (system_server) =====================
    private boolean hookServerSide(ClassLoader cl) {
        boolean ok = false;
        ok |= hookPackageInstallerService_createSession(cl);
        ok |= hookPackageInstallerSession_commit(cl);
        ok |= hookPackageInstallerSession_commitTransferred(cl);
        return ok;
    }

    private boolean hookPackageInstallerService_createSession(ClassLoader cl) {
        try {
            final Class<?> service = Class.forName("com.android.server.pm.PackageInstallerService", false, cl);
            XposedBridge.hookAllMethods(service, "createSession", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object sessionParams = findSessionParams(param.args);
                        String pkg = resolveAppPackageName(sessionParams);
                        if (pkg == null) return;
                        if (!shouldBlock(pkg)) return;
                        XposedBridge.log(TAG + ": BLOCK server createSession for " + pkg);
                        param.setThrowable(new SecurityException("Boostify: updates blocked for " + pkg));
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + " server createSession error: " + t);
                    }
                }
            });
            XposedBridge.log(TAG + ": server hook ready (createSession)");
            return true;
        } catch (Throwable t) {
            // Not in system_server or class name moved
            return false;
        }
    }

    private boolean hookPackageInstallerSession_commit(ClassLoader cl) {
        try {
            final Class<?> session = Class.forName("com.android.server.pm.PackageInstallerSession", false, cl);
            XposedBridge.hookAllMethods(session, "commit", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        String pkg = resolveSessionPackageName(param.thisObject);
                        if (pkg == null || !shouldBlock(pkg)) return;
                        XposedBridge.log(TAG + ": BLOCK server commit for " + pkg);
                        try { XposedHelpers.callMethod(param.thisObject, "abandon"); } catch (Throwable ignored) {}
                        param.setResult(null);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + " server commit error: " + t);
                    }
                }
            });
            XposedBridge.log(TAG + ": server hook ready (commit)");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean hookPackageInstallerSession_commitTransferred(ClassLoader cl) {
        try {
            final Class<?> session = Class.forName("com.android.server.pm.PackageInstallerSession", false, cl);
            XposedBridge.hookAllMethods(session, "commitTransferred", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        String pkg = resolveSessionPackageName(param.thisObject);
                        if (pkg == null || !shouldBlock(pkg)) return;
                        XposedBridge.log(TAG + ": BLOCK server commitTransferred for " + pkg);
                        try { XposedHelpers.callMethod(param.thisObject, "abandon"); } catch (Throwable ignored) {}
                        param.setResult(null);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + " server commitTransferred error: " + t);
                    }
                }
            });
            XposedBridge.log(TAG + ": server hook ready (commitTransferred)");
            return true;
        } catch (Throwable t) {
            return false; // method not present on all builds
        }
    }

    // ===================== CLIENT SIDE (store apps) =====================
    private boolean hookClientSide() {
        try {
            final Class<?> pkgInstaller = Class.forName("android.content.pm.PackageInstaller");
            XposedBridge.hookAllMethods(pkgInstaller, "createSession", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object sessionParams = (param.args != null && param.args.length > 0) ? param.args[0] : null;
                        String pkg = resolveAppPackageName(sessionParams);
                        if (pkg == null || !shouldBlock(pkg)) return;
                        // Client side: throw IOException so callers think session failed to create
                        XposedBridge.log(TAG + ": BLOCK client createSession for " + pkg);
                        param.setThrowable(new java.io.IOException("Boostify: updates blocked for " + pkg));
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + " client createSession error: " + t);
                    }
                }
            });
            XposedBridge.log(TAG + ": client hook ready (PackageInstaller#createSession)");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // ===================== HELPERS =====================
    /** Try to find a SessionParams-like object in a method arg array. */
    private static Object findSessionParams(Object[] args) {
        if (args == null) return null;
        for (Object a : args) {
            if (a == null) continue;
            String name = a.getClass().getName();
            if (name != null && (name.endsWith("PackageInstaller$SessionParams") || name.endsWith("SessionParams"))) {
                return a;
            }
        }
        return null;
    }

    /** Resolve PackageInstaller.SessionParams.appPackageName across OS/OEM variants. */
    private static String resolveAppPackageName(Object sessionParams) {
        if (sessionParams == null) return null;
        // Try standard field names
        for (String f : new String[]{"appPackageName", "mAppPackageName", "mPackageName"}) {
            try {
                Object v = XposedHelpers.getObjectField(sessionParams, f);
                if (v instanceof CharSequence) {
                    String s = v.toString();
                    if (!s.isEmpty()) return s;
                }
            } catch (Throwable ignored) {}
        }
        // Try a getter (OEMs sometimes add one)
        try {
            Object v = XposedHelpers.callMethod(sessionParams, "getAppPackageName");
            if (v != null) {
                String s = String.valueOf(v);
                if (!s.isEmpty()) return s;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    /** Resolve target package name from a PackageInstallerSession instance across Android versions. */
    private static String resolveSessionPackageName(Object session) {
        if (session == null) return null;
        try {
            Object params = getFieldIfExists(session, "params");
            if (params == null) params = getFieldIfExists(session, "mParams");
            String pkg = resolveAppPackageName(params);
            if (pkg != null) return pkg;
        } catch (Throwable ignored) {}
        try {
            String pkg2 = (String) getFieldIfExists(session, "mPackageName");
            if (pkg2 != null && !pkg2.isEmpty()) return pkg2;
        } catch (Throwable ignored) {}
        return null;
    }

    private boolean shouldBlock(String pkg) {
        if (pkg == null) return false;
        String p = pkg.toLowerCase(Locale.ROOT).trim();
        // Temporary allow window?
        long now = System.currentTimeMillis();
        long tempUntil = 0L;
        try {
            prefs.reload();
            try {
                tempUntil = prefs.getLong("block_updates_temp_until", 0L);
            } catch (Throwable ignored) {
                try {
                    String s = prefs.getString("block_updates_temp_until", "0");
                    if (s != null && !s.isEmpty()) tempUntil = Long.parseLong(s);
                } catch (Throwable ignored2) {}
            }
        } catch (Throwable ignored) {}
        if (now < tempUntil) return false;

        boolean wa = true, w4b = true;
        try {
            wa  = prefs.getBoolean("block_updates_whatsapp", true);
            w4b = prefs.getBoolean("block_updates_whatsapp_business", true);
        } catch (Throwable ignored) {}

        Set<String> blocked = new HashSet<>(DEFAULT_BLOCKED);
        if (!wa)  blocked.remove("com.whatsapp");
        if (!w4b) blocked.remove("com.whatsapp.w4b");

        // CSV extras
        try {
            String extra = prefs.getString("block_updates_extra_packages", "");
            if (extra != null && !extra.trim().isEmpty()) {
                for (String s : extra.split(",")) {
                    String e = s.trim().toLowerCase(Locale.ROOT);
                    if (!e.isEmpty()) blocked.add(e);
                }
            }
        } catch (Throwable ignored) {}

        return blocked.contains(p);
    }

    private static Object getFieldIfExists(Object obj, String name) {
        if (obj == null) return null;
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null) { f.setAccessible(true); return f.get(obj); }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Field findField(Class<?> cls, String name) {
        Class<?> c = cls;
        while (c != null) {
            try { return c.getDeclaredField(name); }
            catch (NoSuchFieldException ignored) { c = c.getSuperclass(); }
        }
        return null;
    }
}