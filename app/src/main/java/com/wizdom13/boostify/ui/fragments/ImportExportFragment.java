package com.wizdom13.boostify.ui.fragments;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import android.content.Intent;
import android.net.Uri;
import android.webkit.MimeTypeMap;
import android.util.Xml;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.ArrayAdapter;
import android.Manifest;
import android.content.pm.PackageManager;
import android.provider.Settings;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;
import androidx.core.content.FileProvider;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.wizdom13.boostify.ui.fragments.base.BasePreferenceFragment;
import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.R;
import com.wizdom13.boostify.App;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;
import org.xmlpull.v1.XmlSerializer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ImportExportFragment extends BasePreferenceFragment {

    private static final String K_EXPORT_NOW    = "pref_export_now";
    private static final String K_IMPORT_TOGGLE = "pref_import_toggle";
    private static final String K_EXPORTS_CAT   = "pref_exports_cat";
    private static final String K_DELETE_ALL    = "pref_delete_all_exports";
    private static final String K_RESET_DEFAULTS = "pref_reset_defaults";    

    private SwitchPreferenceCompat importToggle;
    private PreferenceCategory exportsCat;
    private Preference deleteAllPref;
    private Preference resetDefaultsPref;


    public CharSequence getScreenTitle() { return getString(R.string.import_export_title); }
    public boolean showHomeAsUp() { return true; }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(R.xml.preference_import_export, rootKey);

        Preference exportNow = findPreference(K_EXPORT_NOW);
        importToggle = findPreference(K_IMPORT_TOGGLE);
        exportsCat   = findPreference(K_EXPORTS_CAT);

        if (exportNow != null) {
            exportNow.setOnPreferenceClickListener(p -> { doExportAsync(); return true; });
        }

        if (importToggle != null) {
            importToggle.setOnPreferenceChangeListener((pref, newVal) -> {
                setExportsEnabled(Boolean.TRUE.equals(newVal));
                return true;
            });
        }

        // "Delete all exports" action
        deleteAllPref = new Preference(requireContext());
        deleteAllPref.setKey(K_DELETE_ALL);
        deleteAllPref.setTitle(R.string.delete_all_title);
        deleteAllPref.setSummary(R.string.delete_all_summary);
        deleteAllPref.setIcon(R.drawable.wz_delete);
        deleteAllPref.setIconSpaceReserved(true);
        deleteAllPref.setOnPreferenceClickListener(p -> { confirmDeleteAll(); return true; });
        getPreferenceScreen().addPreference(deleteAllPref);

        // "Reset to Default" action
        resetDefaultsPref = new Preference(requireContext());
        resetDefaultsPref.setKey(K_RESET_DEFAULTS);
        resetDefaultsPref.setTitle(R.string.reset_defaults_title);
        resetDefaultsPref.setSummary(R.string.reset_defaults_summary);
        resetDefaultsPref.setIcon(R.drawable.wz_reset);
        resetDefaultsPref.setIconSpaceReserved(true);
        resetDefaultsPref.setOnPreferenceClickListener(p -> { confirmResetDefaults(); return true; });
        getPreferenceScreen().addPreference(resetDefaultsPref);

    }

    @Override
    public void onResume() {
        super.onResume();
        ensureStorageAccessThenLoadImports();
        refreshExportsList();
        if (importToggle != null) {
            setExportsEnabled(importToggle.isChecked());
        } else {
            setExportsEnabled(false);
        }
    }

    private void ensureStorageAccessThenLoadImports() {
        if (hasExternalAccess()) {
            refreshExportsList();
            return;
        }

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.storage_permission)
            .setMessage(R.string.permission_storage)
            .setPositiveButton(R.string.allow, (d, w) -> promptForExternalAccess())
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    /* ---------- Export ---------- */

    private void doExportAsync() {
        new Thread(() -> {
            File logsDir = getPublicLogsDir();
            File log = new File(logsDir, "prefs-import-export.log");
            try {
                File out = new File(getPublicPrefsDir(), "boostify-prefs-" + ts() + ".xml");
                logln(log, "EXPORT start -> " + out.getAbsolutePath());

                boolean ok = exportAllPreferences(requireContext(), out);
                logln(log, ok ? "EXPORT OK" : "EXPORT FAIL");

                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(),
                            ok ? getString(R.string.export_done, out.getName())
                               : getString(R.string.export_failed),
                            Toast.LENGTH_LONG).show();
                    if (ok) refreshExportsList();
                });
            } catch (Exception e) {
                logln(new File(getPublicLogsDir(), "prefs-import-export.log"),
                        "EXPORT EXCEPTION: " + e);
                requireActivity().runOnUiThread(() ->
                        Toast.makeText(requireContext(), R.string.export_failed, Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private boolean exportAllPreferences(Context ctx, File outFile) {
        try {
            File sharedPrefsDir = new File(ctx.getApplicationInfo().dataDir, "shared_prefs");
            File[] files = sharedPrefsDir.listFiles((dir, name) -> name.endsWith(".xml"));
            if (files == null) files = new File[0];

            XmlSerializer ser = Xml.newSerializer();
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                ser.setOutput(fos, "UTF-8");
                ser.startDocument("UTF-8", true);
                ser.setFeature("http://xmlpull.org/v1/doc/features.html#indent-output", true);

                ser.startTag(null, "boostifyPrefs");
                ser.attribute(null, "exportedAt", ts());

                writePrefsBlock(ser, "default",
                        PreferenceManager.getDefaultSharedPreferences(ctx).getAll());

                for (File f : files) {
                    String base = f.getName().substring(0, f.getName().length() - 4);
                    if (base.equals(ctx.getPackageName() + "_preferences")) continue;
                    SharedPreferences sp = ctx.getSharedPreferences(base, Context.MODE_PRIVATE);
                    writePrefsBlock(ser, base, sp.getAll());
                }

                ser.endTag(null, "boostifyPrefs");
                ser.endDocument();
                fos.getFD().sync();
            }
            return true;
        } catch (Exception e) {
            logln(new File(getPublicLogsDir(), "prefs-import-export.log"),
                    "exportAllPreferences EX: " + e);
            return false;
        }
    }

    private static void writePrefsBlock(XmlSerializer ser, String name, Map<String, ?> all) throws Exception {
        ser.startTag(null, "prefs");
        ser.attribute(null, "name", name);
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String key = e.getKey();
            Object val = e.getValue();
            if (val == null) continue;
            if (val instanceof Boolean) {
                ser.startTag(null, "entry"); ser.attribute(null, "k", key); ser.attribute(null, "t", "bool");
                ser.text(((Boolean) val) ? "true" : "false"); ser.endTag(null, "entry");
            } else if (val instanceof Integer) {
                ser.startTag(null, "entry"); ser.attribute(null, "k", key); ser.attribute(null, "t", "int");
                ser.text(Integer.toString((Integer) val)); ser.endTag(null, "entry");
            } else if (val instanceof Long) {
                ser.startTag(null, "entry"); ser.attribute(null, "k", key); ser.attribute(null, "t", "long");
                ser.text(Long.toString((Long) val)); ser.endTag(null, "entry");
            } else if (val instanceof Float) {
                ser.startTag(null, "entry"); ser.attribute(null, "k", key); ser.attribute(null, "t", "float");
                ser.text(Float.toString((Float) val)); ser.endTag(null, "entry");
            } else if (val instanceof String) {
                ser.startTag(null, "entry"); ser.attribute(null, "k", key); ser.attribute(null, "t", "string");
                ser.text((String) val); ser.endTag(null, "entry");
            } else if (val instanceof Set) {
                @SuppressWarnings("unchecked") Set<String> set = (Set<String>) val;
                ser.startTag(null, "entry"); ser.attribute(null, "k", key); ser.attribute(null, "t", "set");
                for (String s : set) {
                    ser.startTag(null, "s"); ser.text(s == null ? "" : s); ser.endTag(null, "s");
                }
                ser.endTag(null, "entry");
            }
        }
        ser.endTag(null, "prefs");
    }

    /* ---------- Import & List ---------- */

    private void refreshExportsList() {
        if (exportsCat == null) return;
        exportsCat.removeAll();

        File dir = getPublicPrefsDir();
        File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.US).endsWith(".xml")
                && n.startsWith("boostify-prefs-"));
        if (files == null || files.length == 0) {
            Preference empty = new Preference(requireContext());
            empty.setTitle(getString(R.string.no_exports_found));
            empty.setSelectable(false);
            exportsCat.addPreference(empty);
            return;
        }

        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (File f : files) {
            FilePref p = new FilePref(requireContext(), f);
            p.setTitle(f.getName());
            p.setSummary(getString(R.string.tap_to_import));

            // >>> Icon for each export file
            p.setIcon(R.drawable.wz_file_setting);
            p.setIconSpaceReserved(true);
            // <<<

            p.setOnPreferenceClickListener(v -> {
                if (importToggle == null || !importToggle.isChecked()) {
                    Toast.makeText(requireContext(), R.string.enable_import_first, Toast.LENGTH_SHORT).show();
                    return true;
                }
                confirmImport(f);
                return true;
            });
            p.setEnabled(importToggle != null && importToggle.isChecked());
            exportsCat.addPreference(p);
        }
    }

    private void setExportsEnabled(boolean enabled) {
        if (exportsCat == null) return;
        int count = exportsCat.getPreferenceCount();
        for (int i = 0; i < count; i++) {
            Preference child = exportsCat.getPreference(i);
            if (child == importToggle) continue;                   // ← don’t toggle the toggle
            if ("pref_import_toggle".equals(child.getKey())) continue; // extra guard by key
            child.setEnabled(enabled);
        }
    }

    private void confirmImport(File file) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.import_confirm_title)
                .setMessage(getString(R.string.import_confirm_message, file.getName()))
                .setPositiveButton(R.string.import_action, (d, w) -> doImportAsync(file))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void doImportAsync(File file) {
        new Thread(() -> {
            File log = new File(getPublicLogsDir(), "prefs-import-export.log");
            logln(log, "IMPORT start <- " + file.getAbsolutePath());
            boolean ok = importPreferences(requireContext(), file);
            logln(log, ok ? "IMPORT OK" : "IMPORT FAIL");
            requireActivity().runOnUiThread(() ->
                    Toast.makeText(requireContext(),
                            ok ? getString(R.string.import_done) : getString(R.string.import_failed),
                            Toast.LENGTH_LONG).show());
        }).start();
    }

    private boolean importPreferences(Context ctx, File xmlFile) {
        try (InputStream in = new FileInputStream(xmlFile)) {
            XmlPullParserFactory f = XmlPullParserFactory.newInstance();
            f.setNamespaceAware(false);
            XmlPullParser xp = f.newPullParser();
            xp.setInput(in, "UTF-8");

            int evt = xp.getEventType();
            SharedPreferences.Editor editor = null;

            while (evt != XmlPullParser.END_DOCUMENT) {
                if (evt == XmlPullParser.START_TAG) {
                    String tag = xp.getName();
                    if ("prefs".equals(tag)) {
                        String prefsName = xp.getAttributeValue(null, "name");
                        SharedPreferences sp = "default".equals(prefsName)
                                ? PreferenceManager.getDefaultSharedPreferences(ctx)
                                : ctx.getSharedPreferences(prefsName, Context.MODE_PRIVATE);
                        editor = sp.edit();
                    } else if ("entry".equals(tag) && editor != null) {
                        String key = xp.getAttributeValue(null, "k");
                        String type = xp.getAttributeValue(null, "t");
                        if (TextUtils.isEmpty(key) || TextUtils.isEmpty(type)) {
                            // skip malformed
                        } else if ("set".equals(type)) {
                            Set<String> set = new LinkedHashSet<>();
                            int depth = 1;
                            while (depth > 0) {
                                int e2 = xp.next();
                                if (e2 == XmlPullParser.START_TAG && "s".equals(xp.getName())) {
                                    set.add(readText(xp));
                                } else if (e2 == XmlPullParser.END_TAG && "entry".equals(xp.getName())) {
                                    depth--;
                                }
                            }
                            editor.putStringSet(key, set);
                            continue;
                        } else {
                            String text = readText(xp);
                            switch (type) {
                                case "bool":  editor.putBoolean(key, "true".equalsIgnoreCase(text)); break;
                                case "int":   editor.putInt(key, safeInt(text)); break;
                                case "long":  editor.putLong(key, safeLong(text)); break;
                                case "float": editor.putFloat(key, safeFloat(text)); break;
                                case "string":
                                default:      editor.putString(key, text);
                            }
                        }
                    }
                } else if (evt == XmlPullParser.END_TAG) {
                    if ("prefs".equals(xp.getName()) && editor != null) {
                        if (Build.VERSION.SDK_INT >= 9) editor.apply(); else editor.commit();
                        editor = null;
                    }
                }
                evt = xp.next();
            }
            return true;
        } catch (Exception e) {
            logln(new File(getPublicLogsDir(), "prefs-import-export.log"),
                    "importPreferences EX: " + e);
            return false;
        }
    }

    /* ---------- File item with long-press (rename/delete) ---------- */

    private final class FilePref extends Preference {
        final File file;
        FilePref(Context ctx, File f) { super(ctx); this.file = f; }
        @Override public void onBindViewHolder(PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            View v = holder.itemView;
            v.setOnLongClickListener(view -> { showFileActions(file); return true; });
        }
    }

    /** Show actions (with icons) on long-press: Rename / Delete / Share */
    private void showFileActions(File file) {
        final java.util.List<ActionItem> items = java.util.Arrays.asList(
                new ActionItem("Rename", R.drawable.wz_edit,   () -> promptRename(file)),
                new ActionItem("Delete", R.drawable.wz_delete, () -> confirmDelete(file)),
                new ActionItem("Share",  R.drawable.wz_share,  () -> shareExport(file)) // keep your existing share method
        );

        ActionAdapter adapter = new ActionAdapter(requireContext(), items);
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(file.getName())
                .setAdapter(adapter, (d, which) -> items.get(which).action.run())
                .show();
    }

    /** Small model for a menu row */
    private static class ActionItem {
        final String title;
        final int iconRes;
        final Runnable action;
        ActionItem(String title, int iconRes, Runnable action) {
            this.title = title; this.iconRes = iconRes; this.action = action;
        }
    }

    /** List adapter to show icon + text rows in the dialog */
    private static class ActionAdapter extends ArrayAdapter<ActionItem> {
        private final LayoutInflater inflater;

        ActionAdapter(@NonNull Context ctx, @NonNull java.util.List<ActionItem> items) {
            super(ctx, 0, items);
            this.inflater = LayoutInflater.from(ctx);
        }

        @NonNull 
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            View v = convertView;
            if (v == null) v = inflater.inflate(R.layout.dialog_list_item_icon_text, parent, false);
            ActionItem item = getItem(position);
            ImageView icon = v.findViewById(R.id.icon);
            TextView  text = v.findViewById(R.id.text);
            if (item != null) {
                icon.setImageResource(item.iconRes);
                text.setText(item.title);
            }
            return v;
        }
    }

    private static String normalizeExportName(String base) {
        base = base.trim().replace("/", "").replace("\\", "");
        if (!base.toLowerCase(java.util.Locale.US).endsWith(".xml")) base += ".xml";
        if (!base.startsWith("boostify-prefs-")) base = "boostify-prefs-" + base;
        return base;
    }
    
    private void promptRename(File file) {
        final EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        String base = file.getName();
        if (base.toLowerCase(Locale.US).endsWith(".xml")) base = base.substring(0, base.length() - 4);
        input.setText(base);
        input.setSelection(base.length());

        new AlertDialog.Builder(requireContext())
                .setTitle("Rename export")
                .setView(input)
                .setPositiveButton("Rename", (d, w) -> {
                    String newBase = input.getText() == null ? "" : input.getText().toString().trim();
                    if (newBase.isEmpty()) { Toast.makeText(requireContext(), "Name cannot be empty", Toast.LENGTH_SHORT).show(); return; }
                    if (newBase.contains("/") || newBase.contains("\\")) { Toast.makeText(requireContext(), "Invalid name", Toast.LENGTH_SHORT).show(); return; }
                    File target = new File(file.getParentFile(), normalizeExportName(newBase));
                    if (target.exists()) { Toast.makeText(requireContext(), "A file with that name already exists", Toast.LENGTH_LONG).show(); return; }
                    boolean ok = file.renameTo(target);
                    logln(new File(getPublicLogsDir(), "prefs-import-export.log"),
                            (ok ? "RENAME OK " : "RENAME FAIL ") + file.getName() + " -> " + target.getName());
                    Toast.makeText(requireContext(), ok ? "Renamed" : "Rename failed", Toast.LENGTH_SHORT).show();
                    refreshExportsList();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static String ensureXml(String base) {
        return base.toLowerCase(Locale.US).endsWith(".xml") ? base : base + ".xml";
    }

    private void confirmDelete(File file) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete this export?")
                .setMessage(file.getName())
                .setPositiveButton("Delete", (d, w) -> {
                    boolean ok = file.delete();
                    logln(new File(getPublicLogsDir(), "prefs-import-export.log"),
                            (ok ? "DELETE OK " : "DELETE FAIL ") + file.getAbsolutePath());
                    Toast.makeText(requireContext(), ok ? R.string.delete_all_done : R.string.delete_all_failed, Toast.LENGTH_SHORT).show();
                    refreshExportsList();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void confirmDeleteAll() {
        File dir = getPublicPrefsDir();
        File[] files = dir.listFiles((d, n) -> n.toLowerCase(Locale.US).endsWith(".xml")
                && n.startsWith("boostify-prefs-"));
        if (files == null || files.length == 0) {
            Toast.makeText(requireContext(), "No export files to delete", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.delete_all_confirm_title)
                .setMessage("This will permanently remove " + files.length + " file(s).")
                .setPositiveButton("Delete all", (d, w) -> {
                    int ok = 0;
                    File log = new File(getPublicLogsDir(), "prefs-import-export.log");
                    for (File f : files) {
                        boolean del = f.delete();
                        if (del) ok++;
                        logln(log, (del ? "DELETE OK " : "DELETE FAIL ") + f.getAbsolutePath());
                    }
                    Toast.makeText(requireContext(), "Deleted " + ok + " of " + files.length, Toast.LENGTH_LONG).show();
                    refreshExportsList();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
    
    private void shareExport(File file) {
        try {
            // Get a content:// URI with our FileProvider
            Uri uri = FileProvider.getUriForFile(
                    requireContext(),
                    BuildConfig.APPLICATION_ID + ".fileprovider",
                    file
            );

            // Try to detect a MIME type; fall back to XML or */*
            String mime = null;
            try {
                String ext = MimeTypeMap.getFileExtensionFromUrl(file.getName());
                if (ext != null) {
                    mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase());
                }
            } catch (Exception ignored) {}
            if (mime == null) {
                mime = file.getName().endsWith(".xml") ? "application/xml" : "*/*";
            }

            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(mime);
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            startActivity(Intent.createChooser(send, getString(R.string.share_export_title)));
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.share_failed, Toast.LENGTH_LONG).show();
        }
    }

    /* ---------- Reset Setting back to defualts  ---------- */    

    private void confirmResetDefaults() {
        new AlertDialog.Builder(requireContext())
            .setTitle(R.string.reset_defaults_title)
            .setMessage(R.string.reset_defaults_confirm_msg)
            .setPositiveButton("Reset", (d, w) -> resetToDefaultsAsync())
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void resetToDefaultsAsync() {
        new Thread(() -> {
            boolean ok = true;
            try {
                // 1) Clear ONLY the app’s default SharedPreferences (the ones your settings use)
                var def = PreferenceManager.getDefaultSharedPreferences(requireContext().getApplicationContext());
                if (android.os.Build.VERSION.SDK_INT >= 9) def.edit().clear().apply(); else def.edit().clear().commit();

                // 2) Re-apply defaultValue from all your preference XMLs
                int[] xmls = new int[] {
                    R.xml.preference_main,
                    R.xml.preference_privacy,
                    R.xml.preference_media,
                    R.xml.preference_customization,
                    R.xml.preference_backup_restore,
                    R.xml.preference_general,
                    R.xml.preference_home,
                    R.xml.preference_conversation,
                    R.xml.preference_import_export
                };
                for (int resId : xmls) {
                    // readAgain=true forces reloading defaults even if previously set
                    PreferenceManager.setDefaultValues(requireContext().getApplicationContext(), resId, /*readAgain*/ true);
                }

            } catch (Throwable t) {
                ok = false;
            }

            final boolean result = ok;
            requireActivity().runOnUiThread(() -> {
                Toast.makeText(requireContext(),
                        result ? R.string.reset_defaults_done : R.string.reset_defaults_failed,
                        Toast.LENGTH_LONG).show();

                if (result) {
                    // Refresh UI and exports list
                    if (importToggle != null) importToggle.setChecked(false);
                    refreshExportsList();

                    // Optional: trigger your WhatsApp-side restart dialog on next resume
                    // (FeatureLoader listens for this and sets need_restart=true)
                    Intent i = new Intent(BuildConfig.APPLICATION_ID + ".MANUAL_RESTART");
                    requireContext().sendBroadcast(i);
                }
            });
        }).start();
    }


    /* ---------- Helpers ---------- */

    private static String readText(XmlPullParser xp) throws Exception {
        xp.next();
        String txt = xp.getEventType() == XmlPullParser.TEXT ? xp.getText() : "";
        while (xp.getEventType() != XmlPullParser.END_TAG) xp.next();
        return txt == null ? "" : txt;
    }

    private static int safeInt(String s) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; } }
    private static long safeLong(String s){ try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0L; } }
    private static float safeFloat(String s){ try { return Float.parseFloat(s.trim()); } catch (Exception e) { return 0f; } }

    private static String ts() { return new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()); }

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

    private File getPublicPrefsDir() {
        File root = getPublicBoostifyDir();                // /Download/Boostify
        File prefs = new File(root, "prefs");              // /Download/Boostify/prefs
        if (!prefs.exists()) prefs.mkdirs();               // ensure exists
        return prefs;
    }

    private static File getPublicLogsDir() {
        File dir = new File(getPublicBoostifyDir(), "logs");
        if (!dir.exists()) {
            if (!dir.mkdirs()) {
                try {
                    Runtime.getRuntime().exec(new String[]{"sh","-c",
                            "su -c mkdir -p " + "'" + dir.getAbsolutePath().replace("'", "'\"'\"'") + "'"}).waitFor();
                } catch (Exception ignored) {}
            }
        }
        return dir;
    }

    private static void logln(File logFile, String line) {
        String out = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date())
                + "  " + line;
        try {
            File p = logFile.getParentFile();
            if (p != null && !p.exists()) p.mkdirs();
            try (FileWriter w = new FileWriter(logFile, true)) {
                w.write(out); w.write('\n');
                return;
            }
        } catch (Exception ignored) {}
        String pathEsc = logFile.getAbsolutePath().replace("'", "'\"'\"'");
        String cmd = "su -c \"cat >> '" + pathEsc + "' <<'__EOF__'\n" + out + "\n__EOF__\"";
        try { Runtime.getRuntime().exec(new String[]{"sh","-c", cmd}).waitFor(); } catch (Exception ignored) {}
    }

    private boolean hasExternalAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // MANAGE_EXTERNAL_STORAGE (All files access)
            return Environment.isExternalStorageManager();
        } else {
            // Legacy perms
            return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void promptForExternalAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.fromParts("package", requireContext().getPackageName(), null));
                startActivity(i);
            } catch (Exception e) {
                // Fallback to the generic page
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            // Fragment API runtime perms (no ActivityCompat needed)
            requestPermissions(new String[] {
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, 1002);
        }
    }

}
