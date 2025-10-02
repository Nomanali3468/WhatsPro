package com.wizdom13.boostify.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.wizdom13.boostify.activities.base.BaseActivity;
import com.wizdom13.boostify.databinding.ActivityAboutBinding;

public class AboutActivity extends BaseActivity {


    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.wizdom13.boostify.databinding.ActivityAboutBinding binding = ActivityAboutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.btnTelegram.setOnClickListener(v -> {
            Intent intent = new Intent();
            intent.setAction(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("https://t.me/BoostifyWA"));
            startActivity(intent);
        });
        binding.btnGithub.setOnClickListener(view -> {
            Intent intent = new Intent();
            intent.setAction(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("https://github.com/wizdom13/boostify"));
            startActivity(intent);
        });
    }
}
