package com.wizdom13.boostify.ui.fragments;

import android.os.Bundle;

import androidx.annotation.Nullable;

import com.wizdom13.boostify.R;
import com.wizdom13.boostify.ui.fragments.base.BasePreferenceFragment;

public class CustomizationFragment extends BasePreferenceFragment {

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(R.xml.preference_customization, rootKey);
        setDisplayHomeAsUpEnabled(true);
        refreshToolbarTitle();
    }
}
