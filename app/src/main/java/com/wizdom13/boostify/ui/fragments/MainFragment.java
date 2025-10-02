package com.wizdom13.boostify.ui.fragments;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;

import com.wizdom13.boostify.R;
import com.wizdom13.boostify.activities.AboutActivity;
import com.wizdom13.boostify.ui.fragments.base.BasePreferenceFragment;

public class MainFragment extends BasePreferenceFragment {

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(R.xml.preference_main, rootKey);

        // Root screen: no back arrow
        setDisplayHomeAsUpEnabled(false);
        refreshToolbarTitle();

        // Existing jump links
        setupNav("nav_status_prefs",        new StatusFragment(),        "StatusPreferences");
        setupNav("nav_privacy_prefs",       new PrivacyFragment(),       "PrivacyPreferences");
        setupNav("nav_media_prefs",         new MediaFragment(),         "MediaPreferences");
        setupNav("nav_customization_prefs", new CustomizationFragment(), "CustomizationPreferences");
        setupNav("nav_backup_restore",      new BackupRestoreFragment(), "BackupRestorePreferences");
        setupNav("nav_imp_exp_prefs",       new ImportExportFragment(),  "ImportExportPreferences");
        setupNav("nav_home_prefs",          new HomeFragment(),          "HomePreferences");
        setupNav("nav_conv_prefs",          new ConversationFragment(),  "ConversationPreferences");        
        setupNav("nav_general_prefs",       new GeneralFragment(),       "GeneralPreferences");

        // NEW: About
        Preference about = findPreference("nav_about");
        if (about != null) {
            about.setOnPreferenceClickListener(p -> {
                startActivity(new Intent(requireContext(), AboutActivity.class));
                return true;
            });
        }
    }

    private void setupNav(String key, Fragment target, String tag) {
        Preference p = findPreference(key);
        if (p != null) {
            p.setOnPreferenceClickListener(pref -> {
                requireActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.main_container, target, tag)
                        .addToBackStack(tag)
                        .commit();
                return true;
            });
        }
    }

}
