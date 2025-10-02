package com.wizdom13.boostify.ui.fragments;

import android.os.Bundle;

import androidx.annotation.Nullable;

import com.wizdom13.boostify.R;
import com.wizdom13.boostify.ui.fragments.base.BasePreferenceFragment;

public class PrivacyFragment extends BasePreferenceFragment {

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(R.xml.preference_privacy, rootKey);
        setDisplayHomeAsUpEnabled(true);
        refreshToolbarTitle();
    }

    // Example (when needed):
    // private void openEditor() {
    //     Intent i = new Intent(requireContext(), com.wizdom13.boostify.activities.TextEditorActivity.class);
    //     i.putExtra("mode", "privacy_rules");
    //     launchForResult(i);
    // }
    //
    // @Override
    // protected void onActivityResultCompat(ActivityResult result) {
    //     if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
    //         // Handle returned data
    //     }
    // }
}
