package com.wizdom13.boostify.ui.fragments;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import com.wizdom13.boostify.R;
import com.wizdom13.boostify.ui.sendlater.SendLaterRecurrenceUi;
import android.content.Context;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.util.Log;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import androidx.core.content.ContextCompat;
import android.content.Intent;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;

import com.wizdom13.boostify.stores.ScheduleStoreAdapter;
import com.wizdom13.boostify.stores.ScheduleStore;
import com.wizdom13.boostify.ui.fragments.base.BasePreferenceFragment;
import com.wizdom13.boostify.common.IntentActions;

import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.lang.ref.WeakReference;

public class SendLaterQueueFragment extends BasePreferenceFragment {

    private static WeakReference<SendLaterQueueFragment> sActive = new WeakReference<>(null);

    private final BroadcastReceiver slChangedReceiver = new BroadcastReceiver() {
        @Override 
        public void onReceive(Context ctx, Intent i) {
            Activity a = getActivity();
            if (a == null) return;
            a.runOnUiThread(() -> {
                if (!isAdded() || isDetached()) return;
                // tiny debounce avoids any edge race with prefs
                a.getMainExecutor().execute(this::noop);
                refresh();
            });
        }
        private void noop() {}
    };       

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
        setPreferenceScreen(screen);

        PreferenceCategory cat = new PreferenceCategory(requireContext());
        cat.setTitle("Scheduled Messages");
        screen.addPreference(cat);

        populate(cat);
    }

    @Override
    public void onStart() {
        super.onStart();
        sActive = new WeakReference<>(this);        
        IntentFilter f = new IntentFilter(IntentActions.ACTION_SENDLATER_CHANGED);
        // Not exported; only our app can deliver due to setPackage(...) above
        ContextCompat.registerReceiver(requireActivity(), slChangedReceiver, f,
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public void onStop() {
        try { requireActivity().unregisterReceiver(slChangedReceiver); } catch (Throwable ignore) {}
        if (sActive.get() == this) sActive = new WeakReference<>(null);
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void populate(PreferenceCategory cat) {
        cat.removeAll();
        Context ctx = requireContext();
        List<ScheduleStoreAdapter.Item> items = ScheduleStoreAdapter.list(ctx);

        Log.i("SLQueue", "populate(): loaded " + (items == null ? 0 : items.size()) + " item(s)");

        if (items == null || items.isEmpty()) {
            Preference empty = new Preference(ctx);
            empty.setSelectable(false);
            empty.setTitle("No scheduled items");
            empty.setSummary("Use Send Later to schedule messages, then manage them here.");
            cat.addPreference(empty);
            return;
        }

        for (ScheduleStoreAdapter.Item it : items) {
            Preference p = new Preference(ctx);
            p.setKey("sl_" + it.getId());
            p.setTitle(renderTitle(it));
            p.setSummary(renderSummary(it));
            p.setOnPreferenceClickListener(pref -> {
                showItemDialog(it);
                return true;
            });
            cat.addPreference(p);
        }
    }

    private String renderTitle(ScheduleStoreAdapter.Item it) {
        String who = (it.getName() != null && !it.getName().isEmpty())
                     ? it.getName()
                     : (it.getTarget() != null && !it.getTarget().isEmpty() ? it.getTarget() : "(unknown)");
        String when = DateFormat.format("yyyy-MM-dd HH:mm:ss", new Date(it.getAt())).toString();
        return who + "  •  " + when;
    }

    private String renderSummary(ScheduleStoreAdapter.Item it) {
        if (it.getUri() != null && !it.getUri().isEmpty()) {
            String cap = (it.getMessage() != null) ? it.getMessage() : "";
            String mime = (it.getMime() != null) ? it.getMime() : "media";
            return String.format(Locale.US, "Media: %s  %s", mime, cap);
        }
        return it.getMessage() != null ? it.getMessage() : "(no message)";
    }

    private void showItemDialog(ScheduleStoreAdapter.Item it) {
        String who = (it.getName() != null && !it.getName().isEmpty())
                     ? it.getName()
                     : (it.getTarget() != null && !it.getTarget().isEmpty() ? it.getTarget() : "(unknown)");
        String when = DateFormat.format("yyyy-MM-dd HH:mm:ss", new Date(it.getAt())).toString();
        new AlertDialog.Builder(requireContext())
                .setTitle("Scheduled item")
                .setMessage(renderSummary(it) + "\n\nTarget: " + who + "\n\nTime: " + when)
                .setNegativeButton("Close", null)

                .setPositiveButton("Delete", (d, w) -> {
                    ScheduleStoreAdapter.cancelAlarm(requireContext(), it);
                    ScheduleStoreAdapter.delete(requireContext(), it.getId());
                    refresh();
                })
                .show();
    }

    private void refresh() {
        Log.d("SLQueue", "refresh() called; items=" + ScheduleStore.getAll(requireContext()).length());        
        if (!isAdded()) return;
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null || screen.getPreferenceCount() == 0) return;
        PreferenceCategory cat = (PreferenceCategory) screen.getPreference(0);
        cat.removeAll();
        populate(cat);
    }

    /** Can be called from receivers; no-op if screen isn't visible. */
    public static void requestRefresh() {
        SendLaterQueueFragment f = sActive.get();
        if (f == null) return;
        Activity a = f.getActivity();
        if (a == null || a.isFinishing()) return;
        a.runOnUiThread(() -> {
            if (!f.isAdded() || f.isDetached()) return;
            f.refresh();
        });
    }

    // === BOOSTIFY: Recurrence UI helpers (BEGIN)
    /** Inflate and initialize the recurrence section. Call this when building the "Schedule" dialog. */
    private View inflateRecurrenceSection(Context ctx) {
        View v = LayoutInflater.from(ctx).inflate(R.layout.dialog_send_later_recurrence, null, false);
        SendLaterRecurrenceUi.init(v);
        return v;
    }

    /** Append recurrence extras to the registration intent right before sending ACTION_SENDLATER_REGISTER. */
    private void applyRecurrenceExtras(View recurrenceView, Intent out) {
        if (recurrenceView == null || out == null) return;
        SendLaterRecurrenceUi.writeExtras(recurrenceView, out);
    }

    /** Convenience dialog that adds recurrence UI and sends ACTION_SENDLATER_REGISTER. 
     *  Call this if you want a ready-made dialog from this fragment. */
    private void showScheduleDialogWithRecurrence(Context ctx, View existingMainContentView, Intent baseRegisterIntent) {
        AlertDialog.Builder b = new AlertDialog.Builder(ctx);
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        if (existingMainContentView != null) container.addView(existingMainContentView);

        View recView = inflateRecurrenceSection(ctx);
        container.addView(recView);

        b.setView(container);
        b.setPositiveButton(android.R.string.ok, (d, w) -> {
            Intent i = baseRegisterIntent == null
                    ? new Intent(IntentActions.ACTION_SENDLATER_REGISTER).setPackage(ctx.getPackageName())
                    : new Intent(baseRegisterIntent);
            // IMPORTANT: your caller must have already put the standard extras (jid/message or uri/mime/caption, when, id, requestCode, displayName, etc.) on baseRegisterIntent.
            applyRecurrenceExtras(recView, i);
            ctx.sendBroadcast(i);
        });
        b.setNegativeButton(android.R.string.cancel, null);
        b.show();
    }
    // === BOOSTIFY: Recurrence UI helpers (END)

}