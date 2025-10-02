package com.wizdom13.boostify.util;

import android.content.Context;
import android.os.Build;
import android.system.Os;

import java.io.File;

public final class PrefsCompat {
    public static final String PREFS_NAME = "boostify_prefs";

    private PrefsCompat() {}

    /** Ensure the shared prefs XML is readable by system_server (user 0), across reboots. */
    public static void ensureWorldReadable(Context ctx) {
        try {
            // 1) Move prefs to Device Protected Storage so system_server can see them early & reliably
            Context dp = ctx.createDeviceProtectedStorageContext();
            // Move only once; call is cheap if already moved
            dp.moveSharedPreferencesFrom(ctx, PREFS_NAME);

            // 2) Touch the file to ensure it exists (no-ops if already there)
            dp.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getAll();

            // 3) Set world-readable (0644) on the XML
            File spDir = new File(dp.getApplicationInfo().dataDir, "shared_prefs");
            File xml = new File(spDir, PREFS_NAME + ".xml");
            if (xml.exists()) {
                // Java fallback
                //noinspection ResultOfMethodCallIgnored
                xml.setReadable(true, /*ownerOnly*/ false);
                // Stronger (POSIX) mode if available
                if (Build.VERSION.SDK_INT >= 21) {
                    try { Os.chmod(xml.getAbsolutePath(), 0644); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {
            // Avoid crashing UI if FS is not accessible yet; UpdateBlocker also calls makeWorldReadable/reload
        }
    }
}
