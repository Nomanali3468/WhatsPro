package com.wizdom13.boostify.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import com.wizdom13.boostify.backup.BackupNaming;

import com.wizdom13.boostify.R;
import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.shell.BusyBoxLocator;
import com.wizdom13.boostify.App;
import com.wizdom13.boostify.activities.TargetPackageChooserActivity;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Foreground service that performs WhatsApp backups/restores using BusyBox tar.
 * - Uses BusyBox provided by KernelSU/Magisk (no bundled binaries).
 * - Extends PATH under su so applets resolve.
 * - Sends local broadcasts so the UI can show/hide a progress row.
 */
public class BackupRestoreService extends Service {

    /* ======================= PUBLIC API (actions/extras) ======================= */

    public static final String ACTION_BACKUP  = BuildConfig.APPLICATION_ID + ".BACKUP";
    public static final String ACTION_RESTORE = BuildConfig.APPLICATION_ID + ".RESTORE";

    // Progress/status broadcast for the fragment's spinner
    public static final String ACTION_STATUS = BuildConfig.APPLICATION_ID + ".BR_STATUS";
    public static final String EXTRA_STATE   = "state"; // "start_backup", "finish_backup", "error_backup", etc.

    // Inputs
    public static final String EXTRA_INCLUDE_MEDIA = "include_media";       // boolean
    public static final String EXTRA_BACKUP_OUT    = "backup_out_path";     // optional String full path; if missing we auto-name
    public static final String EXTRA_RESTORE_FILE  = "restore_file_path";   // String full path of .tar.gz to restore

    private static final int NOTIF_ID = 11;
    private static final String CH_ID = "backup_restore_ch";

    public static final String EXTRA_TARGET_PACKAGE = BuildConfig.APPLICATION_ID + ".EXTRA_TARGET_PACKAGE";

    // PATH additions for KernelSU/Magisk busybox bins
    private static final String PATH_EXT =
            "/data/adb/ksu/bin:/data/adb/bin:/data/adb/magisk:/magisk/.core/bin";

