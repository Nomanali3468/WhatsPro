package com.wizdom13.boostify.ui.sendlater;

import android.app.DatePickerDialog;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import com.wizdom13.boostify.R;

import java.util.Calendar;
import java.util.TimeZone;

public final class SendLaterRecurrenceUi {

    private SendLaterRecurrenceUi() {}

    /** Preferred: pass the host Activity so dialogs use a valid window token. */
    public static void init(final View root, final Activity hostActivity) {
        final Spinner spType = root.findViewById(R.id.spRepeatType);
        final View rowInterval = root.findViewById(R.id.rowInterval);
        final View groupWeekly = root.findViewById(R.id.groupWeekly);
        final Switch swUntil = root.findViewById(R.id.swUntil);
        final Button btnPickUntil = root.findViewById(R.id.btnPickUntil);
        final TextView tvUntil = root.findViewById(R.id.tvUntil);
        final Switch swCount = root.findViewById(R.id.swCount);
        final EditText etCount = root.findViewById(R.id.etCount);
        final View rowUntil = root.findViewById(R.id.rowUntil);
        final View rowCount = root.findViewById(R.id.rowCount);


        root.setTag(R.id.tag_until_millis, 0L);

        spType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String[] values = view.getResources().getStringArray(R.array.recurrence_type_values);
                String type = values[position];
                updateState(root, type);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        // initialize once with the current selection
        {
            int pos = spType.getSelectedItemPosition();
            String[] values = root.getResources().getStringArray(R.array.recurrence_type_values);
            String type = values[Math.max(0, Math.min(values.length - 1, pos))];
            updateState(root, type);
        }

        swUntil.setOnCheckedChangeListener((buttonView, isChecked) -> {
            btnPickUntil.setEnabled(isChecked);
            if (!isChecked) {
                root.setTag(R.id.tag_until_millis, 0L);
                tvUntil.setText("");
            }
        });

        btnPickUntil.setOnClickListener(v -> {
            final Calendar cal = Calendar.getInstance();
            Activity a = hostActivity != null ? hostActivity : tryFindActivity(root.getContext());
            if (a == null) { // graceful fallback: disable until picker
                return;
            }
            DatePickerDialog dlg = new DatePickerDialog(a, (picker, y, m, d) -> {
                Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                utc.set(Calendar.YEAR, y);
                utc.set(Calendar.MONTH, m);
                utc.set(Calendar.DAY_OF_MONTH, d);
                utc.set(Calendar.HOUR_OF_DAY, 0);
                utc.set(Calendar.MINUTE, 0);
                utc.set(Calendar.SECOND, 0);
                utc.set(Calendar.MILLISECOND, 0);
                long millis = utc.getTimeInMillis();
                root.setTag(R.id.tag_until_millis, millis);
                tvUntil.setText(String.format("%04d-%02d-%02d (UTC)", y, m + 1, d));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
            dlg.show();
        });

        swCount.setOnCheckedChangeListener((buttonView, isChecked) -> {
            etCount.setEnabled(isChecked);
            if (!isChecked) etCount.setText("");
        });
    }

    /** Backward-compatible: will try to find an Activity, but you should use the overload with Activity. */
    public static void init(final View root) {
        init(root, tryFindActivity(root.getContext()));
    }

    private static Activity tryFindActivity(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    /** Writes extras into the provided Intent (ACTION_SENDLATER_REGISTER). */
    public static void writeExtras(View root, Intent out) {
        final Spinner spType = root.findViewById(R.id.spRepeatType);
        final EditText etInterval = root.findViewById(R.id.etInterval);
        final EditText etCount = root.findViewById(R.id.etCount);

        String[] values = root.getResources().getStringArray(R.array.recurrence_type_values);
        int idx = spType.getSelectedItemPosition();
        String type = values[Math.max(0, Math.min(values.length - 1, idx))];
        out.putExtra("repeat", type);

        if (!"NONE".equals(type)) {
            int interval = 1;
            try { interval = Math.max(1, Integer.parseInt(safeText(etInterval))); } catch (Throwable ignore) {}
            out.putExtra("repeat_interval", interval);

            if ("WEEKLY".equals(type)) {
                int mask = 0;
                mask |= checked(root, R.id.cbSun) ? (1 << 0) : 0;
                mask |= checked(root, R.id.cbMon) ? (1 << 1) : 0;
                mask |= checked(root, R.id.cbTue) ? (1 << 2) : 0;
                mask |= checked(root, R.id.cbWed) ? (1 << 3) : 0;
                mask |= checked(root, R.id.cbThu) ? (1 << 4) : 0;
                mask |= checked(root, R.id.cbFri) ? (1 << 5) : 0;
                mask |= checked(root, R.id.cbSat) ? (1 << 6) : 0;
                out.putExtra("repeat_weekdays", mask);
            }

            long until = 0L;
            Object tag = root.getTag(R.id.tag_until_millis);
            if (tag instanceof Long) until = (Long) tag;
            if (until > 0) out.putExtra("repeat_until_utc", until);

            Switch swCount = root.findViewById(R.id.swCount);
            if (swCount != null && swCount.isChecked()) {
                int count = 0;
                try { count = Math.max(1, Integer.parseInt(safeText(etCount))); } catch (Throwable ignore) {}
                if (count > 0) out.putExtra("repeat_count", count);
            }
        }
    }

    private static boolean checked(View root, int id) {
        View v = root.findViewById(id);
        return (v instanceof CheckBox) && ((CheckBox) v).isChecked();
    }

    private static String safeText(EditText et) {
        CharSequence cs = et == null ? "" : et.getText();
        return cs == null ? "" : cs.toString().trim();
    }

    private static void updateState(View root, String type) {
        final View rowInterval   = root.findViewById(R.id.rowInterval);
        final View groupWeekly   = root.findViewById(R.id.groupWeekly);
        final Switch swUntil     = root.findViewById(R.id.swUntil);
        final Button btnPickUntil= root.findViewById(R.id.btnPickUntil);
        final TextView tvUntil   = root.findViewById(R.id.tvUntil);
        final View rowUntil      = root.findViewById(R.id.rowUntil);
        final Switch swCount     = root.findViewById(R.id.swCount);
        final EditText etCount   = root.findViewById(R.id.etCount);
        final boolean none       = "NONE".equals(type);
        final boolean weekly     = "WEEKLY".equals(type);

        // Show/hide interval & weekly day chips
        rowInterval.setVisibility(none ? View.GONE : View.VISIBLE);
        groupWeekly.setVisibility(weekly ? View.VISIBLE : View.GONE);

        // Disable/clear “Until” & “Count” when not repeating
        if (none) {
            if (swUntil.isChecked()) swUntil.setChecked(false);
            root.setTag(R.id.tag_until_millis, 0L);
            tvUntil.setText("");
            swUntil.setEnabled(false);
            btnPickUntil.setEnabled(false);
            tvUntil.setAlpha(0.5f);

            if (swCount.isChecked()) swCount.setChecked(false);
            swCount.setEnabled(false);
            etCount.setEnabled(false);
        } else {
            swUntil.setEnabled(true);
            btnPickUntil.setEnabled(swUntil.isChecked());
            tvUntil.setAlpha(btnPickUntil.isEnabled() ? 1f : 0.5f);

            swCount.setEnabled(true);
            etCount.setEnabled(swCount.isChecked());
        }
    }

}
