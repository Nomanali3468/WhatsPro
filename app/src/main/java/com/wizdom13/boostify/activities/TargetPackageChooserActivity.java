package com.wizdom13.boostify.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import com.wizdom13.boostify.services.BackupRestoreService;

public class TargetPackageChooserActivity extends Activity {

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        new AlertDialog.Builder(this)
                .setTitle("Choose target")
                .setItems(new CharSequence[]{"WhatsApp", "WhatsApp Business"}, (d, which) -> {
                    String pkg = (which == 0) ? "com.whatsapp" : "com.whatsapp.w4b";

                    // Persist choice (optional)
                    getSharedPreferences("br", MODE_PRIVATE).edit()
                            .putString("br_pref_target_pkg", pkg)
                            .apply();

                    // Re-run the service with the original action + extras + the chosen package
                    String action = getIntent().getStringExtra("service_action");
                    Bundle extras = getIntent().getBundleExtra("service_extras");
                    if (action == null) action = BackupRestoreService.ACTION_BACKUP; // sensible default

                    Intent svc = new Intent(this, BackupRestoreService.class).setAction(action);
                    if (extras != null) svc.putExtras(extras);
                    svc.putExtra(BackupRestoreService.EXTRA_TARGET_PACKAGE, pkg);

                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
                    else startService(svc);

                    finish();
                })
                .setOnCancelListener(d -> finish())
                .show();
    }
}
