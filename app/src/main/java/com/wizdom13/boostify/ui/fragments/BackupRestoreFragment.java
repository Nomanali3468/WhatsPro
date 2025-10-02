package com.wizdom13.boostify.ui.fragments;

import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.FileObserver;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.Manifest;
import android.content.pm.PackageManager;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.graphics.Color;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.preference.CheckBoxPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.TwoStatePreference;
import androidx.core.content.ContextCompat;
import androidx.preference.ListPreference;

import com.wizdom13.boostify.R;
import com.wizdom13.boostify.services.BackupRestoreService;
import com.wizdom13.boostify.shell.BusyBoxLocator;
import com.wizdom13.boostify.ui.fragments.base.BasePreferenceFragment;
import com.wizdom13.boostify.backup.BackupNaming;
import com.wizdom13.boostify.App;

import java.io.BufferedWriter;
import java.io.File;
import java.io.OutputStreamWriter;
import java.text.DateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BackupRestoreFragment extends BasePreferenceFragment {

    // Environment section
    private static final String KEY_ENV_CAT   = "env_category";
    private static final String KEY_ENV       = "env_status";
    private static final String KEY_REDETECT  = "pref_redetect_busybox";
    private static final String[] LEGACY_INSTALL_KEYS = new String[] {
            "install_helper", "install_tools", "busybox_install"
    };

    // Existing XML keys
    private static final String KEY_INCLUDE_MEDIA    = "pref_include_media";
    private static final String KEY_BACKUP_NOW_GUESS = "pref_backup_now";
    private static final String KEY_RESTORE_MODE     = "pref_restore_mode";
    private static final String KEY_CAT_CONTROLS     = "cat_controls";
    private static final String KEY_CAT_BACKUPS      = "cat_backups";

    // Progress + delete-all
    private static final String KEY_PROGRESS   = "pref_progress";
    private static final String KEY_DELETE_ALL = "pref_delete_all_backups";
    private static final String KEY_TARGET_PKG = "pref_target_package";


    private static final int REQ_POST_NOTIFS = 1001;

    private Preference envPref;
    private Preference reDetectPref;
    private CheckBoxPreference includeMediaPref;
    private Preference backupNowPref;
    private TwoStatePreference restoreModePref;
    private PreferenceCategory backupsCat;
    private PreferenceCategory controlsCat;
    private Preference targetPkgPref;

    // Progress row (created/removed dynamically when needed)
    private ProgressPreference progressPref;
    // Delete-all row
    private Preference deleteAllPref;

    // File list watcher
    private FileObserver observer;


    // Receiver: only reacts to explicit start/finish/error states (plus progress extras)
    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null || !BackupRestoreService.ACTION_STATUS.equals(intent.getAction())) return;
            String state = intent.getStringExtra(BackupRestoreService.EXTRA_STATE);
            if (TextUtils.isEmpty(state)) state = "";

            // If service sent progress or message, update the bar (creates row if needed)
            boolean progressed = updateProgressFromIntent(intent, state);

            switch (state) {
                case "start_backup":
                case "start_restore":
                case "start_delete_all":
                    if (!progressed) showProgress(state);
                    break;

                case "finish_backup":
                case "finish_restore":
                case "finish_delete_all":
                    hideProgress();
                    loadBackups();
                    break;

                default:
                    if (state.startsWith("error_")) {
                        hideProgress();
                        Toast.makeText(requireContext(), "Operation failed. Check logs.", Toast.LENGTH_LONG).show();
                    }
                    // ignore anything else so we never show a spinner on idle
            }
        }
    };

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(R.xml.preference_backup_restore, rootKey);

        // Hook existing rows
        includeMediaPref = findPreference(KEY_INCLUDE_MEDIA);
        backupNowPref = findPreference(KEY_BACKUP_NOW_GUESS);
        if (backupNowPref == null) {
            backupNowPref = findPreferenceByTitle(getString(R.string.br_backup_now_title));
        }
        if (backupNowPref != null) {
            backupNowPref.setOnPreferenceClickListener(p -> { startBackupNow(); return true; });
        }
        restoreModePref = findPreference(KEY_RESTORE_MODE);
        backupsCat = findPreference(KEY_CAT_BACKUPS);
        controlsCat = findPreference(KEY_CAT_CONTROLS);
        setupTargetPackagePref();

        // Environment section at top
        PreferenceScreen screen = getPreferenceScreen();
        PreferenceCategory envCat = new PreferenceCategory(screen.getContext());
        envCat.setKey(KEY_ENV_CAT);
        envCat.setTitle("Environment");
        envCat.setOrder(Integer.MIN_VALUE);
        screen.addPreference(envCat);

        envPref = new Preference(screen.getContext());
        envPref.setKey(KEY_ENV);
        envPref.setTitle("System status");
        envPref.setSelectable(false);
        envPref.setSummary("Checking…");
        envPref.setOrder(Integer.MIN_VALUE + 1);
        envCat.addPreference(envPref);

        reDetectPref = new Preference(screen.getContext());
        reDetectPref.setKey(KEY_REDETECT);
        reDetectPref.setTitle("Re-detect BusyBox");
        reDetectPref.setSummary("Find BusyBox provided by KernelSU/Magisk and refresh status");
        reDetectPref.setOnPreferenceClickListener(p -> {
            String path = BusyBoxLocator.detect();
            Toast.makeText(requireContext(),
                    path != null ? ("BusyBox found at:\n" + path) : "BusyBox not found (via root PATH)",
                    Toast.LENGTH_LONG).show();
            refreshEnvironmentRow();
            return true;
        });
        envCat.addPreference(reDetectPref);

        // Controls category (do NOT add progress row now; we add/remove it dynamically)
        if (controlsCat == null) {
            controlsCat = new PreferenceCategory(screen.getContext());
            controlsCat.setKey(KEY_CAT_CONTROLS);
            controlsCat.setTitle("Controls");
            screen.addPreference(controlsCat);
        }

        // Hide legacy "install helper" duplicates, if any
        hideLegacyInstallerDuplicates();

        // Initial list
        loadBackups();
    }

    @Override
    public void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(BackupRestoreService.ACTION_STATUS);
        if (Build.VERSION.SDK_INT >= 33) {
            requireContext().registerReceiver(statusReceiver, f, Context.RECEIVER_EXPORTED);
        } else {
            requireContext().registerReceiver(statusReceiver, f);
        }
        startWatchingBackupsDir();
    }

    @Override
    public void onStop() {
        super.onStop();
        try { requireContext().unregisterReceiver(statusReceiver); } catch (Throwable ignored) {}
        stopWatchingBackupsDir();
    }

    @Override
    public void onResume() {
        super.onResume();
        ensureStorageAccessThenLoadBackups();        
        refreshEnvironmentRow();
        loadBackups();
    }

    /** Start backup */
    private void startBackupNow() {
        // 1) Ask for notifications permission on API 33+
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIFS);
                Toast.makeText(requireContext(), "Please allow notifications and tap Backup again.", Toast.LENGTH_LONG).show();
                return;
            }
        }

        boolean include = includeMediaPref != null && includeMediaPref.isChecked();
        String target = getSavedTargetPkg(); // may be null if none installed

        Intent intent = new Intent(requireContext(), BackupRestoreService.class)
                .setAction(BackupRestoreService.ACTION_BACKUP)
                .putExtra(BackupRestoreService.EXTRA_INCLUDE_MEDIA, include);

        if (target != null) {
            intent.putExtra(BackupRestoreService.EXTRA_TARGET_PACKAGE, target);
        }        

        showProgress("start_backup"); // show immediately

        if (Build.VERSION.SDK_INT >= 26) {
            requireContext().startForegroundService(intent);
        } else {
            requireContext().startService(intent);
        }
        Toast.makeText(requireContext(), getString(R.string.br_backup_now_title), Toast.LENGTH_SHORT).show();
    }

    /** Populate list (+ Delete All row when files exist) */
    private void loadBackups() {
        if (backupsCat == null) return;
        backupsCat.removeAll();

        File dir = getBackupsDir();
        String backupVariant = (App.isOriginalPackage()) ? "Boostify-" : "Boostify-business";
        File[] files = (dir != null && dir.isDirectory())
                ? dir.listFiles(f -> f.isFile()
                        && f.getName().startsWith(backupVariant)
                        && f.getName().endsWith(".tar.gz"))
                : null;

        if (files != null && files.length > 0) {
            long total = 0L; for (File f : files) total += f.length();
            if (deleteAllPref == null) {
                deleteAllPref = new Preference(backupsCat.getContext());
                deleteAllPref.setKey(KEY_DELETE_ALL);
                deleteAllPref.setIcon(R.drawable.wz_delete);
                deleteAllPref.setOnPreferenceClickListener(p -> { confirmDeleteAll(files); return true; });
            }
            deleteAllPref.setTitle("Delete all backups");
            deleteAllPref.setSummary(files.length + " files • " + android.text.format.Formatter.formatFileSize(requireContext(), total));
            deleteAllPref.setOrder(-1000);
            backupsCat.addPreference(deleteAllPref);
        }

        if (files == null || files.length == 0) {
            Preference empty = new Preference(backupsCat.getContext());
            empty.setSelectable(false);
            empty.setSummary(getString(R.string.br_no_backups));
            backupsCat.addPreference(empty);
            return;
        }

        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault());

        for (File f : files) {
            BackupFilePreference item = new BackupFilePreference(backupsCat.getContext(), f);
            item.setTitle(f.getName());
            String size = android.text.format.Formatter.formatFileSize(requireContext(), f.length());
            String date = df.format(new Date(f.lastModified()));
            item.setSummary(date + " • " + size);
            item.setIcon(R.drawable.wz_backup);
            item.setOnPreferenceClickListener(p -> {
                if (restoreModePref != null && restoreModePref.isChecked()) {
                    confirmRestore(f);
                } else {
                    Toast.makeText(requireContext(), getString(R.string.br_restore_mode_summary), Toast.LENGTH_SHORT).show();
                }
                return true;
            });
            backupsCat.addPreference(item);
        }
    }

    /** Confirm and bulk delete */
    private void confirmDeleteAll(File[] files) {
        long total = 0L; for (File f : files) total += f.length();
        String msg = "This will permanently delete " + files.length + " backup"
                + (files.length == 1 ? "" : "s")
                + " (total " + android.text.format.Formatter.formatFileSize(requireContext(), total) + ").\n\nContinue?";
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete all backups?")
                .setMessage(msg)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Delete", (d, w) -> deleteAllBackups(files))
                .show();
    }

    /** Bulk delete on a BG thread */
    private void deleteAllBackups(File[] files) {
        showProgress("start_delete_all");
        new Thread(() -> {
            int ok = 0;
            for (File f : files) {
                if (!f.getName().startsWith("whatsapp-backup-") || !f.getName().endsWith(".tar.gz")) continue;
                boolean del = f.delete();
                if (!del) del = (suRun("rm -f " + shq(f.getAbsolutePath())) == 0);
                if (del) ok++;
            }
            int deleted = ok; int total = files.length;
            requireActivity().runOnUiThread(() -> {
                hideProgress();
                Toast.makeText(requireContext(), "Deleted " + deleted + " / " + total + " backups.", Toast.LENGTH_LONG).show();
                loadBackups();
            });
        }).start();
    }

    /** Preference that supports long-press actions */
    private class BackupFilePreference extends Preference {
        private final File file;
        BackupFilePreference(Context ctx, File f) { super(ctx); this.file = f; }
        @Override public void onBindViewHolder(PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            View v = holder.itemView;
            if (v != null) v.setOnLongClickListener(view -> { showFileActions(file); return true; });
        }
    }

    /** Long-press menu with icons: Rename / Delete / Share */
    private void showFileActions(File file) {
        final java.util.List<ActionItem> items = java.util.Arrays.asList(
                new ActionItem("Rename", R.drawable.wz_edit,   () -> promptRename(file)),
                new ActionItem("Delete", R.drawable.wz_delete, () -> confirmDelete(file)),
                new ActionItem("Share",  R.drawable.wz_share,  () -> shareBackup(file))
        );

        ActionAdapter adapter = new ActionAdapter(requireContext(), items);
        new AlertDialog.Builder(requireContext())
                .setTitle(file.getName())
                .setAdapter(adapter, (d, which) -> items.get(which).action.run())
                .show();
    }

    private static class ActionItem {
        final String title; final int iconRes; final Runnable action;
        ActionItem(String title, int iconRes, Runnable action) { this.title = title; this.iconRes = iconRes; this.action = action; }
    }

    private static class ActionAdapter extends android.widget.ArrayAdapter<ActionItem> {
        private final LayoutInflater inflater;
        ActionAdapter(@NonNull Context ctx, @NonNull java.util.List<ActionItem> items) { super(ctx, 0, items); inflater = LayoutInflater.from(ctx); }
        @NonNull @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            View v = convertView;
            if (v == null) v = inflater.inflate(R.layout.dialog_list_item_icon_text, parent, false);
            ActionItem item = getItem(position);
            ImageView icon = v.findViewById(R.id.icon);
            TextView  text = v.findViewById(R.id.text);
            if (item != null) { icon.setImageResource(item.iconRes); text.setText(item.title); }
            return v;
        }
    }

    /** Rename */
    private void promptRename(File file) {
        final EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSingleLine(true);
        input.setText(file.getName());
        input.setSelection(0, file.getName().length());

        new AlertDialog.Builder(requireContext())
                .setTitle("Rename backup")
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Rename", (d, w) -> {
                    String newName = input.getText() != null ? input.getText().toString().trim() : "";
                    if (TextUtils.isEmpty(newName)) {
                        Toast.makeText(requireContext(), "Name cannot be empty.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!newName.endsWith(".tar.gz")) {
                        if (newName.endsWith(".tar")) newName += ".gz";
                        else newName += ".tar.gz";
                    }
                    File dir = file.getParentFile();
                    if (dir == null) { Toast.makeText(requireContext(), "Rename failed.", Toast.LENGTH_SHORT).show(); return; }
                    File target = new File(dir, newName);
                    if (target.exists()) {
                        Toast.makeText(requireContext(), "A file with that name already exists.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    boolean ok = file.renameTo(target);
                    if (!ok) ok = (suRun("mv " + shq(file.getAbsolutePath()) + " " + shq(target.getAbsolutePath())) == 0);
                    Toast.makeText(requireContext(), ok ? "Renamed." : "Rename failed.", Toast.LENGTH_SHORT).show();
                    loadBackups();
                })
                .show();
    }

    /** Delete one */
    private void confirmDelete(File file) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete backup?")
                .setMessage("This will permanently remove:\n\n" + file.getName())
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Delete", (d, w) -> {
                    boolean ok = file.delete();
                    if (!ok) ok = (suRun("rm -f " + shq(file.getAbsolutePath())) == 0);
                    Toast.makeText(requireContext(), ok ? "Deleted." : "Delete failed.", Toast.LENGTH_SHORT).show();
                    loadBackups();
                })
                .show();
    }

    /** Restore confirm */
    private void confirmRestore(File file) {
        String name = file.getName();
        new AlertDialog.Builder(requireContext())
                .setTitle("Restore backup?")
                .setMessage("This will overwrite WhatsApp data with:\n\n" + name +
                        "\n\nRecommended:\n• Close WhatsApp before restore\n• Ensure you have a fresh backup\n\nContinue?")
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Restore", (d, w) -> startRestore(file))
                .show();
    }

    /** Start restore */
    private void startRestore(File file) {
        Intent intent = new Intent(requireContext(), BackupRestoreService.class)
                .setAction(BackupRestoreService.ACTION_RESTORE)
                .putExtra(BackupRestoreService.EXTRA_RESTORE_FILE, file.getAbsolutePath());
        showProgress("start_restore");
        if (Build.VERSION.SDK_INT >= 26) {
            requireContext().startForegroundService(intent);
        } else {
            requireContext().startService(intent);
        }
        Toast.makeText(requireContext(), "Restoring: " + file.getName(), Toast.LENGTH_SHORT).show();
    }

    /** Share via FileProvider (no cache) */
    private void shareBackup(File file) {
        try {
            File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File expectedDir = new File(downloads, "Boostify");
            String canon = file.getCanonicalPath();
            String expectedPrefix = expectedDir.getCanonicalPath() + File.separator;
            if (!canon.startsWith(expectedPrefix)) {
                throw new IllegalArgumentException("File is not under Download/Boostify.\nPath: " + canon + "\nExpected: " + expectedPrefix);
            }

            String authority = requireContext().getPackageName() + ".fileprovider";
            Uri uri = FileProvider.getUriForFile(requireContext(), authority, file);

            String mime = guessMime(file.getName());
            Intent share = new Intent(Intent.ACTION_SEND)
                    .setType(mime)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            share.setClipData(ClipData.newUri(requireContext().getContentResolver(), file.getName(), uri));

            PackageManager pm = requireContext().getPackageManager();
            List<ResolveInfo> resInfoList = pm.queryIntentActivities(share, PackageManager.MATCH_DEFAULT_ONLY);
            for (ResolveInfo ri : resInfoList) {
                requireContext().grantUriPermission(ri.activityInfo.packageName, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }

            startActivity(Intent.createChooser(share, "Share backup"));
        } catch (IllegalArgumentException badPath) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Share path not allowed")
                    .setMessage("Not inside FileProvider root.\n\n" + badPath.getMessage() +
                            "\n\nEnsure xml/file_paths.xml contains:\n<external-path path=\"Download/Boostify/\" />")
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        } catch (Exception e) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Share failed")
                    .setMessage("Could not create a share URI (" + requireContext().getPackageName() + ".fileprovider)\n\nDetails: " + e.getMessage())
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        }
    }

    private String guessMime(String name) {
        String n = name.toLowerCase(Locale.US);
        if (n.endsWith(".tar.gz") || n.endsWith(".tgz")) return "application/gzip";
        if (n.endsWith(".tar")) return "application/x-tar";
        return "application/octet-stream";
    }

    private boolean isInstalled(String pkg) {
        try { return requireContext().getPackageManager().getPackageInfo(pkg, 0) != null; }
        catch (Exception e) { return false; }
    }

    private void saveTargetPkg(String pkg) {
        requireContext().getSharedPreferences("br", Context.MODE_PRIVATE)
                .edit().putString("br_pref_target_pkg", pkg).apply();
    }

    @Nullable
    private String getSavedTargetPkg() {
        return requireContext().getSharedPreferences("br", Context.MODE_PRIVATE)
                .getString("br_pref_target_pkg", null);
    }

    private CharSequence redText(CharSequence s) {
        SpannableString sp = new SpannableString(s);
        sp.setSpan(new ForegroundColorSpan(Color.RED), 0, sp.length(), 0);
        return sp;
    }

    /** Call this after you set controlsCat in onCreatePreferences/onViewCreated. */
    private void setupTargetPackagePref() {
        boolean isBusinessFlavor = !App.isOriginalPackage();
        boolean hasWA  = isInstalled("com.whatsapp");
        boolean hasW4B = isInstalled("com.whatsapp.w4b");

        // Ensure the category exists
        if (controlsCat == null) return;

        // Remove old if exists (idempotent)
        Preference old = controlsCat.findPreference(KEY_TARGET_PKG);
        if (old != null) controlsCat.removePreference(old);

        if (isBusinessFlavor) {
            // Business flavor: force W4B if present, else show warning
            if (hasW4B) {
                saveTargetPkg("com.whatsapp.w4b");
                Preference p = new Preference(controlsCat.getContext());
                p.setKey(KEY_TARGET_PKG);
                p.setTitle("Target package");
                p.setSummary("WhatsApp Business (com.whatsapp.w4b)");
                p.setSelectable(false);
                controlsCat.addPreference(p);
            } else {
                Preference p = new Preference(controlsCat.getContext());
                p.setKey(KEY_TARGET_PKG);
                p.setTitle("Target package");
                p.setSummary(redText("❌ WhatsApp Business is NOT installed"));
                p.setSelectable(false);
                controlsCat.addPreference(p);
            }
            return;
        }

        // Original flavor
        if (hasWA && !hasW4B) {
            saveTargetPkg("com.whatsapp");
            Preference p = new Preference(controlsCat.getContext());
            p.setKey(KEY_TARGET_PKG);
            p.setTitle("Target package");
            p.setSummary("WhatsApp (com.whatsapp)");
            p.setSelectable(false);
            controlsCat.addPreference(p);
            return;
        }

        if (!hasWA && hasW4B) {
            saveTargetPkg("com.whatsapp.w4b");
            Preference p = new Preference(controlsCat.getContext());
            p.setKey(KEY_TARGET_PKG);
            p.setTitle("Target package");
            p.setSummary("WhatsApp Business (com.whatsapp.w4b)");
            p.setSelectable(false);
            controlsCat.addPreference(p);
            return;
        }

        if (hasWA && hasW4B) {
            // Show a ListPreference so user can pick
            ListPreference lp = new ListPreference(controlsCat.getContext());
            lp.setKey(KEY_TARGET_PKG);
            lp.setTitle("Target package");
            lp.setEntries(new CharSequence[]{"WhatsApp", "WhatsApp Business"});
           lp.setEntryValues(new CharSequence[]{"com.whatsapp", "com.whatsapp.w4b"});
            String saved = getSavedTargetPkg();
            if (saved == null || (!"com.whatsapp".equals(saved) && !"com.whatsapp.w4b".equals(saved))) {
                saved = "com.whatsapp"; // default to WA
            }
            lp.setValue(saved);
            lp.setSummaryProvider(preference -> {
                String v = ((ListPreference) preference).getValue();
            return "Using " + ("com.whatsapp.w4b".equals(v) ? "WhatsApp Business" : "WhatsApp");
            });
            lp.setOnPreferenceChangeListener((pref, newVal) -> {
                String v = String.valueOf(newVal);
                saveTargetPkg(v);
                return true;
            });
            controlsCat.addPreference(lp);
            return;
        }

        // Neither installed
        Preference p = new Preference(controlsCat.getContext());
        p.setKey(KEY_TARGET_PKG);
        p.setTitle("Target package");
        p.setSummary(redText("❌ Neither WhatsApp nor Business is installed"));
        p.setSelectable(false);
        controlsCat.addPreference(p);
    }

    private void ensureStorageAccessThenLoadBackups() {
        if (App.hasExternalAccess(requireContext())) {
            loadBackups(); // your existing method
            return;
        }
        // show a friendly one-time prompt (optional, or just jump to settings)
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.storage_permission)
            .setMessage(R.string.permission_storage) // already used in App.java
            .setPositiveButton(R.string.allow, (d, w) -> {
                App.promptForExternalAccess(requireActivity());
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    // ---------- Progress row (indeterminate → determinate) ----------

    /** Preference row rendering a ProgressBar and optional % text. */
    private static class ProgressPreference extends Preference {
        private boolean determinate = false;
        private int progress = 0; // 0..100

        ProgressPreference(Context ctx) {
            super(ctx);
            setSelectable(false);
            setWidgetLayoutResource(R.layout.pref_progress); // requires a ProgressBar somewhere in the widget layout
            setOrder(-100);
        }

        void setDeterminate(boolean d) { this.determinate = d; notifyChanged(); }
        void setProgress(int p) { this.determinate = true; this.progress = Math.max(0, Math.min(100, p)); notifyChanged(); }

        @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);

            // ---- robust lookup for the ProgressBar (no hard R.id reference) ----
            Context ctx = holder.itemView.getContext();
            ProgressBar bar = null;
            int barId = 0;
            try {
                barId = ctx.getResources().getIdentifier("progress_bar", "id", ctx.getPackageName());
            } catch (Exception ignore) {}
            View barV = (barId != 0) ? holder.findViewById(barId) : null;
            if (barV instanceof ProgressBar) {
                bar = (ProgressBar) barV;
            } else {
                bar = findProgressBar(holder.itemView); // fallback: first ProgressBar in the row
            }

            if (bar != null) {
                bar.setIndeterminate(!determinate);
                if (determinate) {
                    bar.setMax(100);
                    bar.setProgress(progress);
                }
            }

            // Optional percent label (skip if not present)
            int pctId = 0;
            try {
                pctId = ctx.getResources().getIdentifier("progress_percent", "id", ctx.getPackageName());
            } catch (Exception ignore) {}
            View pctV = (pctId != 0) ? holder.findViewById(pctId) : null;
            if (pctV instanceof TextView) {
                TextView pct = (TextView) pctV;
                if (determinate) {
                    pct.setText(progress + "%");
                    pct.setVisibility(View.VISIBLE);
                } else {
                    pct.setText("");
                    pct.setVisibility(View.GONE);
                }
            }
        }

        // Recursively find the first ProgressBar in a view tree
        @Nullable
        private static ProgressBar findProgressBar(View root) {
            if (root instanceof ProgressBar) return (ProgressBar) root;
            if (root instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) root;
                for (int i = 0; i < vg.getChildCount(); i++) {
                    ProgressBar pb = findProgressBar(vg.getChildAt(i));
                    if (pb != null) return pb;
                }
            }
            return null;
        }
    }

    /** Parse progress/message from Intent and update row. Returns true if progress was shown. */
    private boolean updateProgressFromIntent(Intent intent, @Nullable String state) {
        int pct = -1;
        if (intent.hasExtra("progress"))      pct = intent.getIntExtra("progress", -1);
        else if (intent.hasExtra("percent"))  pct = intent.getIntExtra("percent", -1);
        else if (intent.hasExtra("pct"))      pct = intent.getIntExtra("pct", -1);
        else if (!TextUtils.isEmpty(state) && state.startsWith("progress_")) {
            try { pct = Integer.parseInt(state.substring("progress_".length())); } catch (Throwable ignored) {}
        } else {
            long done  = intent.getLongExtra("bytes", -1);
            long total = intent.getLongExtra("total", -1);
            if (done >= 0 && total > 0) pct = (int) Math.min(100, Math.round((done * 100.0) / total));
        }

        String note = intent.getStringExtra("message");
        if (note == null) note = intent.getStringExtra("stage");
        if (note == null) note = intent.getStringExtra("note");

        if (pct >= 0 || note != null) {
            showProgress(state == null ? "" : state);
            if (note != null) progressPref.setSummary(note + (pct >= 0 ? " (" + pct + "%)" : ""));
            if (pct >= 0) { progressPref.setDeterminate(true); progressPref.setProgress(pct); }
            return true;
        }
        return false;
    }

    /** Create + show the progress row if needed; set default title/summary. */
    private void showProgress(String state) {
        if (controlsCat == null) return;
        if (progressPref == null) {
            progressPref = new ProgressPreference(controlsCat.getContext());
            controlsCat.addPreference(progressPref);
        }
        if (state.contains("backup")) {
            progressPref.setTitle("Backing up…");
            if (TextUtils.isEmpty(String.valueOf(progressPref.getSummary()))) {
                progressPref.setSummary("Creating archive in Download/Boostify");
            }
        } else if (state.contains("restore")) {
            progressPref.setTitle("Restoring…");
            if (TextUtils.isEmpty(String.valueOf(progressPref.getSummary()))) {
                progressPref.setSummary("Applying backup to WhatsApp data");
            }
        } else if (state.contains("delete")) {
            progressPref.setTitle("Deleting…");
            if (TextUtils.isEmpty(String.valueOf(progressPref.getSummary()))) {
                progressPref.setSummary("Removing backup files");
            }
        } else {
            progressPref.setTitle("Working…");
            if (TextUtils.isEmpty(String.valueOf(progressPref.getSummary()))) {
                progressPref.setSummary("Running backup/restore");
            }
        }
    }

    /** Remove progress row entirely. */
    private void hideProgress() {
        if (controlsCat != null && progressPref != null) {
            controlsCat.removePreference(progressPref);
        }
        progressPref = null;
    }

    // ---------- File watcher / Env / utils ----------

    private void startWatchingBackupsDir() {
        File dir = getBackupsDir();
        if (dir == null) return;
        stopWatchingBackupsDir();
        observer = new FileObserver(
                dir.getAbsolutePath(),
                FileObserver.CREATE
                        | FileObserver.MOVED_TO
                        | FileObserver.CLOSE_WRITE
                        | FileObserver.DELETE
                        | FileObserver.MOVED_FROM) {
            @Override public void onEvent(int event, @Nullable String path) {
                if (path == null) return;
                if (path.endsWith(".tar.gz") && path.startsWith("boostify-")) {
                    requireActivity().runOnUiThread(() -> loadBackups());
                }
            }
        };
        try { observer.startWatching(); } catch (Throwable ignored) {}
    }

    private void stopWatchingBackupsDir() {
        if (observer != null) {
            try { observer.stopWatching(); } catch (Throwable ignored) {}
            observer = null;
        }
    }

    @Nullable
    private File getPublicBoostifyDir() {
        File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        return new File(dl, "Boostify");
    }

    private File getBackupsDir() {
        return BackupNaming.getBackupsDir(requireContext());
    }

    private void refreshEnvironmentRow() {
        if (envPref == null) return;

        boolean rootOk = suOk("id");
        String bbPath  = BusyBoxLocator.detect();
        boolean bbOk   = bbPath != null;
        boolean tarOk  = bbOk && suOk("'" + bbPath + "' --list | grep -q '^tar$' || "
                                      + "'" + bbPath + "' tar --help >/dev/null 2>&1");

        String abi = (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0)
                ? Build.SUPPORTED_ABIS[0] : Build.CPU_ABI;

        StringBuilder sb = new StringBuilder();
        sb.append("Root: ").append(rootOk ? "OK" : "NOT AVAILABLE").append('\n');
        sb.append("BusyBox: ").append(bbOk ? ("OK (" + abi + ") @" + bbPath) : "Not found").append('\n');
        sb.append("tar applet: ").append(tarOk ? "OK" : "NOT AVAILABLE");

        envPref.setSummary(sb.toString());
        if (reDetectPref != null) {
            reDetectPref.setEnabled(rootOk);
            reDetectPref.setSummary("Re-scan PATH for BusyBox (KernelSU/Magisk)");
        }
    }

    private boolean suOk(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec("su");
            BufferedWriter w = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));
            w.write("PATH=\"$PATH:/data/adb/ksu/bin:/data/adb/bin:/data/adb/magisk:/magisk/.core/bin\"; ");
            w.write(cmd);
            w.write("\nexit\n");
            w.flush();
            int code = p.waitFor();
            try { w.close(); } catch (Exception ignore) {}
            return code == 0;
        } catch (Exception e) {
            return false;
        }
    }

    private int suRun(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec("su");
            BufferedWriter w = new BufferedWriter(new OutputStreamWriter(p.getOutputStream()));
            w.write("PATH=\"$PATH:/data/adb/ksu/bin:/data/adb/bin:/data/adb/magisk:/magisk/.core/bin\"; ");
            w.write(cmd);
            w.write("\nexit\n");
            w.flush();
            int code = p.waitFor();
            try { w.close(); } catch (Exception ignore) {}
            return code;
        } catch (Exception e) {
            return 1;
        }
    }

    private void hideLegacyInstallerDuplicates() {
        for (String key : LEGACY_INSTALL_KEYS) {
            Preference p = findPreference(key);
            if (p != null) p.setVisible(false);
        }
        PreferenceScreen screen = getPreferenceScreen();
        if (screen != null) hideByTitleRecursive(screen, "install / update helper tools");
    }

    private void hideByTitleRecursive(PreferenceGroup group, String titleLower) {
        int count = group.getPreferenceCount();
        for (int i = 0; i < count; i++) {
            Preference p = group.getPreference(i);
            if (p instanceof PreferenceGroup) {
                hideByTitleRecursive((PreferenceGroup) p, titleLower);
            } else {
                CharSequence t = p.getTitle();
                if (t != null && !TextUtils.isEmpty(t.toString())
                        && t.toString().toLowerCase().contains(titleLower)) {
                    p.setVisible(false);
                }
            }
        }
    }

    @Nullable
    private Preference findPreferenceByTitle(String title) {
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null || TextUtils.isEmpty(title)) return null;
        return findByTitleRecursive(screen, title);
    }

    @Nullable
    private Preference findByTitleRecursive(PreferenceGroup group, String title) {
        int count = group.getPreferenceCount();
        for (int i = 0; i < count; i++) {
            Preference p = group.getPreference(i);
            if (p instanceof PreferenceGroup) {
                Preference hit = findByTitleRecursive((PreferenceGroup) p, title);
                if (hit != null) return hit;
            } else {
                CharSequence t = p.getTitle();
                if (t != null && title.contentEquals(t)) return p;
            }
        }
        return null;
    }

    private static String shq(String s) {
        return "'" + (s == null ? "" : s.replace("'", "'\"'\"'")) + "'";
    }
}
