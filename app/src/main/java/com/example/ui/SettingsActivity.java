package com.example.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.BuildConfig;
import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.data.WeatherService;
import com.example.firebase.AppCheckHelper;
import com.example.firebase.FirestoreSyncManager;
import com.example.firebase.GoogleAuthHelper;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.firebase.auth.FirebaseUser;

public class SettingsActivity extends AppCompatActivity {
    private SessionManager session;
    private WeatherService weatherService;
    private KisaanRepository repo;
    private FirestoreSyncManager syncManager;

    private TextView tvCacheInfo;
    private TextView tvCloudSyncStatus;
    private MaterialButton btnGoogleSignIn;
    private MaterialButton btnCloudSyncNow;
    private MaterialButton btnGoogleSignOut;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppCheckHelper.configureAppCheck(this, getIntent());
        setContentView(R.layout.activity_settings);
        EdgeToEdgeHelper.enable(
                this,
                findViewById(R.id.rootSettings),
                findViewById(R.id.toolbar),
                findViewById(R.id.scrollSettings)
        );

        session = new SessionManager(this);
        weatherService = new WeatherService(this);
        repo = new KisaanRepository(this);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        // Language dropdown
        MaterialAutoCompleteTextView actvLang = findViewById(R.id.actvSettingsLanguage);
        ArrayAdapter<String> langAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, LocaleHelper.LANGUAGE_LABELS);
        actvLang.setAdapter(langAdapter);
        actvLang.setText(LocaleHelper.labelFromCode(session.getLanguageCode()), false);
        actvLang.setOnItemClickListener((parent, view, position, id) -> {
            String code = LocaleHelper.LANGUAGE_CODES[position];
            session.setLanguageCode(code);
            if (session.isFarmerLoggedIn()) {
                repo.updateFarmerLanguage(session.getFarmerId(), code);
            }
            LocaleHelper.applyLanguage(code);
        });

        // Theme mode toggle (System / Light / Dark)
        MaterialButtonToggleGroup toggleTheme = findViewById(R.id.toggleThemeMode);
        String currentTheme = session.getThemeMode();
        if (SessionManager.THEME_LIGHT.equals(currentTheme)) {
            toggleTheme.check(R.id.btnThemeLight);
        } else if (SessionManager.THEME_DARK.equals(currentTheme)) {
            toggleTheme.check(R.id.btnThemeDark);
        } else {
            toggleTheme.check(R.id.btnThemeSystem);
        }
        toggleTheme.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            String mode = SessionManager.THEME_SYSTEM;
            if (checkedId == R.id.btnThemeLight) mode = SessionManager.THEME_LIGHT;
            else if (checkedId == R.id.btnThemeDark) mode = SessionManager.THEME_DARK;
            if (!mode.equals(session.getThemeMode())) {
                session.setThemeMode(mode);
            }
        });

        // Switches
        MaterialSwitch switchNotif = findViewById(R.id.switchNotifications);
        switchNotif.setChecked(session.isNotificationsEnabled());
        switchNotif.setOnCheckedChangeListener((btn, checked) -> session.setNotificationsEnabled(checked));

        MaterialSwitch switchAutoRefresh = findViewById(R.id.switchWeatherAutoRefresh);
        switchAutoRefresh.setChecked(session.isWeatherAutoRefreshEnabled());
        switchAutoRefresh.setOnCheckedChangeListener((btn, checked) -> session.setWeatherAutoRefresh(checked));

        // Cache
        tvCacheInfo = findViewById(R.id.tvWeatherCacheInfo);
        updateCacheInfo();
        findViewById(R.id.btnClearWeatherCache).setOnClickListener(v -> {
            weatherService.clearCache();
            updateCacheInfo();
            Toast.makeText(this, R.string.msg_cache_cleared, Toast.LENGTH_SHORT).show();
        });

        // Optional Firebase Cloud Backup & Sync (Credential Manager Google Sign-In)
        tvCloudSyncStatus = findViewById(R.id.tvCloudSyncStatus);
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);
        btnCloudSyncNow = findViewById(R.id.btnCloudSyncNow);
        btnGoogleSignOut = findViewById(R.id.btnGoogleSignOut);

        btnGoogleSignIn.setOnClickListener(v -> {
            btnGoogleSignIn.setEnabled(false);
            GoogleAuthHelper.signInWithGoogle(this, new GoogleAuthHelper.AuthCallback() {
                @Override
                public void onSuccess(FirebaseUser user) {
                    if (isFinishing() || isDestroyed()) return;
                    btnGoogleSignIn.setEnabled(true);
                    updateCloudSyncUi();
                }

                @Override
                public void onCancelled() {
                    if (isFinishing() || isDestroyed()) return;
                    btnGoogleSignIn.setEnabled(true);
                    Toast.makeText(SettingsActivity.this, R.string.msg_signin_cancelled, Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String message) {
                    if (isFinishing() || isDestroyed()) return;
                    btnGoogleSignIn.setEnabled(true);
                    Toast.makeText(SettingsActivity.this,
                            getString(R.string.msg_signin_failed, message), Toast.LENGTH_LONG).show();
                }
            });
        });

        btnCloudSyncNow.setOnClickListener(v -> {
            if (!session.isFarmerLoggedIn()) {
                Toast.makeText(this, R.string.err_phone_not_found, Toast.LENGTH_SHORT).show();
                return;
            }
            if (syncManager == null) {
                syncManager = new FirestoreSyncManager(this);
            }
            btnCloudSyncNow.setEnabled(false);
            syncManager.backupFarmerData(repo, session.getFarmerId(), (success, syncedCount, errorMessage) ->
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        btnCloudSyncNow.setEnabled(true);
                        if (success) {
                            Toast.makeText(this, getString(R.string.msg_sync_success, syncedCount),
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, getString(R.string.msg_sync_failed, errorMessage),
                                    Toast.LENGTH_LONG).show();
                        }
                    }));
        });

        btnGoogleSignOut.setOnClickListener(v ->
                GoogleAuthHelper.signOut(this, () -> {
                    if (isFinishing() || isDestroyed()) return;
                    updateCloudSyncUi();
                    Toast.makeText(this, R.string.msg_signed_out, Toast.LENGTH_SHORT).show();
                }));

        updateCloudSyncUi();

        // About & Admin Portal
        TextView tvVersion = findViewById(R.id.tvAppVersion);
        tvVersion.setText(getString(R.string.label_app_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE));
        findViewById(R.id.btnSettingsAdmin).setOnClickListener(
                v -> startActivity(new Intent(this, AdminLoginActivity.class)));
    }

    private void updateCloudSyncUi() {
        FirebaseUser user = GoogleAuthHelper.getCurrentUser();
        if (user != null) {
            String label = user.getEmail() != null && !user.getEmail().isEmpty()
                    ? user.getEmail() : (user.getDisplayName() != null ? user.getDisplayName() : user.getUid());
            tvCloudSyncStatus.setText(getString(R.string.cloud_sync_signed_in, label));
            btnGoogleSignIn.setVisibility(View.GONE);
            btnCloudSyncNow.setVisibility(View.VISIBLE);
            btnGoogleSignOut.setVisibility(View.VISIBLE);
        } else {
            tvCloudSyncStatus.setText(R.string.cloud_sync_signed_out);
            btnGoogleSignIn.setVisibility(View.VISIBLE);
            btnCloudSyncNow.setVisibility(View.GONE);
            btnGoogleSignOut.setVisibility(View.GONE);
        }
    }

    private void updateCacheInfo() {
        int count = weatherService.getCachedLocationCount();
        tvCacheInfo.setText(getString(R.string.label_cached_weather_count, count));
    }

    @Override
    protected void onDestroy() {
        if (syncManager != null) {
            syncManager.shutdown();
        }
        super.onDestroy();
    }
}
