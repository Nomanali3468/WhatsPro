package com.wizdom13.boostify.xposed;

import android.content.pm.PackageInstaller;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Client-side blocker: runs in app processes (Play, Aurora, etc.) that call PackageInstaller.
 * Your WppXposed already calls AntiUpdater.hookSession(lpparam) for every process.
 */
public final class AntiUpdater {
    private AntiUpdater() {}

    public static void hookSession(XC_LoadPackage.LoadPackageParam lpparam) {
        // Only client side here; system_server is handled by UpdateBlocker
        if ("android".equals(lpparam.packageName)) return;

        try {
            XposedBridge.hookAllMethods(PackageInstaller.class, "createSession",
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            Object params = (param.args != null && param.args.length > 0) ? param.args[0] : null;
                            if (params == null) return;

                            String pkg = resolveAppPackageName(params);
                            if (pkg == null) return;

                            if ("com.whatsapp".equals(pkg) || "com.whatsapp.w4b".equals(pkg)) {
                                XposedBridge.log("Boostify/AntiUpdater: BLOCK client createSession for " + pkg);
                                // Fail fast on client side so stores think session creation failed
                                param.setThrowable(new java.io.IOException("UPDATE LOCKED BY Boostify"));
                            }
                        }
                    });

            XposedBridge.log("Boostify/AntiUpdater: client hook ready");
        } catch (Throwable t) {
            XposedBridge.log("Boostify/AntiUpdater: client hook failed: " + t);
        }
    }

    // ---- helpers ----
    private static String resolveAppPackageName(Object sessionParams) {
        // Try common AOSP/OEM field names
        for (String f : new String[]{"appPackageName", "mAppPackageName", "mPackageName"}) {
            String v = getFieldAsString(sessionParams, f);
            if (v != null && !v.isEmpty()) return v;
        }
        // Try a getter if OEM modified
        try {
            Object v = XposedHelpers.callMethod(sessionParams, "getAppPackageName");
            if (v != null) {
                String s = String.valueOf(v);
                if (!s.isEmpty()) return s;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String getFieldAsString(Object obj, String name) {
        try {
            Object v = XposedHelpers.getObjectField(obj, name);
            return v == null ? null : v.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
