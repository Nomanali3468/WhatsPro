// app/src/main/java/com/wizdom13/boostify/backup/BackupNaming.java
package com.wizdom13.boostify.backup;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public final class BackupNaming {

    private BackupNaming() {}

    /** e.g. business or regular */
    public static String detectVariant(String targetPackage) {
        return "com.whatsapp.w4b".equals(targetPackage) ? "business" : "regular";
    }

    /** e.g. full, data-only, media-only — you can pass whatever you use internally */
    public static String buildFileName(Context ctx,
                                       String targetPackage,
                                       String scope,
                                       boolean includeMedia) {
        final String variant = detectVariant(targetPackage);

        // Use app version for traceability
        String versionName;
        try {
            versionName = ctx.getPackageManager()
                    .getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (Exception e) {
            versionName = "0";
        }

        // UTC timestamp for perfect lexicographic sorting
        String ts = ZonedDateTime.now(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss'Z'"));

        String base = String.format(
                "Boostify-%s-%s-%s-%s-v%s%s.tar.gz",
                variant,
                targetPackage,
                safe(scope),
                ts,
                safe(versionName),
                includeMedia ? "-media" : ""
        );

        // Make sure we don’t collide (very unlikely, but cheap to guard)
        File dir = getBackupsDir(ctx);
        File f = new File(dir, base);
        int i = 2;
        while (f.exists()) {
            String alt = base.replace(".tar.gz", "-" + i + ".tar.gz");
            f = new File(dir, alt);
            i++;
        }
        return f.getName();
    }

    /** Downloads/Boostify (public) */
    public static File getBackupsDir(Context ctx) {
        File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File root = new File(downloads, "Boostify");
        // Create subfolder for backups (and keep logs separate, if you want)
        File backups = new File(root, "backups");
        if (!backups.exists()) backups.mkdirs();
        return backups;
    }

    private static String safe(String s) {
        // Remove characters that are problematic on FAT/NTFS/ext filesystems
        return s == null ? "" : s.replaceAll("[^A-Za-z0-9._-]+", "-");
    }
}
