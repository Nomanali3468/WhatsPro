package com.wizdom13.boostify.preference;

import android.Manifest;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.util.AttributeSet;
import android.widget.Toast;

import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceManager;

import com.developer.filepicker.model.DialogConfigs;
import com.developer.filepicker.model.DialogProperties;
import com.developer.filepicker.view.FilePickerDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.wizdom13.boostify.App;
import com.wizdom13.boostify.R;
import com.wizdom13.boostify.utils.FilePicker;
import com.wizdom13.boostify.utils.RealPathUtil;
import com.wizdom13.boostify.xposed.features.general.LiteMode;
import com.wizdom13.boostify.xposed.features.others.ActivityController;
import com.wizdom13.boostify.xposed.utils.Utils;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import android.content.ContextWrapper;
import androidx.appcompat.app.AppCompatActivity;

public class FileSelectPreference extends Preference implements Preference.OnPreferenceClickListener, FilePicker.OnFilePickedListener, FilePicker.OnUriPickedListener {

    private String[] mineTypes;
    private boolean selectDirectory;

    public FileSelectPreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        init(context, attrs);
    }

    public FileSelectPreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs);
    }

    public FileSelectPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context, attrs);
    }

    @RequiresApi(api = Build.VERSION_CODES.R)
    private void showAlertPermission() {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(getContext());
        builder.setTitle(R.string.storage_permission);
        builder.setMessage(R.string.permission_storage);
        builder.setPositiveButton(R.string.allow, (dialog, which) -> {
            Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.setData(Uri.fromParts("package", getContext().getPackageName(), null));
            getContext().startActivity(intent);
        });
        builder.setNegativeButton(R.string.deny, (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    
@Override
public boolean onPreferenceClick(@NonNull Preference preference) {

    if (getSharedPreferences().getBoolean("lite_mode", false)) {
        Intent intent = new Intent();
        intent.setClassName("com.whatsapp", ActivityController.EXPORTED_ACTIVITY);
        intent.putExtra("key", getKey());
        intent.putExtra("download_mode", true);
        Activity act = findActivity(getContext());
        if (act != null) {
            act.startActivityForResult(intent, LiteMode.REQUEST_FOLDER);
        } else {
            Toast.makeText(getContext(), R.string.operation_failed_try_again, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    // Directory selection requires All files access on Android 11+
    FilePicker.setOnFilePickedListener(this);
    if (selectDirectory) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            showAlertPermission();
            return true;
        }
        showSelectDirectoryDialog();
        return true;
    }

    // Ensure ActivityResult launchers are registered to avoid NPE on press
    if (FilePicker.imageCapture == null || FilePicker.fileCapture == null || FilePicker.directoryCapture == null) {
        Activity act = findActivity(getContext());
        if (act instanceof AppCompatActivity) {
            FilePicker.registerFilePicker((AppCompatActivity) act);
        }
    }

    // Prefer the system photo picker for images; no legacy storage perms required
    if (mineTypes != null && mineTypes.length > 0) {
        FilePicker.setOnUriPickedListener(this);
        if (FilePicker.imageCapture != null) {
            FilePicker.imageCapture.launch(
                new PickVisualMediaRequest.Builder()
                    .setMediaType(new ActivityResultContracts.PickVisualMedia.SingleMimeType(mineTypes[0]))
                    .build()
            );
        } else {
            Toast.makeText(getContext(), R.string.operation_failed_try_again, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    if (FilePicker.fileCapture != null) {
        FilePicker.fileCapture.launch(mineTypes);
    } else {
        Toast.makeText(getContext(), R.string.operation_failed_try_again, Toast.LENGTH_SHORT).show();
    }
    return false;
}


    private void showSelectDirectoryDialog() {

        DialogProperties properties = new DialogProperties();
        properties.selection_mode = DialogConfigs.SINGLE_MODE;
        properties.selection_type = DialogConfigs.DIR_SELECT;
        properties.root = new File(DialogConfigs.DEFAULT_DIR);
        properties.error_dir = new File(DialogConfigs.DEFAULT_DIR);
        properties.offset = new File(DialogConfigs.DEFAULT_DIR);
        FilePickerDialog dialog = new FilePickerDialog(getContext(), properties);
        dialog.setTitle("Select a local to download");
        dialog.setDialogSelectionListener((selectionPaths) -> {
            getSharedPreferences().edit().putString(getKey(), selectionPaths[0]).apply();
            setSummary(selectionPaths[0]);
        });
        dialog.show();
        Utils.showToast("Select a local to download", Toast.LENGTH_SHORT);
    }

    @Override
    public void onFilePicked(File file) {
        if (file.isDirectory()) {
            try {
                var tmpFile = Files.write(new File(file, "tmp.file").toPath(), new byte[0]).toFile();
                boolean delete = tmpFile.delete();
            } catch (Exception ignored) {
                Toast.makeText(this.getContext(), R.string.failed_save_directory, Toast.LENGTH_SHORT).show();
                return;
            }
        } else if (!file.canRead()) {
            Toast.makeText(this.getContext(), R.string.unable_to_read_this_file, Toast.LENGTH_SHORT).show();
            return;

        }
        getSharedPreferences().edit().putString(getKey(), file.getAbsolutePath()).apply();
        setSummary(file.getAbsolutePath());
    }

    public void init(Context context, AttributeSet attrs) {
        setOnPreferenceClickListener(this);
        var typedArray = context.getTheme().obtainStyledAttributes(
                attrs, R.styleable.FileSelectPreference,
                0, 0
        );
        var attrsArray = typedArray.getTextArray(R.styleable.FileSelectPreference_android_entryValues);
        if (attrsArray != null) {
            mineTypes = Arrays.stream(attrsArray).map(String::valueOf).toArray(String[]::new);
        } else {
            mineTypes = new String[]{"*/*"};
        }
        selectDirectory = typedArray.getBoolean(R.styleable.FileSelectPreference_directory, false);
        var prefs = PreferenceManager.getDefaultSharedPreferences(context);
        var keyValue = prefs.getString(this.getKey(), null);
        setSummary(keyValue);
    }

    @Override
    public void onUriPicked(Uri uri) {
        ContentResolver contentResolver = getContext().getContentResolver();
        var type = Objects.requireNonNull(contentResolver.getType(uri));
        var extension = type.split("/")[1];
        var folder = new File(App.getBoostifyFolder(), "files");
        if (!folder.exists()) {
            folder.mkdirs();
        }
        var outFile = new File(folder, this.getKey() + "." + extension);
        var editor = getSharedPreferences().edit();
        editor.putString(getKey(), "").commit();
        setSummary(outFile.getAbsolutePath());
        CompletableFuture.runAsync(() -> {
            try (var inputStream = contentResolver.openInputStream(uri)) {
                Files.copy(inputStream, outFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception e) {
                Utils.showToast("Failed to save file: " + e, Toast.LENGTH_SHORT);
            }
            editor.putString(getKey(), outFile.getAbsolutePath()).commit();
        });

    }

    public void handleActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == LiteMode.REQUEST_FOLDER && resultCode == Activity.RESULT_OK) {
            var uri = Uri.parse(data.getStringExtra("path"));
            try {
                var realPath = RealPathUtil.getRealFolderPath(getContext(), uri);
                getSharedPreferences().edit().putString(getKey(), realPath).apply();
                setSummary(realPath);
            } catch (Exception ignored) {
                setSummary(uri.toString());
            }
        }
    }

    /** Safely unwrap an Activity from a theming/wrapper context used by Preferences */
    private static Activity findActivity(Context ctx) {
        while (ctx instanceof ContextWrapper) {
            if (ctx instanceof Activity) return (Activity) ctx;
            ctx = ((ContextWrapper) ctx).getBaseContext();
        }
        return null;
    }
    
}