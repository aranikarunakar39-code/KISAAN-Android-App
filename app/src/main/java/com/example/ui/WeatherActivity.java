package com.example.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.data.WeatherService;
import com.example.databinding.ActivityWeatherBinding;
import com.example.model.Farmer;
import com.example.model.WeatherSnapshot;
import com.google.android.material.card.MaterialCardView;

import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class WeatherActivity extends AppCompatActivity {
    private ActivityWeatherBinding binding;
    private WeatherService weatherService;
    private Farmer currentFarmer;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWeatherBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        KisaanRepository repository = new KisaanRepository(this);
        SessionManager sessionManager = new SessionManager(this);
        weatherService = new WeatherService(this);
        currentFarmer = repository.findFarmerById(sessionManager.getFarmerId());

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.swipeRefresh.setColorSchemeColors(ContextCompat.getColor(this, R.color.mint_primary));
        binding.swipeRefresh.setOnRefreshListener(this::loadWeather);

        if (currentFarmer != null) {
            binding.tvWeatherLocation.setText(currentFarmer.district + ", " + currentFarmer.state);
        }
        loadWeather();
    }

    private void loadWeather() {
        if (currentFarmer == null) {
            binding.swipeRefresh.setRefreshing(false);
            return;
        }
        binding.swipeRefresh.setRefreshing(true);
        String lang = new SessionManager(this).getLanguageCode();
        executor.execute(() -> {
            WeatherSnapshot snap = weatherService.fetchWeatherBlocking(currentFarmer.district, currentFarmer.state);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                binding.swipeRefresh.setRefreshing(false);
                if (snap == null) {
                    binding.tvWeatherStatusBadge.setText(getString(R.string.weather_status_offline));
                    binding.tvCurrentCondition.setText(getString(R.string.weather_load_error));
                    binding.tvWeatherAdvisory.setText(WeatherService.buildFarmingAdvisory(null, lang));
                    return;
                }
                binding.tvWeatherLocation.setText(snap.locationLabel);
                binding.tvWeatherStatusBadge.setText(getString(
                        snap.isLive ? R.string.weather_status_live : R.string.weather_status_cached));
                binding.tvCurrentTemp.setText(String.format(Locale.US, "%.0f°C", snap.currentTemp));
                binding.tvCurrentCondition.setText(WeatherService.describeCode(snap.weatherCode, lang)
                        + String.format(Locale.US, " • %.0f°C", snap.apparentTemp));
                binding.tvHumidity.setText(getString(R.string.weather_metric_humidity, snap.humidity));
                binding.tvWind.setText(getString(R.string.weather_metric_wind, snap.windKmh));
                binding.tvRain.setText(getString(R.string.weather_metric_rain, snap.rainMm));
                binding.tvWeatherAdvisory.setText(WeatherService.buildFarmingAdvisory(snap, lang));

                renderForecast(snap, lang);
            });
        });
    }

    private void renderForecast(WeatherSnapshot snap, String lang) {
        binding.containerForecast.removeAllViews();
        for (WeatherSnapshot.DailyForecast d : snap.daily) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            card.setLayoutParams(lp);
            card.setRadius(dp(16));
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));
            card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
            card.setStrokeWidth(dp(1));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvDate = new TextView(this);
            tvDate.setText(d.date);
            tvDate.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvDate.setTextSize(14f);
            tvDate.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(WeatherService.describeCode(d.weatherCode, lang)
                    + String.format(Locale.US, " • %d%% (%.1f mm)", d.rainChance, d.rainMm));
            tvDesc.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            tvDesc.setTextSize(12f);

            left.addView(tvDate);
            left.addView(tvDesc);

            TextView tvTemps = new TextView(this);
            tvTemps.setText(String.format(Locale.US, "%.0f° / %.0f°", d.tempMax, d.tempMin));
            tvTemps.setTextColor(ContextCompat.getColor(this, R.color.mint_primary));
            tvTemps.setTextSize(15f);
            tvTemps.setTypeface(null, android.graphics.Typeface.BOLD);

            row.addView(left);
            row.addView(tvTemps);
            card.addView(row);
            binding.containerForecast.addView(card);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
