package com.wizdom13.boostify.ui.fragments.base;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.MenuItem;
import android.content.SharedPreferences;


import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.color.MaterialColors;

import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.R;

import java.util.Locale;
import java.util.Map;

/**
 * Base fragment for all preference screens.
 * - Prefers MaterialToolbar (Theme.Material3.*.NoActionBar).
 * - Falls back to native ActionBar only if no Toolbar exists.
 * - Adds a settings search in the Toolbar; filters current PreferenceScreen live.
 * - Provides Activity Result API helpers for child fragments.
 */
public abstract class BasePreferenceFragment extends PreferenceFragmentCompat {

    private boolean wantHomeAsUp = false;

    // Activity Result API launchers
    private ActivityResultLauncher<Intent> startForResult;
    private ActivityResultLauncher<String[]> requestPerms;

    // Search state
    private SearchView searchView;

    private boolean prefsDirty = false;

    private final SharedPreferences.OnSharedPreferenceChangeListener restartListener =
            (sp, key) -> { prefsDirty = true; };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        startForResult = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                this::onActivityResultCompat
        );

        requestPerms = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                this::onPermissionsResultCompat
        );
    }

    /** Root (General) -> false; child screens (Home/Privacy/Media/Customization) -> true. */
    protected void setDisplayHomeAsUpEnabled(boolean enabled) {
        wantHomeAsUp = enabled;
        applyBarState();
        attachSearchToToolbar();
    }

    /** Let children force a title refresh after they load preferences. */
    protected void refreshToolbarTitle() {
        applyBarState();
    }

    @Override
    public void onResume() {
        super.onResume();
        // 1) Ensure nav + title reflect this screen
        applyBarState();
        // 2) (Re)attach the search menu (menu inflation can clear the title)
        attachSearchToToolbar();
        // 3) If no active search, show full list and ensure the title is applied
        if (searchView == null || searchView.isIconified()) {
            filterPreferences("");
            applyBarState();
        }
        SharedPreferences sp = getPreferenceManager().getSharedPreferences();
        if (sp != null) sp.registerOnSharedPreferenceChangeListener(restartListener);
    }

    @Override
    public void onPause() {
        super.onPause();
        SharedPreferences sp = getPreferenceManager().getSharedPreferences();
        if (sp != null) sp.unregisterOnSharedPreferenceChangeListener(restartListener);

        if (prefsDirty) {
            // Tell the WhatsApp process to show the restart dialog on next resume
            Intent i = new Intent(BuildConfig.APPLICATION_ID + ".MANUAL_RESTART");
            requireContext().sendBroadcast(i);
            prefsDirty = false;
        }
    }


    /** Apply title + Up navigation. Prefer Toolbar; fallback to ActionBar. */
    private void applyBarState() {
        if (!isAdded()) return;

        AppCompatActivity act = (AppCompatActivity) requireActivity();
        CharSequence title = getCurrentTitleOrApp(act);

        // --- Prefer Toolbar ---
        MaterialToolbar tb = act.findViewById(R.id.toolbar);
        if (tb != null) {
            tb.setTitle(title);

            if (wantHomeAsUp) {
                tb.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
                int onSurface = MaterialColors.getColor(tb, com.google.android.material.R.attr.colorOnSurface, 0);
                tb.setNavigationIconTint(onSurface);
                tb.setNavigationOnClickListener(v -> act.getOnBackPressedDispatcher().onBackPressed());
            } else {
                tb.setNavigationIcon(null);
                tb.setNavigationOnClickListener(null);
            }
            return;
        }

        // --- Fallback: native ActionBar ---
        ActionBar ab = act.getSupportActionBar();
        if (ab != null) {
            ab.setTitle(title);
            ab.setDisplayShowHomeEnabled(false);
            ab.setDisplayUseLogoEnabled(false);
            ab.setLogo(null);
            ab.setDisplayHomeAsUpEnabled(wantHomeAsUp);
        }
    }

    /* ---------------------- Toolbar search ---------------------- */

    private void attachSearchToToolbar() {
        if (!isAdded()) return;

        AppCompatActivity act = (AppCompatActivity) requireActivity();
        MaterialToolbar tb = act.findViewById(R.id.toolbar);
        if (tb == null) return;

        // Build a simple "search only" menu like WhatsApp settings
        tb.getMenu().clear();
        tb.inflateMenu(R.menu.menu_prefs_search);

        final MenuItem item = tb.getMenu().findItem(R.id.action_search);
        if (item == null) return;

        searchView = (SearchView) item.getActionView();
        if (searchView == null) return;

        searchView.setQueryHint(getString(R.string.search_settings));
        searchView.setIconifiedByDefault(true);
        searchView.setSubmitButtonEnabled(false);

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String query) {
                filterPreferences(query);
                return true;
            }
            @Override public boolean onQueryTextChange(String newText) {
                filterPreferences(newText);
                return true;
            }
        });

        // Capture current title so we can restore it when search collapses
        final CharSequence toolbarTitle = getCurrentTitleOrApp(act);

        item.setOnActionExpandListener(new MenuItem.OnActionExpandListener() {
            @Override public boolean onMenuItemActionExpand(MenuItem menuItem) {
                // While expanded, SearchView replaces the title — expected.
                return true;
            }
            @Override public boolean onMenuItemActionCollapse(MenuItem menuItem) {
                // Reset list and restore title when search collapses
                filterPreferences("");
                MaterialToolbar tbLocal = act.findViewById(R.id.toolbar);
                if (tbLocal != null) {
                    tbLocal.setTitle(toolbarTitle);
                } else {
                    ActionBar ab = act.getSupportActionBar();
                    if (ab != null) ab.setTitle(toolbarTitle);
                }
                return true;
            }
        });

        // Ensure the current screen title is shown when search is not expanded
        if (!item.isActionViewExpanded()) {
            applyBarState();
        }
    }

    private void filterPreferences(String query) {
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) return;

        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        filterGroup(screen, q);
        screen.setVisible(true); // root stays visible
    }

    private boolean filterGroup(PreferenceGroup group, String q) {
        boolean anyVisible = TextUtils.isEmpty(q); // if no query, default to visible

        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference p = group.getPreference(i);
            boolean childVisible;

            if (p instanceof PreferenceGroup) {
                childVisible = filterGroup((PreferenceGroup) p, q);
            } else {
                childVisible = TextUtils.isEmpty(q) || matches(p, q);
            }

            p.setVisible(childVisible);
            anyVisible = anyVisible || childVisible;
        }

        if (group instanceof PreferenceCategory) {
            group.setVisible(anyVisible);
        }
        return anyVisible;
    }

    private boolean matches(Preference p, String q) {
        CharSequence t = p.getTitle();
        CharSequence s = p.getSummary();
        String k = p.getKey();

        return (t != null && t.toString().toLowerCase(Locale.ROOT).contains(q))
                || (s != null && s.toString().toLowerCase(Locale.ROOT).contains(q))
                || (!TextUtils.isEmpty(k) && k.toLowerCase(Locale.ROOT).contains(q));
    }

    private @Nullable CharSequence getCurrentTitleOrApp(AppCompatActivity act) {
        return getPreferenceScreen() != null && getPreferenceScreen().getTitle() != null
                ? getPreferenceScreen().getTitle()
                : act.getTitle();
    }

    /* ---------------------- Activity Result API helpers ---------------------- */

    /** Launch any Intent for result from child fragments. */
    protected final void launchForResult(Intent intent) {
        if (startForResult != null) startForResult.launch(intent);
    }

    /** Request one or more runtime permissions from child fragments. */
    protected final void requestPermissionsCompat(String... permissions) {
        if (requestPerms != null) requestPerms.launch(permissions);
    }

    /** Override in child fragments to receive results from launchForResult(...). */
    protected void onActivityResultCompat(ActivityResult result) {
        // default no-op
    }

    /** Override in child fragments to receive permission outcomes. */
    protected void onPermissionsResultCompat(Map<String, Boolean> grantResults) {
        // default no-op
    }
}
