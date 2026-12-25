package com.example.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.R;
import com.example.data.IndianLocations;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.model.Farmer;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {
    private KisaanRepository repo;
    private SessionManager session;
    private Farmer farmer;

    private TextInputLayout tilName;
    private TextInputLayout tilState;
    private TextInputLayout tilDistrict;
    private TextInputLayout tilLang;
    private TextInputEditText etName;
    private TextInputEditText etPhone;
    private MaterialAutoCompleteTextView actvState;
    private MaterialAutoCompleteTextView actvDistrict;
    private MaterialAutoCompleteTextView actvLang;
    private TextView tvHeaderName;
    private TextView tvHeaderLoc;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        EdgeToEdgeHelper.enable(
                this,
                findViewById(R.id.rootProfile),
                findViewById(R.id.toolbar),
                findViewById(R.id.scrollProfile)
        );

        repo = new KisaanRepository(this);
        session = new SessionManager(this);
        farmer = repo.findFarmerById(session.getFarmerId());
        if (farmer == null) {
            finish();
            return;
        }

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvHeaderName = findViewById(R.id.tvProfileHeaderName);
        tvHeaderLoc = findViewById(R.id.tvProfileHeaderLocation);
        tilName = findViewById(R.id.tilProfileName);
        tilState = findViewById(R.id.tilProfileState);
        tilDistrict = findViewById(R.id.tilProfileDistrict);
        tilLang = findViewById(R.id.tilProfileLang);
        etName = findViewById(R.id.etProfileName);
        etPhone = findViewById(R.id.etProfilePhone);
        actvState = findViewById(R.id.actvProfileState);
        actvDistrict = findViewById(R.id.actvProfileDistrict);
        actvLang = findViewById(R.id.actvProfileLang);

        setupDropdowns();
        populateFarmer();

        findViewById(R.id.btnSaveProfile).setOnClickListener(v -> saveProfile());
        findViewById(R.id.btnOpenSettingsFromProfile).setOnClickListener(
                v -> startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.btnProfileLogout).setOnClickListener(v -> {
            session.logoutFarmer();
            Intent intent = new Intent(this, WelcomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });
    }

    private void setupDropdowns() {
        List<String> states = IndianLocations.getInstance(this).getStatesAndUts();
        ArrayAdapter<String> stateAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, states);
        actvState.setAdapter(stateAdapter);
        actvState.setOnItemClickListener((parent, view, position, id) -> {
            String selected = (String) parent.getItemAtPosition(position);
            bindDistricts(selected, "");
        });

        ArrayAdapter<String> langAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, LocaleHelper.LANGUAGE_LABELS);
        actvLang.setAdapter(langAdapter);
    }

    private void bindDistricts(String state, String selectedDistrict) {
        List<String> districts = IndianLocations.getInstance(this).getDistrictsFor(state);
        ArrayAdapter<String> distAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, districts);
        actvDistrict.setAdapter(distAdapter);
        actvDistrict.setText(selectedDistrict != null ? selectedDistrict : "", false);
    }

    private void populateFarmer() {
        tvHeaderName.setText(farmer.fullName);
        tvHeaderLoc.setText(farmer.district + ", " + farmer.state);
        etName.setText(farmer.fullName);
        etPhone.setText(farmer.phone);
        actvState.setText(farmer.state, false);
        bindDistricts(farmer.state, farmer.district);
        actvLang.setText(LocaleHelper.labelFromCode(farmer.languageCode), false);

        int cropCount = repo.getCropsForFarmer(farmer.id).size();
        int scanCount = repo.getScansForFarmer(farmer.id).size();
        double totalAcres = repo.getTotalAreaAcres(farmer.id);

        ((TextView) findViewById(R.id.tvStatCrops)).setText(String.valueOf(cropCount));
        ((TextView) findViewById(R.id.tvStatScans)).setText(String.valueOf(scanCount));
        ((TextView) findViewById(R.id.tvStatAcres)).setText(String.format(Locale.US, "%.1f", totalAcres));
    }

    private void saveProfile() {
        tilName.setError(null);
        tilState.setError(null);
        tilDistrict.setError(null);
        tilLang.setError(null);

        String name = etName.getText() != null ? etName.getText().toString().trim() : "";
        String state = actvState.getText() != null ? actvState.getText().toString().trim() : "";
        String district = actvDistrict.getText() != null ? actvDistrict.getText().toString().trim() : "";
        String langLabel = actvLang.getText() != null ? actvLang.getText().toString().trim() : "";
        String langCode = LocaleHelper.codeFromLabel(langLabel);

        boolean ok = true;
        if (name.length() < 2) {
            tilName.setError(getString(R.string.err_name_required));
            ok = false;
        }
        if (state.isEmpty()) {
            tilState.setError(getString(R.string.err_state_required));
            ok = false;
        }
        if (district.isEmpty()) {
            tilDistrict.setError(getString(R.string.err_district_required));
            ok = false;
        }
        if (!ok) return;

        boolean langChanged = !langCode.equalsIgnoreCase(session.getLanguageCode());
        repo.updateFarmerProfile(farmer.id, name, state, district, langCode);
        session.saveFarmerSession(farmer.id, farmer.phone, langCode);
        farmer = repo.findFarmerById(farmer.id);
        tvHeaderName.setText(farmer.fullName);
        tvHeaderLoc.setText(farmer.district + ", " + farmer.state);
        Toast.makeText(this, R.string.msg_profile_updated, Toast.LENGTH_SHORT).show();
        if (langChanged) {
            LocaleHelper.applyLanguage(langCode);
        }
    }
}