    @Nullable
    private Intent lastStartIntent;

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        lastStartIntent = intent;
        if (intent == null || intent.getAction() == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        // Keep a small foreground notif while running
        startForeground(
                NOTIF_ID,
                new NotificationCompat.Builder(this, CH_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle(getString(R.string.br_notif_backup)) // "Backup & Restore"
                        .setContentText("Running…")
                        .setOngoing(true)
                        .build()
        );

        final String action = intent.getAction();
        new Thread(() -> {
            boolean ok = false;
            try {
                if (ACTION_BACKUP.equals(action)) {
                    boolean includeMedia = intent.getBooleanExtra(EXTRA_INCLUDE_MEDIA, false);
                    String out = intent.getStringExtra(EXTRA_BACKUP_OUT);
                    sendStatus("start_backup");
                    ok = doBackup(includeMedia, out);
                    sendStatus(ok ? "finish_backup" : "error_backup");
                } else if (ACTION_RESTORE.equals(action)) {
                    String zip = intent.getStringExtra(EXTRA_RESTORE_FILE);
                    sendStatus("start_restore");
                    ok = doRestore(zip);
                    sendStatus(ok ? "finish_restore" : "error_restore");
                }
            } finally {
                // Leave a small toast-like notification and exit
                stopForeground(false);
                stopSelf(startId);
            }
        }).start();

        return START_NOT_STICKY;
    }

    @Nullable @Override public IBinder onBind(Intent intent) { return null; }

    /* ======================= BACKUP ======================= */

    private boolean doBackup(boolean includeMedia, @Nullable String outPath) {
        File logsDir = getPublicLogsDir();
        File log = new File(logsDir, "backup-restore.log");

        String bb = BusyBoxLocator.detect();
        if (bb == null) {
            logln(log, "BACKUP: BusyBox not found (tar missing) → abort");
            notifySmall("Backup", "BusyBox not found (KernelSU/Magisk).");
            return false;
        }

        String pkg = pickInstalledPackage();
        if (pkg == null) {
            logln(log, "BACKUP: Neither com.whatsapp nor com.whatsapp.w4b found → abort");
            notifySmall("Backup", "WhatsApp not found.");
            return false;
        }
        String mediaDir = detectMediaDir();

        // Auto-name output if not provided (uses BackupNaming)
        String scope = (includeMedia && mediaDir != null) ? "full" : "data-only";
        String fileName = BackupNaming.buildFileName(
                this,      // Service is a Context
                pkg,       // "com.whatsapp" or "com.whatsapp.w4b"
                scope,
                includeMedia
        );
        File outDir  = BackupNaming.getBackupsDir(this);
        File outFile = new File(outDir, fileName);

        String appDir   = "/data/data/" + pkg;

        // Build tar command (include media if directory exists)
        String outEsc   = shq(outFile.getAbsolutePath());
        String appEsc   = shq(appDir);
        String mediaEsc = mediaDir != null ? shq(mediaDir) : null;

        String cmd;
        if (includeMedia && mediaEsc != null) {
            cmd = "set -e; "
                + "PATH=\"$PATH:" + PATH_EXT + "\"; "
                + shq(bb) + " mkdir -p " + shq(outFile.getParentFile().getAbsolutePath()) + "; "
                + // pack app + media into one archive by switching -C (safe, root-level files)
                shq(bb) + " tar -czf " + outEsc + " -C " + appEsc + " . -C " + mediaEsc + " .";
        } else {
            cmd = "set -e; "
                + "PATH=\"$PATH:" + PATH_EXT + "\"; "
                + shq(bb) + " mkdir -p " + shq(getPublicBoostifyDir().getAbsolutePath()) + "; "
                + shq(bb) + " tar -czf " + outEsc + " -C " + appEsc + " .";
        }

        // Optional: quiesce app before reading files
        String pre = "cmd=\"am force-stop " + pkg + " || true\"; " +
                     "su -c \"$cmd\" || true; ";
        int rc = sh(buildSuCmd(pre + cmd));

        boolean ok = (rc == 0);
        if (ok) {
            logln(log, "BACKUP OK -> " +  outFile.getAbsolutePath());
            notifySmall("Backup", "Finished.");
        } else {
            logln(log, "BACKUP FAIL -> " +  outFile.getAbsolutePath() + " (rc=" + rc + ")");
            notifySmall("Backup", "Failed. See logs.");
        }
        return ok;
    }

    /* ======================= RESTORE ======================= */

    private boolean doRestore(@Nullable String zipPath) {
        File logsDir = getPublicLogsDir();
        File log = new File(logsDir, "backup-restore.log");

        String bb = BusyBoxLocator.detect();
        if (bb == null) {
            logln(log, "RESTORE: BusyBox not found (tar missing) → abort");
            notifySmall("Restore", "BusyBox not found (KernelSU/Magisk).");
            return false;
        }
        if (zipPath == null || zipPath.trim().isEmpty()) {
            logln(log, "RESTORE: No file path provided → abort");
            notifySmall("Restore", "No backup selected.");
            return false;
        }

        String pkg = pickInstalledPackage();
        if (pkg == null) {
            logln(log, "RESTORE: WhatsApp not installed → abort");
            notifySmall("Restore", "WhatsApp not found.");
            return false;
        }

        String appDir   = "/data/data/" + pkg;

        // Extract into app dir
        String zipEsc = shq(zipPath);
        String appEsc = shq(appDir);

        String cmd = "set -e; "
                + "PATH=\"$PATH:" + PATH_EXT + "\"; "
                + "pm clear " + pkg + " >/dev/null 2>&1 || true; "
                + "am force-stop " + pkg + " || true; "
                + "mkdir -p " + appEsc + "; "
                + "cd " + appEsc + " && " + "tar -xzf " + zipEsc + "; "
                + // fix ownership (best-effort)
                "uid=$(cmd package resolve-uid " + pkg + " | awk '{print $NF}' || true); "
                + "[ -n \"$uid\" ] && chown -R $uid:$uid " + appEsc + " || true; ";

        int rc = sh(buildSuCmd(cmd));
        boolean ok = (rc == 0);
        if (ok) {
            logln(log, "RESTORE OK <- " + zipPath);
            notifySmall("Restore", "Finished.");
        } else {
            logln(log, "RESTORE FAIL <- " + zipPath + " (rc=" + rc + ")");
            notifySmall("Restore", "Failed. See logs.");
        }
        return ok;
    }

    /* ======================= KERNELSU / SU HELPERS ======================= */

    /** Returns a full shell line to pass to sh -c, preferring global mount namespace. */
    private String buildSuCmd(String innerCmd) {
        // Always extend PATH to include KernelSU/Magisk bins
        String env = "PATH=\"$PATH:" + PATH_EXT + "\"; " + innerCmd;

        if (trySu("su --mount-master -c true")) return "su --mount-master -c " + shq(env);
        if (trySu("su -mm -c true"))            return "su -mm -c " + shq(env);
        if (trySu("su -M -c true"))             return "su -M -c " + shq(env);
        return "su -c " + shq(env);
    }

    private boolean trySu(String cmd) {
        try { return sh(cmd) == 0; } catch (Exception ignored) { return false; }
    }

    private int sh(String fullCmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"sh","-c", fullCmd});
            return p.waitFor();
        } catch (Exception e) {
            return 1;
        }
    }

    /* ======================= NOTIFICATIONS / STATUS ======================= */

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel ch = new NotificationChannel(
                CH_ID,
                getString(R.string.br_channel_name),
                NotificationManager.IMPORTANCE_LOW
        );
        ch.setDescription(getString(R.string.br_channel_desc));
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(ch);
    }

    private void notifySmall(String title, String text) {
        Notification n = new NotificationCompat.Builder(this, CH_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .build();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.notify((int) System.currentTimeMillis(), n);
    }

    private void sendStatus(String state) {
        try {
            Intent i = new Intent(ACTION_STATUS).putExtra(EXTRA_STATE, state);
            i.setPackage(getPackageName()); // deliver inside app only
            sendBroadcast(i);
        } catch (Throwable ignored) {}
    }

    /* ======================= PATHS / LOGGING ======================= */

    private static File getPublicBoostifyDir() {
        File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File dir = new File(dl, "Boostify");
        if (!dir.exists() && !dir.mkdirs()) {
            try {
                Runtime.getRuntime().exec(new String[]{"sh","-c",
                        "su -c mkdir -p " + "'" + dir.getAbsolutePath().replace("'", "'\"'\"'") + "'"}).waitFor();
            } catch (Exception ignored) {}
        }
        return dir;
    }

    private static File getPublicLogsDir() {
        File dir = new File(getPublicBoostifyDir(), "logs");
        if (!dir.exists()) {
            if (!dir.mkdirs()) {
                try {
                    Runtime.getRuntime().exec(new String[]{"sh","-c",
                            "su -c mkdir -p " + "'" + dir.getAbsolutePath().replace("'", "'\"'\"'") + "'"}).waitFor();
                } catch (Exception ignored) { }
            }
        }
        return dir;
    }

    private void logln(File logFile, String out) {
        try {
            File p = logFile.getParentFile();
            if (p != null && !p.exists()) p.mkdirs();
            try (FileWriter w = new FileWriter(logFile, true)) {
                w.write(out); w.write('\n');
                return;
            }
        } catch (Exception ignored) { }
        String pathEsc = logFile.getAbsolutePath().replace("'", "'\"'\"'");
        String cmd = "su -c \"cat >> '" + pathEsc + "' <<'__EOF__'\n" + out + "\n__EOF__\"";
        try {
            Runtime.getRuntime().exec(new String[]{"sh","-c", cmd}).waitFor();
        } catch (Exception ignored) { }
    }

    /* ======================= SMALL HELPERS ======================= */

    @Nullable
    private String pickInstalledPackage() {
        // Prefer the user’s saved choice from the preferences screen
        String saved = getSharedPreferences("br", MODE_PRIVATE).getString("br_pref_target_pkg", null);
        if (isValidPkg(saved)) return saved;

        boolean hasWA  = (sh(buildSuCmd("test -d /data/data/com.whatsapp")) == 0);
        boolean hasW4B = (sh(buildSuCmd("test -d /data/data/com.whatsapp.w4b")) == 0);

        if (hasWA && !hasW4B)  return "com.whatsapp";
        if (!hasWA && hasW4B)  return "com.whatsapp.w4b";
        if (!hasWA && !hasW4B) return null;

        // If both installed and nothing saved, you *could* default to WA
        // but since the UI sets it, this case should be rare:
        return "com.whatsapp";
    }

    private static boolean isValidPkg(@Nullable String p) {
        return "com.whatsapp".equals(p) || "com.whatsapp.w4b".equals(p);
    }

    /** Returns media dir if present (WhatsApp or WhatsApp Business), else null. */
    @Nullable
    private String detectMediaDir() {
        String p1 = "/sdcard/WhatsApp/Media";
        String p2 = "/sdcard/WhatsApp Business/Media";
        if (sh(buildSuCmd("test -d " + shq(p1))) == 0) return p1;
        if (sh(buildSuCmd("test -d " + shq(p2))) == 0) return p2;
        return null;
    }

    /** Shell single-quote escaping. */
    private static String shq(String s) {
        return "'" + (s == null ? "" : s.replace("'", "'\"'\"'")) + "'";
    }
}
