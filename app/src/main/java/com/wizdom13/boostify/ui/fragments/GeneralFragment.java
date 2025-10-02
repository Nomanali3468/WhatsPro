package com.wizdom13.boostify.ui.fragments;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;
import androidx.preference.TwoStatePreference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

import com.wizdom13.boostify.R;
import com.wizdom13.boostify.util.PrefsCompat;

import com.wizdom13.boostify.ui.fragments.base.BasePreferenceFragment;
import com.wizdom13.boostify.ui.fragments.SendLaterQueueFragment;

public class GeneralFragment extends BasePreferenceFragment {

    private static final String KEY_TASKER = "tasker";
    private static final String KEY_SEND_LATER = "pref_enable_send_later";

    private TwoStatePreference prefSendLater;

    // Track if we’re in the middle of the enable flow
    private boolean awaitingExactAlarm;
    private boolean awaitingBatteryPrompt;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        getPreferenceManager().setSharedPreferencesName("boostify_prefs");

        setPreferencesFromResource(R.xml.preference_general, rootKey);
        setDisplayHomeAsUpEnabled(true);
        refreshToolbarTitle();

        prefSendLater = findPreference(KEY_SEND_LATER);

        // --- Toggle logic for Send Later ---
        if (prefSendLater != null) {
            prefSendLater.setOnPreferenceChangeListener((Preference p, Object newValue) -> {
                boolean enable = (Boolean) newValue;

                // If turning OFF: allow immediately
                if (!enable) {
                    return true;
                }

                // If Tasker is OFF, dependency should already grey this out — double-protect:
                Preference prefTasker = findPreference(KEY_TASKER);
                boolean taskerOn = (prefTasker instanceof TwoStatePreference) && ((TwoStatePreference) prefTasker).isChecked();
                if (!taskerOn) {
                    Toast.makeText(requireContext(),
                            "Enable Tasker Automation first.", Toast.LENGTH_SHORT).show();
                    return false;
                }

                // Enabling: verify exact alarms on Android 12+
                if (Build.VERSION.SDK_INT >= 31 && !isExactAlarmAllowed(requireContext())) {
                    awaitingExactAlarm = true;
                    openExactAlarmSettings();
                    // Don’t change the toggle yet; we’ll set it ON after the user grants
                    return false;
                }

                // Exact alarms already OK (or < Android 12): optionally prompt battery
                if (!isIgnoringBatteryOptimizations(requireContext())) {
                    awaitingBatteryPrompt = true;
                    openBatteryOptimizationPrompt();
                    // keep toggle OFF for now; we’ll set it ON on return, regardless of choice
                    return false;
                }

                // All good — allow the toggle to turn ON right away
                return true;
            });
        }

        Preference queue = findPreference("pref_send_later_queue");
        if (queue != null) {
            queue.setOnPreferenceClickListener(p -> {
                requireActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.main_container, new SendLaterQueueFragment()) // replace with your container id if you use one
                        .addToBackStack(null)
                        .commit();
                return true;
            });
        }

        // 1) Use the same file name everywhere
        PreferenceManager pm = getPreferenceManager();
        pm.setSharedPreferencesName(PrefsCompat.PREFS_NAME);
        pm.setSharedPreferencesMode(Context.MODE_PRIVATE);

        setPreferencesFromResource(R.xml.preference_general, rootKey);

        // 2) Immediately make prefs world-readable when these three keys change
        String[] keys = {
            "block_updates_whatsapp",
            "block_updates_whatsapp_business",
            "block_updates_extra_packages"
        };
        for (String k : keys) {
            Preference p = findPreference(k);
            if (p != null) {
                p.setOnPreferenceChangeListener((pref, newVal) -> {
                    // apply change first (the framework will write to XML)
                    boolean ok = true; // allow the change
                    // post a small delay to let the file be written, then chmod
                    pref.getPreferenceManager().getSharedPreferences()
                            .edit().apply(); // ensure flush
                    pref.getPreferenceManager().getSharedPreferences(); // touch
                    PrefsCompat.ensureWorldReadable(requireContext());
                    return ok;
                });
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // Safety net: if user navigated away without callbacks, re-check pending states
        if (awaitingExactAlarm) {
            awaitingExactAlarm = false;
            if (isExactAlarmAllowed(requireContext())) {
                promptBatteryOptimizationIfNeeded();
            } else {
                setSendLaterChecked(false);
            }
        } else if (awaitingBatteryPrompt) {
            awaitingBatteryPrompt = false;
            // Regardless of user’s choice, enable Send Later now (exact alarms already granted)
            setSendLaterChecked(true);
        }
        PrefsCompat.ensureWorldReadable(requireContext());
    }

    @Override
    public void onPause() {
        super.onPause();
        // And when leaving, so the last change is visible to system_server
        PrefsCompat.ensureWorldReadable(requireContext());
    }

    private void setSendLaterChecked(boolean checked) {
        if (prefSendLater instanceof TwoStatePreference) {
            ((TwoStatePreference) prefSendLater).setChecked(checked);
        }
    }

    // ----- Exact alarms (Android 12+) -----

    private boolean isExactAlarmAllowed(Context ctx) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    private void openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:" + requireContext().getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", requireContext().getPackageName(), null));
                startActivity(i);
            } catch (Exception ignored) {}
        }
        // this sets awaitingExactAlarm=true in your toggle handler already
    }


    // ----- Battery optimization -----

    private boolean isIgnoringBatteryOptimizations(Context ctx) {
        if (Build.VERSION.SDK_INT < 23) return true;
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
    }

    private void openBatteryOptimizationPrompt() {
        if (Build.VERSION.SDK_INT < 23) return;

        Context ctx = requireContext();
        try {
            // Try direct “Ignore battery optimizations” request
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:" + ctx.getPackageName()));
            startActivity(i);
        } catch (Exception e1) {
            try {
                // Fallback to the list screen
                Intent i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                startActivity(i);
            } catch (Exception e2) {
                try {
                    // Fallback to app details
                    Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", ctx.getPackageName(), null));
                    startActivity(i);
                } catch (Exception ignored) {}
            }
        }
        Toast.makeText(ctx, getString(R.string.send_later_battery_msg), Toast.LENGTH_LONG).show();
    }


    private void promptBatteryOptimizationIfNeeded() {
        if (!isIgnoringBatteryOptimizations(requireContext())) {
            awaitingBatteryPrompt = true;
            openBatteryOptimizationPrompt();
        } else {
            // Already exempted — enable immediately
            setSendLaterChecked(true);
        }
    }
}
