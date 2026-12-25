package com.example.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.MainActivity;
import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.databinding.ActivityLoginBinding;
import com.example.model.Farmer;

public class LoginActivity extends AppCompatActivity {
    private ActivityLoginBinding binding;
    private KisaanRepository repository;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        sessionManager = new SessionManager(this);

        binding.btnLoginBack.setOnClickListener(v -> finish());
        binding.btnLoginLanguage.setOnClickListener(v ->
                LocaleHelper.showLanguagePickerDialog(this, sessionManager, repository, -1L));
        binding.btnLoginSubmit.setOnClickListener(v -> attemptLogin());
        binding.btnLinkToRegister.setOnClickListener(v -> {
            startActivity(new Intent(this, RegisterActivity.class));
            finish();
        });
    }

    private void attemptLogin() {
        binding.tilLoginPhone.setError(null);
        String phone = binding.etLoginPhone.getText() != null
                ? binding.etLoginPhone.getText().toString().trim() : "";
        if (!KisaanRepository.isValidPhone(phone)) {
            binding.tilLoginPhone.setError(getString(R.string.err_phone_invalid));
            return;
        }
        Farmer farmer = repository.findFarmerByPhone(phone);
        if (farmer == null) {
            binding.tilLoginPhone.setError(getString(R.string.err_phone_not_found));
            return;
        }

        sessionManager.saveFarmerSession(farmer.id, farmer.phone, farmer.languageCode);
        LocaleHelper.applyLanguage(farmer.languageCode);

        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
