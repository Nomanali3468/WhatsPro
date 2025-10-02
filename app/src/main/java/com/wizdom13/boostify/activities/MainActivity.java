package com.wizdom13.boostify.activities;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.content.pm.PackageManager;
import android.Manifest;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.appbar.MaterialToolbar;
import com.waseemsabir.betterypermissionhelper.BatteryPermissionHelper;
import com.wizdom13.boostify.App;
import com.wizdom13.boostify.R;
import com.wizdom13.boostify.activities.base.BaseActivity;
import com.wizdom13.boostify.databinding.ActivityMainBinding;
import com.wizdom13.boostify.utils.FilePicker;
import com.wizdom13.boostify.ui.fragments.GeneralFragment;
import com.wizdom13.boostify.util.VersionSupport;

import java.io.File;

public class MainActivity extends BaseActivity {

    private ActivityMainBinding binding;

    private BatteryPermissionHelper batteryPermissionHelper = BatteryPermissionHelper.Companion.getInstance();

    public void showFragment(Fragment f, String tag) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.main_container, f, tag)
                .addToBackStack(tag)
                .commit();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        App.changeLanguage(this);
        super.onCreate(savedInstanceState);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        setContentView(R.layout.activity_main);

        if (savedInstanceState == null) {
            // ROOT screen: commit WITHOUT addToBackStack so Back exits the app
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.main_container, new com.wizdom13.boostify.ui.fragments.MainFragment(), "General")
                    .commit();
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{ android.Manifest.permission.POST_NOTIFICATIONS }, 1001);
        }
        FilePicker.registerFilePicker(this);

    }

    @Override
    protected void onResume() {
        super.onResume();
        VersionSupport.maybeShowRedNagOnAppLaunch(this);
    }


    private void createMainDir() {
        var nomedia = new File(App.getBoostifyFolder(), ".nomedia");
        if (nomedia.exists()) {
            nomedia.delete();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            fragment.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.header_menu, menu);
        var powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        if (powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
            menu.findItem(R.id.batteryoptimization).setVisible(false);
        }
        return true;
    }

    @SuppressLint("BatteryLife")
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.menu_about) {
            startActivity(new Intent(this, AboutActivity.class));
            return true;
        } else if (item.getItemId() == R.id.batteryoptimization) {
            if (batteryPermissionHelper.isBatterySaverPermissionAvailable(this, true)) {
                batteryPermissionHelper.getPermission(this, true, true);
            } else {
                var intent = new Intent();
                intent.setAction(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, 0);
            }
        }
        return super.onOptionsItemSelected(item);
    }

    public static boolean isXposedEnabled() {
        return false;
    }

    @Override
    public boolean onSupportNavigateUp() {
        getOnBackPressedDispatcher().onBackPressed();
        return super.onSupportNavigateUp();
    }
}