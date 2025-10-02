package com.wizdom13.boostify.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import androidx.annotation.Nullable;

import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.R;
import com.wizdom13.boostify.xposed.core.FeatureLoader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Central helper to classify installed WA versions as G/O/R (from string-arrays)
 * and to show a "partially supported" warning for RED entries.
 *
 * Persistence: the 'Don't show again' choice is stored per package+version
 * in the current process' SharedPreferences (i.e., Boostify app or host app).
 * This keeps behavior isolated and avoids cross-package storage issues.
 */
public final class VersionSupport {
    private VersionSupport() {}

    private static final String PREFS = "boostify_red_nag";
    private static final String KEY_PREFIX = "dismissed_"; // dismissed_<pkg>_<version>

    public static void maybeShowRedNagOnAppLaunch(Activity activity) {
        List<RedItem> reds = new ArrayList<>(2);

        RedItem wpp = computeRedItem(activity, FeatureLoader.PACKAGE_WPP);
        if (wpp != null && !isDismissed(activity, wpp)) reds.add(wpp);

        RedItem biz = computeRedItem(activity, FeatureLoader.PACKAGE_BUSINESS);
        if (biz != null && !isDismissed(activity, biz)) reds.add(biz);

        if (!reds.isEmpty()) showDialog(activity, reds);
    }

    // ---------- classification ----------

    @Nullable
    private static RedItem computeRedItem(Context anyCtx, String targetPkg) {
        String ver = getInstalledVersion(anyCtx, targetPkg);
        if (ver == null) return null;

        char flag = classifyVersion(anyCtx, targetPkg, ver);
        if (flag == 'R') {
            String label = (FeatureLoader.PACKAGE_BUSINESS.equals(targetPkg)) ? "WhatsApp Business" : "WhatsApp";
            return new RedItem(targetPkg, ver, label);
        }
        return null;
    }

    /** Return 'G'|'O'|'R'; unknown defaults to 'R' (conservative). */
    public static char classifyVersion(Context anyCtx, String pkg, String versionName) {
        Context moduleCtx = getModuleContext(anyCtx);
        if (moduleCtx == null) moduleCtx = anyCtx;

        String[] items = moduleCtx.getResources().getStringArray(
                FeatureLoader.PACKAGE_BUSINESS.equals(pkg) ? R.array.supported_versions_business
                                    : R.array.supported_versions_wpp);

        for (String raw : items) {
            if (raw == null || raw.length() < 2) continue;
            char flag = Character.toUpperCase(raw.charAt(0));
            String pat = raw.substring(1);
            if (matchesPattern(versionName, pat)) return flag;
        }
        return 'R';
    }

    /** Pattern like "2.25.18.xx" where ".xx" acts as a wildcard suffix. */
    private static boolean matchesPattern(String version, String pattern) {
        if (pattern.endsWith(".xx")) {
            String prefix = pattern.substring(0, pattern.length() - 3); // drop ".xx"
            return version.startsWith(prefix + ".");
        }
        return version.equals(pattern);
    }

    @Nullable
    public static String getInstalledVersion(Context ctx, String packageName) {
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(packageName, 0);
            return (pi != null) ? pi.versionName : null;
        } catch (Exception ignore) {
            return null;
        }
    }

    @Nullable
    private static Context getModuleContext(Context hostCtx) {
        if (BuildConfig.APPLICATION_ID.equals(hostCtx.getPackageName())) {
            return hostCtx;
        }
        try {
            return hostCtx.createPackageContext(
                    BuildConfig.APPLICATION_ID,
                    Context.CONTEXT_IGNORE_SECURITY | Context.CONTEXT_INCLUDE_CODE
            );
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean isDismissed(Context ctx, RedItem item) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getBoolean(KEY_PREFIX + item.pkg + "_" + item.version, false);
    }

    private static void dismiss(Context ctx, List<RedItem> items) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        for (RedItem it : items) {
            ed.putBoolean(KEY_PREFIX + it.pkg + "_" + it.version, true);
        }
        ed.apply();
    }

    private static void showDialog(Activity activity, List<RedItem> reds) {
        if (activity.isFinishing()) return;

        StringBuilder msg = new StringBuilder();
        if (reds.size() == 1) {
            RedItem r = reds.get(0);
            msg.append(r.label).append(" (").append(r.version).append(") ")
               .append("is partially supported by Boostify.\nSome features may not work.");
        } else {
            msg.append("These apps are partially supported by Boostify:\n");
            for (RedItem r : reds) {
                msg.append("• ").append(r.label).append(" (").append(r.version).append(")\n");
            }
            msg.append("\nSome features may not work.");
        }

        new AlertDialog.Builder(activity)
                .setTitle("Partially supported version")
                .setMessage(msg.toString())
                .setPositiveButton(android.R.string.ok, (d, w) -> d.dismiss())
                .setCancelable(true)
                .show();
    }

    // simple tuple
    private static final class RedItem {
        final String pkg, version, label;
        RedItem(String pkg, String version, String label) {
            this.pkg = pkg; this.version = version; this.label = label;
        }
    }
}
