package com.wizdom13.boostify.ui.fragments.base;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.color.MaterialColors;
import com.wizdom13.boostify.R;

/**
 * Base class for non-Preference fragments that need to control the toolbar.
 * - Prefers the MaterialToolbar in the activity layout (NoActionBar setup).
 * - Falls back to the native ActionBar if no toolbar is found.
 */
public abstract class BaseFragment extends Fragment {

    private boolean wantHomeAsUp = false;

    /** Child fragments can override this to provide their screen title. */
    @Nullable
    protected CharSequence getScreenTitle() {
        AppCompatActivity act = (AppCompatActivity) getActivity();
        return act != null ? act.getTitle() : null;
    }

    /** Call from child fragments to show/hide the back arrow. */
    protected void setHomeAsUpEnabled(boolean enabled) {
        wantHomeAsUp = enabled;
        applyToolbarState();
    }

    /** Convenience: set a title immediately from child fragments if needed. */
    protected final void setToolbarTitle(CharSequence title) {
        AppCompatActivity act = (AppCompatActivity) requireActivity();
        MaterialToolbar tb = act.findViewById(R.id.toolbar);
        if (tb != null) {
            tb.setTitle(title);
        } else {
            ActionBar ab = act.getSupportActionBar();
            if (ab != null) ab.setTitle(title);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        applyToolbarState();
    }

    /** Applies the title and back arrow to the toolbar (or ActionBar). */
    protected void applyToolbarState() {
        AppCompatActivity act = (AppCompatActivity) requireActivity();
        CharSequence title = getScreenTitle();

        // Prefer the MaterialToolbar path
        MaterialToolbar tb = act.findViewById(R.id.toolbar);
        if (tb != null) {
            tb.setTitle(title);

            if (wantHomeAsUp) {
                tb.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
                int onSurface = MaterialColors.getColor(tb, com.google.android.material.R.attr.colorOnSurface, 0);
                tb.setNavigationIconTint(onSurface);
                tb.setNavigationOnClickListener(v ->
                        act.getOnBackPressedDispatcher().onBackPressed());
            } else {
                tb.setNavigationIcon(null);
                tb.setNavigationOnClickListener(null);
            }
            return;
        }

        // Fallback: native ActionBar (usually hidden with your NoActionBar theme)
        ActionBar ab = act.getSupportActionBar();
        if (ab != null) {
            ab.setTitle(title);
            ab.setDisplayHomeAsUpEnabled(wantHomeAsUp);
        }
    }
}
