package com.example;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.data.WeatherService;
import com.example.databinding.ActivityMainBinding;
import com.example.firebase.AppCheckHelper;
import com.example.model.Farmer;
import com.example.model.WeatherSnapshot;
import com.example.ui.AdminLoginActivity;
import com.example.ui.AiAssistantActivity;
import com.example.ui.CultivationGuideActivity;
import com.example.ui.DiseaseAlertsActivity;
import com.example.ui.DiseaseDetectionActivity;
import com.example.ui.EdgeToEdgeHelper;
import com.example.ui.FarmFinanceActivity;
import com.example.ui.FertilizerCalculatorActivity;
import com.example.ui.IrrigationPlannerActivity;
import com.example.ui.MarketplaceActivity;
import com.example.ui.MyCropsActivity;
import com.example.ui.ProfileActivity;
import com.example.ui.RemindersActivity;
import com.example.ui.SettingsActivity;
import com.example.ui.WeatherActivity;
import com.example.ui.WelcomeActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static class ModuleSpec {
        final int iconRes;
        final int titleRes;
        final int subRes;
        final int tintBgRes;
        final int tintIconRes;
        final Class<?> target;

        ModuleSpec(int iconRes, int titleRes, int subRes, int tintBgRes, int tintIconRes, Class<?> target) {
            this.iconRes = iconRes;
            this.titleRes = titleRes;
            this.subRes = subRes;
            this.tintBgRes = tintBgRes;
            this.tintIconRes = tintIconRes;
            this.target = target;
        }
    }

    private ActivityMainBinding binding;
    private SessionManager sessionManager;
    private KisaanRepository repository;
    private WeatherService weatherService;
    private Farmer currentFarmer;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppCheckHelper.configureAppCheck(this, getIntent());
        sessionManager = new SessionManager(this);
        repository = new KisaanRepository(this);
        weatherService = new WeatherService(this);

        currentFarmer = repository.findFarmerById(sessionManager.getFarmerId());
        if (currentFarmer == null) {
            sessionManager.logoutFarmer();
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enableOverlayHero(this, binding.rootMain, binding.heroMainHeader, binding.contentMain);

        bindHeader();
        bindQuickActions();
        buildModuleGrids();
        refreshAlertsBanner();
        loadWeatherSummary();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null && sessionManager != null && sessionManager.isFarmerLoggedIn()) {
            Farmer refreshed = repository.findFarmerById(sessionManager.getFarmerId());
            if (refreshed != null) {
                currentFarmer = refreshed;
                binding.tvGreeting.setText(getString(R.string.greeting_prefix) + ", " + currentFarmer.fullName);
                binding.tvLocation.setText(currentFarmer.district + ", " + currentFarmer.state);
                refreshAlertsBanner();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }

    private void bindHeader() {
        binding.tvGreeting.setText(getString(R.string.greeting_prefix) + ", " + currentFarmer.fullName);
        binding.tvLocation.setText(currentFarmer.district + ", " + currentFarmer.state);

        binding.btnLanguage.setOnClickListener(v -> showLanguagePicker());
        binding.btnSettings.setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        binding.btnProfile.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
        binding.cardWeatherSummary.setOnClickListener(v ->
                startActivity(new Intent(this, WeatherActivity.class)));
        binding.cardAlertsBanner.setOnClickListener(v ->
                startActivity(new Intent(this, DiseaseAlertsActivity.class)));
        binding.btnDashboardAdmin.setOnClickListener(v ->
                startActivity(new Intent(this, AdminLoginActivity.class)));
    }

    private void bindQuickActions() {
        binding.btnQuickScan.setOnClickListener(v ->
                startActivity(new Intent(this, DiseaseDetectionActivity.class)));
        binding.btnQuickAi.setOnClickListener(v ->
                startActivity(new Intent(this, AiAssistantActivity.class)));
    }

    private void buildModuleGrids() {
        // Harmonious Mint Green tile palette — strictly NO Crop Market Prices and NO Government Schemes
        List<ModuleSpec> health = Arrays.asList(
                new ModuleSpec(R.drawable.ic_scan, R.string.mod_disease_detect, R.string.mod_disease_detect_sub,
                        R.color.mint_soft, R.color.mint_primary, DiseaseDetectionActivity.class),
                new ModuleSpec(R.drawable.ic_weather, R.string.mod_weather, R.string.mod_weather_sub,
                        R.color.mint_soft, R.color.mint_primary, WeatherActivity.class),
                new ModuleSpec(R.drawable.ic_alert, R.string.mod_alerts, R.string.mod_alerts_sub,
                        R.color.amber_warning_bg, R.color.amber_warning, DiseaseAlertsActivity.class),
                new ModuleSpec(R.drawable.ic_spark, R.string.mod_ai_assistant, R.string.mod_ai_assistant_sub,
                        R.color.mint_soft, R.color.mint_primary, AiAssistantActivity.class)
        );
        populateTwoColumnGrid(binding.gridHealth, health);

        List<ModuleSpec> tools = Arrays.asList(
                new ModuleSpec(R.drawable.ic_fertilizer, R.string.mod_fertilizer, R.string.mod_fertilizer_sub,
                        R.color.mint_soft, R.color.mint_primary, FertilizerCalculatorActivity.class),
                new ModuleSpec(R.drawable.ic_water, R.string.mod_irrigation, R.string.mod_irrigation_sub,
                        R.color.mint_soft, R.color.mint_primary, IrrigationPlannerActivity.class),
                new ModuleSpec(R.drawable.ic_guide, R.string.mod_guide, R.string.mod_guide_sub,
                        R.color.mint_soft, R.color.mint_primary, CultivationGuideActivity.class),
                new ModuleSpec(R.drawable.ic_bell, R.string.mod_reminders, R.string.mod_reminders_sub,
                        R.color.mint_soft, R.color.mint_primary, RemindersActivity.class)
        );
        populateTwoColumnGrid(binding.gridTools, tools);

        List<ModuleSpec> records = Arrays.asList(
                new ModuleSpec(R.drawable.ic_leaf, R.string.mod_my_crops, R.string.mod_my_crops_sub,
                        R.color.mint_soft, R.color.mint_primary, MyCropsActivity.class),
                new ModuleSpec(R.drawable.ic_wallet, R.string.mod_finance, R.string.mod_finance_sub,
                        R.color.mint_soft, R.color.mint_primary, FarmFinanceActivity.class),
                new ModuleSpec(R.drawable.ic_market, R.string.mod_marketplace, R.string.mod_marketplace_sub,
                        R.color.mint_soft, R.color.mint_primary, MarketplaceActivity.class)
        );
        populateTwoColumnGrid(binding.gridRecords, records);
    }

    private void populateTwoColumnGrid(LinearLayout container, List<ModuleSpec> items) {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < items.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            row.addView(createModuleCard(inflater, row, items.get(i)));
            if (i + 1 < items.size()) {
                row.addView(createModuleCard(inflater, row, items.get(i + 1)));
            } else {
                View spacer = new View(this);
                spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
                row.addView(spacer);
            }
            container.addView(row);
        }
    }

    private View createModuleCard(LayoutInflater inflater, LinearLayout parent, ModuleSpec spec) {
        View card = inflater.inflate(R.layout.item_dashboard_module, parent, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        int margin = Math.round(5 * getResources().getDisplayMetrics().density);
        lp.setMargins(margin, margin, margin, margin);
        card.setLayoutParams(lp);

        ImageView icon = card.findViewById(R.id.ivModuleIcon);
        TextView title = card.findViewById(R.id.tvModuleTitle);
        TextView sub = card.findViewById(R.id.tvModuleSubtitle);

        icon.setImageResource(spec.iconRes);
        icon.setColorFilter(ContextCompat.getColor(this, spec.tintIconRes));
        icon.getBackground().mutate().setTint(ContextCompat.getColor(this, spec.tintBgRes));
        title.setText(spec.titleRes);
        sub.setText(spec.subRes);

        card.setOnClickListener(v -> startActivity(new Intent(this, spec.target)));
        return card;
    }

    private void refreshAlertsBanner() {
        int active = repository.countActiveAlertsInDistrict(currentFarmer.state, currentFarmer.district);
        if (active > 0) {
            binding.cardAlertsBanner.setCardBackgroundColor(ContextCompat.getColor(this, R.color.amber_warning_bg));
            binding.cardAlertsBanner.setStrokeColor(ContextCompat.getColor(this, R.color.amber_warning));
            binding.ivAlertBannerIcon.setImageResource(R.drawable.ic_alert);
            binding.ivAlertBannerIcon.setColorFilter(ContextCompat.getColor(this, R.color.amber_warning));
            binding.tvAlertBannerText.setTextColor(ContextCompat.getColor(this, R.color.amber_warning));
            binding.tvAlertBannerText.setText(getString(R.string.dashboard_alerts_active, active));
        } else {
            binding.cardAlertsBanner.setCardBackgroundColor(ContextCompat.getColor(this, R.color.emerald_success_bg));
            binding.cardAlertsBanner.setStrokeColor(ContextCompat.getColor(this, R.color.mint_outline));
            binding.ivAlertBannerIcon.setImageResource(R.drawable.ic_check);
            binding.ivAlertBannerIcon.setColorFilter(ContextCompat.getColor(this, R.color.emerald_success));
            binding.tvAlertBannerText.setTextColor(ContextCompat.getColor(this, R.color.mint_primary_dark));
            binding.tvAlertBannerText.setText(getString(R.string.dashboard_alerts_none));
        }
    }

    private void loadWeatherSummary() {
        String lang = sessionManager.getLanguageCode();
        executor.execute(() -> {
            WeatherSnapshot snap = weatherService.fetchWeatherBlocking(currentFarmer.district, currentFarmer.state);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (snap == null) {
                    binding.tvWeatherTemp.setText(getString(R.string.weather_offline));
                    binding.tvWeatherMeta.setText(getString(R.string.weather_retry_for, currentFarmer.district));
                } else {
                    String status = getString(snap.isLive ? R.string.weather_status_live : R.string.weather_status_cached);
                    binding.tvWeatherTemp.setText(String.format(Locale.US, "%.0f°C • %s",
                            snap.currentTemp, WeatherService.describeCode(snap.weatherCode, lang)));
                    binding.tvWeatherMeta.setText(getString(R.string.weather_summary_meta,
                            status, snap.humidity, snap.windKmh));
                }
            });
        });
    }

    private void showLanguagePicker() {
        int currentIdx = 0;
        String activeCode = sessionManager.getLanguageCode();
        for (int i = 0; i < LocaleHelper.LANGUAGE_CODES.length; i++) {
            if (LocaleHelper.LANGUAGE_CODES[i].equals(activeCode)) {
                currentIdx = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.label_select_language)
                .setSingleChoiceItems(LocaleHelper.LANGUAGE_LABELS, currentIdx, (dialog, which) -> {
                    String newCode = LocaleHelper.LANGUAGE_CODES[which];
                    sessionManager.setLanguageCode(newCode);
                    repository.updateFarmerLanguage(currentFarmer.id, newCode);
                    dialog.dismiss();
                    LocaleHelper.applyLanguage(newCode);
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }
}
