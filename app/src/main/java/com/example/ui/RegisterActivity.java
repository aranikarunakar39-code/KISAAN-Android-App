package com.example.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.MainActivity;
import com.example.R;
import com.example.data.IndianLocations;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.databinding.ActivityRegisterBinding;

import java.util.List;

public class RegisterActivity extends AppCompatActivity {
    private ActivityRegisterBinding binding;
    private IndianLocations locations;
    private KisaanRepository repository;
    private SessionManager sessionManager;
    private String selectedState = "";
    private String selectedDistrict = "";
    private String selectedLanguageLabel = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        locations = IndianLocations.getInstance(this);
        repository = new KisaanRepository(this);
        sessionManager = new SessionManager(this);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        setupStateAndDistrictDropdowns();
        setupLanguageDropdown();

        binding.btnRegisterSubmit.setOnClickListener(v -> attemptRegistration());
        binding.btnLinkToLogin.setOnClickListener(v -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
    }

    private void setupStateAndDistrictDropdowns() {
        List<String> states = locations.getStatesAndUts();
        ArrayAdapter<String> stateAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, states);
        binding.actvState.setAdapter(stateAdapter);

        binding.actvState.setOnItemClickListener((parent, view, position, id) -> {
            selectedState = (String) parent.getItemAtPosition(position);
            selectedDistrict = "";
            binding.tilState.setError(null);
            binding.tilDistrict.setError(null);
            binding.actvDistrict.setText("", false);

            List<String> districts = locations.getDistrictsFor(selectedState);
            ArrayAdapter<String> distAdapter = new ArrayAdapter<>(
                    this, android.R.layout.simple_dropdown_item_1line, districts);
            binding.actvDistrict.setAdapter(distAdapter);
            binding.actvDistrict.setEnabled(!districts.isEmpty());
        });

        binding.actvDistrict.setOnItemClickListener((parent, view, position, id) -> {
            selectedDistrict = (String) parent.getItemAtPosition(position);
            binding.tilDistrict.setError(null);
        });
    }

    private void setupLanguageDropdown() {
        ArrayAdapter<String> langAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, LocaleHelper.LANGUAGE_LABELS);
        binding.actvLanguage.setAdapter(langAdapter);

        String defaultLabel = LocaleHelper.labelFromCode(sessionManager.getLanguageCode());
        selectedLanguageLabel = defaultLabel;
        binding.actvLanguage.setText(defaultLabel, false);

        binding.actvLanguage.setOnItemClickListener((parent, view, position, id) -> {
            selectedLanguageLabel = (String) parent.getItemAtPosition(position);
            binding.tilLanguage.setError(null);
        });
    }

    private void attemptRegistration() {
        binding.tilFullName.setError(null);
        binding.tilPhone.setError(null);
        binding.tilState.setError(null);
        binding.tilDistrict.setError(null);
        binding.tilLanguage.setError(null);

        String name = binding.etFullName.getText() != null
                ? binding.etFullName.getText().toString().trim() : "";
        String phone = binding.etPhone.getText() != null
                ? binding.etPhone.getText().toString().trim() : "";
        String stateText = binding.actvState.getText() != null
                ? binding.actvState.getText().toString().trim() : selectedState;
        String districtText = binding.actvDistrict.getText() != null
                ? binding.actvDistrict.getText().toString().trim() : selectedDistrict;
        String langText = binding.actvLanguage.getText() != null
                ? binding.actvLanguage.getText().toString().trim() : selectedLanguageLabel;

        boolean valid = true;
        if (name.length() < 2) {
            binding.tilFullName.setError(getString(R.string.err_name_required));
            valid = false;
        }
        if (!KisaanRepository.isValidPhone(phone)) {
            binding.tilPhone.setError(getString(R.string.err_phone_invalid));
            valid = false;
        }
        if (stateText.isEmpty() || locations.getDistrictsFor(stateText).isEmpty()) {
            binding.tilState.setError(getString(R.string.err_state_required));
            valid = false;
        }
        if (districtText.isEmpty() || !locations.getDistrictsFor(stateText).contains(districtText)) {
            binding.tilDistrict.setError(getString(R.string.err_district_required));
            valid = false;
        }
        if (langText.isEmpty()) {
            binding.tilLanguage.setError(getString(R.string.err_language_required));
            valid = false;
        }
        if (!valid) return;

        String langCode = LocaleHelper.codeFromLabel(langText);
        long farmerId = repository.registerFarmer(name, phone, stateText, districtText, langCode);
        if (farmerId == -2L) {
            binding.tilPhone.setError(getString(R.string.err_phone_exists));
            return;
        }
        if (farmerId <= 0L) {
            Toast.makeText(this, getString(R.string.err_registration_failed), Toast.LENGTH_SHORT).show();
            return;
        }

        sessionManager.saveFarmerSession(farmerId, phone, langCode);
        LocaleHelper.applyLanguage(langCode);

        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
