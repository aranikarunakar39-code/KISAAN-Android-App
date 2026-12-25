package com.example.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.MainActivity;
import com.example.R;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.databinding.ActivityWelcomeBinding;

public class WelcomeActivity extends AppCompatActivity {
    private ActivityWelcomeBinding binding;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        sessionManager = new SessionManager(this);
        LocaleHelper.applyLanguage(sessionManager.getLanguageCode());
        super.onCreate(savedInstanceState);

        if (sessionManager.isFarmerLoggedIn()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        binding = ActivityWelcomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot());

        syncLanguageChip();

        binding.chipGroupLanguage.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            String code = "en";
            if (id == R.id.chipTe) code = "te";
            else if (id == R.id.chipHi) code = "hi";
            else if (id == R.id.chipTa) code = "ta";
            else if (id == R.id.chipKn) code = "kn";
            if (!code.equals(sessionManager.getLanguageCode())) {
                sessionManager.setLanguageCode(code);
                LocaleHelper.applyLanguage(code);
            }
        });

        binding.btnGoRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));

        binding.btnGoLogin.setOnClickListener(v ->
                startActivity(new Intent(this, LoginActivity.class)));

        binding.btnAdminPortal.setOnClickListener(v ->
                startActivity(new Intent(this, AdminLoginActivity.class)));
    }

    private void syncLanguageChip() {
        String code = sessionManager.getLanguageCode();
        int chipId = R.id.chipEn;
        if ("te".equals(code)) chipId = R.id.chipTe;
        else if ("hi".equals(code)) chipId = R.id.chipHi;
        else if ("ta".equals(code)) chipId = R.id.chipTa;
        else if ("kn".equals(code)) chipId = R.id.chipKn;
        binding.chipGroupLanguage.check(chipId);
    }
}
