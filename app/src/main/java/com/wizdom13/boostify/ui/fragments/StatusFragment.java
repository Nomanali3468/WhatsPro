package com.wizdom13.boostify.ui.fragments;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import android.text.Spannable;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.style.ForegroundColorSpan;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;
import androidx.preference.PreferenceManager;

import com.wizdom13.boostify.App;
import com.wizdom13.boostify.BuildConfig;
import com.wizdom13.boostify.R;
import com.wizdom13.boostify.activities.MainActivity;
import com.wizdom13.boostify.databinding.FragmentHomeBinding;
import com.wizdom13.boostify.ui.fragments.base.BaseFragment;
import com.wizdom13.boostify.utils.FilePicker;
import com.wizdom13.boostify.xposed.core.FeatureLoader;
import com.wizdom13.boostify.xposed.utils.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;

import rikka.core.util.IOUtils;

public class StatusFragment extends BaseFragment {

    private FragmentHomeBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        var intentFilter = new IntentFilter(BuildConfig.APPLICATION_ID + ".RECEIVER_WPP");
        ContextCompat.registerReceiver(requireContext(), new BroadcastReceiver() {

            @Override
            public void onReceive(Context context, Intent intent) {
                try {
                    if (FeatureLoader.PACKAGE_WPP.equals(intent.getStringExtra("PKG")))
                        receiverBroadcastWpp(context, intent);
                    else
                        receiverBroadcastBusiness(context, intent);
                } catch (Exception ignored) {
                }
            }
        }, intentFilter, ContextCompat.RECEIVER_EXPORTED);
    }

    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);

        checkStateWpp(requireActivity());

        binding.rebootBtn.setOnClickListener(view -> {
            App.getInstance().restartApp(FeatureLoader.PACKAGE_WPP);
            disableWpp(requireActivity());
        });

        binding.rebootBtn2.setOnClickListener(view -> {
            App.getInstance().restartApp(FeatureLoader.PACKAGE_BUSINESS);
            disableBusiness(requireActivity());
        });

        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        setHomeAsUpEnabled(true);
    }

    @Override
    protected CharSequence getScreenTitle() {
        return getString(R.string.title_status); // add this string if you don’t have it
    }

    @SuppressLint("StringFormatInvalid")
    private void receiverBroadcastBusiness(Context context, Intent intent) {
        binding.statusTitle3.setText(R.string.business_in_background);
        var version = intent.getStringExtra("VERSION");
        String[] arrWpp = context.getResources().getStringArray(R.array.supported_versions_business);
        java.util.List<String> supported_list = new java.util.ArrayList<>(arrWpp.length);
        for (String s : arrWpp) {
            if (s != null && s.length() > 1) {
                char c = Character.toUpperCase(s.charAt(0));
                if (c == 'G' || c == 'O' || c == 'R') s = s.substring(1);
            }
            supported_list.add(s);
        }        
        if (version != null && supported_list.stream().anyMatch(s -> version.startsWith(s.replace(".xx", "")))) {
            binding.statusSummary3.setText(getString(R.string.version_s, version));
            binding.status3.setCardBackgroundColor(context.getColor(R.color.material_state_green));
        } else {
            binding.statusSummary3.setText(getString(R.string.version_s_not_listed, version));
            binding.status3.setCardBackgroundColor(context.getColor(R.color.material_state_yellow));
        }
        binding.rebootBtn2.setVisibility(View.VISIBLE);
        binding.statusSummary3.setVisibility(View.VISIBLE);
        binding.statusIcon3.setImageResource(R.drawable.ic_round_check_circle_24);
    }

    @SuppressLint("StringFormatInvalid")
    private void receiverBroadcastWpp(Context context, Intent intent) {
        binding.statusTitle2.setText(R.string.whatsapp_in_background);
        var version = intent.getStringExtra("VERSION");
        String[] arrWpp = context.getResources().getStringArray(R.array.supported_versions_wpp);
        java.util.List<String> supported_list = new java.util.ArrayList<>(arrWpp.length);
        for (String s : arrWpp) {
            if (s != null && s.length() > 1) {
                char c = Character.toUpperCase(s.charAt(0));
                if (c == 'G' || c == 'O' || c == 'R') s = s.substring(1);
            }
            supported_list.add(s);
        }
        if (version != null && supported_list.stream().anyMatch(s -> version.startsWith(s.replace(".xx", "")))) {
            binding.statusSummary1.setText(getString(R.string.version_s, version));
            binding.status2.setCardBackgroundColor(context.getColor(R.color.material_state_green));
        } else {
            binding.statusSummary1.setText(getString(R.string.version_s_not_listed, version));
            binding.status2.setCardBackgroundColor(context.getColor(R.color.material_state_yellow));
        }
        binding.rebootBtn.setVisibility(View.VISIBLE);
        binding.statusSummary1.setVisibility(View.VISIBLE);
        binding.statusIcon2.setImageResource(R.drawable.ic_round_check_circle_24);
    }

    private static @NonNull JSONObject getJsonObject(SharedPreferences prefs) throws JSONException {
        var entries = prefs.getAll();
        var JSOjsonObject = new JSONObject();
        for (var entry : entries.entrySet()) {
            var type = new JSONObject();
            var keyValue = entry.getValue();
            if (keyValue instanceof HashSet<?> hashSet) {
                keyValue = new JSONArray(new ArrayList<>(hashSet));
            }
            type.put("type", keyValue.getClass().getSimpleName());
            type.put("value", keyValue);
            JSOjsonObject.put(entry.getKey(), type);
        }
        return JSOjsonObject;
    }

    @SuppressLint("StringFormatInvalid")
    private void checkStateWpp(FragmentActivity activity) {

        if (MainActivity.isXposedEnabled()) {
            binding.statusIcon.setImageResource(R.drawable.ic_round_check_circle_24);
            binding.statusTitle.setText(R.string.module_enabled);
            binding.statusSummary.setText(String.format(getString(R.string.version_s), BuildConfig.VERSION_NAME));
            binding.status.setCardBackgroundColor(activity.getColor(R.color.material_state_green));
        } else {
            binding.statusIcon.setImageResource(R.drawable.ic_round_error_outline_24);
            binding.statusTitle.setText(R.string.module_disabled);
            binding.status.setCardBackgroundColor(activity.getColor(R.color.material_state_red));
            binding.statusSummary.setVisibility(View.GONE);
        }

        boolean isOriginal = App.isOriginalPackage();
        if (isInstalled(FeatureLoader.PACKAGE_WPP) && isOriginal) {
            disableWpp(activity);
        } else {
            binding.status2.setVisibility(View.GONE);
        }
        if (isInstalled(FeatureLoader.PACKAGE_BUSINESS)
                && isInstalled(FeatureLoader.MODEL_BUSINESS)
                && isOriginal) {
            disableBusiness(activity);
        } else {
            binding.status3.setVisibility(View.GONE);
        }

        checkWpp(activity);
        binding.deviceName.setText(Build.MANUFACTURER);
        binding.sdk.setText(String.valueOf(Build.VERSION.SDK_INT));
        binding.modelName.setText(Build.DEVICE);
        if (App.isOriginalPackage()) {
            binding.listWpp.setText(colorizeVersions(activity, activity.getResources().getStringArray(R.array.supported_versions_wpp)));
        } else {
            binding.listWppTitle.setVisibility(View.GONE);
            binding.listWpp.setVisibility(View.GONE);
        }
        binding.listBusiness.setText(colorizeVersions(activity, activity.getResources().getStringArray(R.array.supported_versions_business)));
    }

    private boolean isInstalled(String packageWpp) {
        try {
            App.getInstance().getPackageManager().getPackageInfo(packageWpp, 0);
            return true;
        } catch (Exception ignored) {
        }
        return false;
    }

    private void disableBusiness(FragmentActivity activity) {
        binding.statusIcon3.setImageResource(R.drawable.ic_round_error_outline_24);
        binding.statusTitle3.setText(R.string.business_is_not_running_or_has_not_been_activated_in_lsposed);
        binding.status3.setCardBackgroundColor(activity.getColor(R.color.material_state_red));
        binding.statusSummary3.setVisibility(View.GONE);
        binding.rebootBtn2.setVisibility(View.GONE);
    }

    private void disableWpp(FragmentActivity activity) {
        binding.statusIcon2.setImageResource(R.drawable.ic_round_error_outline_24);
        binding.statusTitle2.setText(R.string.whatsapp_is_not_running_or_has_not_been_activated_in_lsposed);
        binding.status2.setCardBackgroundColor(activity.getColor(R.color.material_state_red));
        binding.statusSummary1.setVisibility(View.GONE);
        binding.rebootBtn.setVisibility(View.GONE);
    }

    private static void checkWpp(FragmentActivity activity) {
        Intent checkWpp = new Intent(BuildConfig.APPLICATION_ID + ".CHECK_WPP");
        activity.sendBroadcast(checkWpp);
    }


    private CharSequence colorizeVersions(Context ctx, String[] rawItems) {
        int green;
        int orange;
        int red;
        try { green = ContextCompat.getColor(ctx, R.color.material_state_green); } catch (Exception e) { green = 0xFF2E7D32; }
        try { orange = ContextCompat.getColor(ctx, R.color.material_state_yellow); } catch (Exception e) { orange = 0xFFEF6C00; }
        try { red = ContextCompat.getColor(ctx, R.color.material_state_red); } catch (Exception e) { red = 0xFFC62828; }

        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (rawItems == null) return sb;
        for (int i = 0; i < rawItems.length; i++) {
            String raw = rawItems[i];
            if (raw == null || raw.length() < 2) continue;
            char flag = Character.toUpperCase(raw.charAt(0));
            String ver = raw.substring(1); // hide the G/O/R prefix
            SpannableString span = new SpannableString(ver);
            int color = -1;
            if (flag == 'G') color = green;
            else if (flag == 'O') color = orange;
            else if (flag == 'R') color = red;

            if (color != -1) {
                span.setSpan(new ForegroundColorSpan(color), 0, ver.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            sb.append(span);
            if (i < rawItems.length - 1) sb.append("  ");
        }
        return sb;
    }


    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}