package com.wizdom13.boostify.shell;

import android.text.TextUtils;

public final class BusyBoxLocator {
    private BusyBoxLocator() {}

    private static final String[] CANDIDATES = new String[] {
        "/data/adb/ksu/bin/busybox",        // KernelSU Next
        "/data/adb/bin/busybox",            // KernelSU (old) / AP
        "/data/adb/magisk/busybox",         // Magisk
        "/magisk/.core/bin/busybox",        // Magisk (legacy)
        "/system/xbin/busybox",
        "/system/bin/busybox",
        "/vendor/bin/busybox"
    };

    /** Returns absolute busybox path or null */
    public static String detect() {
        // 1) Ask the root shell to find it on PATH (but extend PATH first)
        String cmd =
            "PATH=\"$PATH:/data/adb/ksu/bin:/data/adb/bin:/data/adb/magisk:/magisk/.core/bin\"; " +
            "(command -v busybox || which busybox) 2>/dev/null || echo";
        RootShell.Result r = RootShell.run(cmd);
        if (r.code == 0 && !TextUtils.isEmpty(r.stdout().trim())) {
            return r.stdout().trim().split("\\s+")[0];
        }
        // 2) Fallback: probe known absolute paths
        for (String p : CANDIDATES) {
            RootShell.Result t = RootShell.run("test -x '" + p + "' && echo OK || true");
            if (t.code == 0 && t.stdout().contains("OK")) return p;
        }
        return null;
    }

    public static String version(String bbPath) {
        RootShell.Result r = RootShell.run("'" + bbPath + "' | head -1");
        return r.code == 0 ? r.stdout().trim() : "";
    }
}
