package com.example.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityAdminLoginBinding;

import java.util.Arrays;

public class AdminLoginActivity extends AppCompatActivity {
    private ActivityAdminLoginBinding binding;
    private KisaanRepository repository;
    private boolean isSetupMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (SessionManager.isAdminSessionActive()) {
            startActivity(new Intent(this, AdminDashboardActivity.class));
            finish();
            return;
        }

        binding = ActivityAdminLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        refreshMode();
        binding.btnAdminSubmit.setOnClickListener(v -> handleSubmit());
    }

    private void refreshMode() {
        isSetupMode = !repository.isAdminConfigured();
        if (isSetupMode) {
            binding.tvAdminTitle.setText(R.string.admin_setup_title);
            binding.tvAdminDesc.setText(R.string.admin_setup_desc);
            binding.tilAdminConfirm.setVisibility(View.VISIBLE);
            binding.btnAdminSubmit.setText(R.string.btn_claim_admin);
        } else {
            binding.tvAdminTitle.setText(R.string.admin_login_title);
            binding.tvAdminDesc.setText(R.string.admin_login_desc);
            binding.tilAdminConfirm.setVisibility(View.GONE);
            binding.btnAdminSubmit.setText(R.string.btn_admin_signin);
        }
    }

    private void handleSubmit() {
        binding.tilAdminUser.setError(null);
        binding.tilAdminPass.setError(null);
        binding.tilAdminConfirm.setError(null);

        String user = binding.etAdminUser.getText() != null
                ? binding.etAdminUser.getText().toString().trim() : "";
        String passStr = binding.etAdminPass.getText() != null
                ? binding.etAdminPass.getText().toString() : "";
        char[] passChars = passStr.toCharArray();

        try {
            if (isSetupMode) {
                String confirm = binding.etAdminConfirm.getText() != null
                        ? binding.etAdminConfirm.getText().toString() : "";
                if (user.length() < 3) {
                    binding.tilAdminUser.setError(getString(R.string.err_admin_user_short));
                    return;
                }
                if (passChars.length < 6) {
                    binding.tilAdminPass.setError(getString(R.string.err_admin_pass_short));
                    return;
                }
                if (!passStr.equals(confirm)) {
                    binding.tilAdminConfirm.setError(getString(R.string.err_admin_pass_mismatch));
                    return;
                }
                boolean claimed = repository.claimAdminAccount(user, passChars);
                if (!claimed) {
                    refreshMode();
                    Toast.makeText(this, getString(R.string.err_admin_claimed), Toast.LENGTH_SHORT).show();
                    return;
                }
                SessionManager.startAdminSession(user);
                openDashboard();
            } else {
                if (user.isEmpty() || passChars.length == 0) {
                    binding.tilAdminPass.setError(getString(R.string.err_admin_empty));
                    return;
                }
                if (repository.verifyAdminLogin(user, passChars)) {
                    SessionManager.startAdminSession(user);
                    openDashboard();
                } else {
                    binding.tilAdminPass.setError(getString(R.string.err_admin_invalid));
                }
            }
        } finally {
            Arrays.fill(passChars, '\0');
        }
    }

    private void openDashboard() {
        startActivity(new Intent(this, AdminDashboardActivity.class));
        finish();
    }
}
