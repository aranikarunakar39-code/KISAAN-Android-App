package com.example.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.AlertFilterUtils;
import com.example.data.AlertGeoHelper;
import com.example.data.AlertNotificationHelper;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityDiseaseAlertsBinding;
import com.example.firebase.DiseaseAlertsRepository;
import com.example.firebase.GoogleAuthHelper;
import com.example.model.DiseaseAlert;
import com.example.model.Farmer;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseUser;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Nearby Disease Alerts module:
 * - Strictly separates Verified Alerts from unverified Farmer Submissions (My Reports).
 * - Provides Region filter (District/State/All), optional GPS Near Me, and Crop/Disease/Severity/Date filters.
 * - Includes native Canvas Map view (no WebView) for verified alerts with real coordinates.
 * - Syncs with Cloud Firestore when signed in with Google (no anonymous auth, zero PII).
 * - Fires deduplicated notifications for newly verified HIGH/MODERATE alerts nearby.
 * - Zero fabricated outbreaks, distances, or locations.
 */
public class DiseaseAlertsActivity extends AppCompatActivity {
    private ActivityDiseaseAlertsBinding binding;
    private KisaanRepository repository;
    private DiseaseAlertsRepository cloudRepo;
    private SessionManager sessionManager;
    private Farmer currentFarmer;

    private boolean showVerifiedTab = true;
    private boolean showMapMode = false;
    private String regionFilter = "DISTRICT";
    private String cropFilter = AlertFilterUtils.FILTER_ALL;
    private String diseaseFilter = AlertFilterUtils.FILTER_ALL;
    private String severityFilter = AlertFilterUtils.FILTER_ALL;
    private String dateFilter = AlertFilterUtils.FILTER_ALL;

    private Double farmerLat = null;
    private Double farmerLon = null;
    private DiseaseAlert selectedMapAlert = null;

    private final ActivityResultLauncher<Intent> submitReportLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK) {
                    showVerifiedTab = false;
                    binding.chipTabSubmissions.setChecked(true);
                    renderAlerts();
                    if (cloudRepo.isSignedIn()) {
                        syncFromCloud(false);
                    }
                }
            });

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), results -> {
                Boolean fine = results.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarse = results.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    requestFarmerGps();
                } else {
                    farmerLat = null;
                    farmerLon = null;
                    showLocationBanner(getString(R.string.alert_location_denied_fallback), R.color.amber_warning);
                    renderAlerts();
                }
            });

    private final ActivityResultLauncher<String> notifPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> updateNotifBanner());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDiseaseAlertsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        cloudRepo = new DiseaseAlertsRepository(this);
        sessionManager = new SessionManager(this);
        currentFarmer = repository.findFarmerById(sessionManager.getFarmerId());

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.btnRefreshAlerts.setOnClickListener(v -> onRefreshRequested());
        binding.swipeRefreshAlerts.setColorSchemeResources(R.color.mint_primary);
        binding.swipeRefreshAlerts.setOnRefreshListener(this::onRefreshRequested);

        setupCloudAndNotifControls();
        setupTabsAndFilters();
        setupMapAndFab();

        updateCloudBanner();
        updateNotifBanner();
        renderAlerts();

        if (cloudRepo.isSignedIn()) {
            syncFromCloud(false);
        }

        // If launched directly from DiagnosisDetailActivity with prefilled crop/disease, open report form
        String preCrop = getIntent().getStringExtra(SubmitDiseaseReportActivity.EXTRA_PREFILL_CROP);
        String preDisease = getIntent().getStringExtra(SubmitDiseaseReportActivity.EXTRA_PREFILL_DISEASE);
        if (preDisease != null && !preDisease.trim().isEmpty()) {
            openSubmitReport(preCrop != null ? preCrop : "", preDisease);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCloudBanner();
        updateNotifBanner();
        renderAlerts();
    }

    private void setupCloudAndNotifControls() {
        binding.btnCloudSignIn.setOnClickListener(v -> {
            binding.btnCloudSignIn.setEnabled(false);
            GoogleAuthHelper.signInWithGoogle(this, new GoogleAuthHelper.AuthCallback() {
                @Override
                public void onSuccess(FirebaseUser user) {
                    binding.btnCloudSignIn.setEnabled(true);
                    updateCloudBanner();
                    syncFromCloud(true);
                }

                @Override
                public void onCancelled() {
                    binding.btnCloudSignIn.setEnabled(true);
                    Toast.makeText(DiseaseAlertsActivity.this, R.string.msg_signin_cancelled, Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String message) {
                    binding.btnCloudSignIn.setEnabled(true);
                    Toast.makeText(DiseaseAlertsActivity.this,
                            getString(R.string.msg_signin_failed, message), Toast.LENGTH_LONG).show();
                }
            });
        });

        binding.btnEnableNotif.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });
    }

    private void setupTabsAndFilters() {
        binding.chipGroupSectionTabs.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            showVerifiedTab = checkedIds.get(0) == R.id.chipTabVerified;
            if (!showVerifiedTab && showMapMode) {
                showMapMode = false;
                binding.chipViewList.setChecked(true);
            }
            binding.chipGroupViewMode.setVisibility(showVerifiedTab ? View.VISIBLE : View.GONE);
            refreshFacetDropdowns();
            renderAlerts();
        });

        binding.chipGroupAlertFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipMyDistrict) regionFilter = "DISTRICT";
            else if (id == R.id.chipMyState) regionFilter = "STATE";
            else regionFilter = "ALL";
            refreshFacetDropdowns();
            renderAlerts();
        });

        binding.chipGroupViewMode.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            showMapMode = checkedIds.get(0) == R.id.chipViewMap;
            renderAlerts();
        });

        binding.btnUseLocation.setOnClickListener(v -> {
            if (AlertGeoHelper.hasLocationPermission(this)) {
                requestFarmerGps();
            } else {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            }
        });

        // Severity dropdown
        String allLabel = getString(R.string.alert_filter_all);
        String[] sevLabels = {
                getString(R.string.alert_sev_all),
                getString(R.string.alert_sev_high),
                getString(R.string.alert_sev_moderate),
                getString(R.string.alert_sev_low)
        };
        String[] sevCodes = {AlertFilterUtils.FILTER_ALL, "HIGH", "MODERATE", "LOW"};
        binding.actvFilterSeverity.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, sevLabels));
        binding.actvFilterSeverity.setText(sevLabels[0], false);
        binding.actvFilterSeverity.setOnItemClickListener((parent, view, pos, id) -> {
            severityFilter = (pos >= 0 && pos < sevCodes.length) ? sevCodes[pos] : AlertFilterUtils.FILTER_ALL;
            renderAlerts();
        });

        // Date dropdown
        String[] dateLabels = {
                allLabel,
                getString(R.string.alert_date_24h),
                getString(R.string.alert_date_7d),
                getString(R.string.alert_date_30d)
        };
        String[] dateCodes = {
                AlertFilterUtils.FILTER_ALL,
                AlertFilterUtils.DATE_24H,
                AlertFilterUtils.DATE_7D,
                AlertFilterUtils.DATE_30D
        };
        binding.actvFilterDate.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, dateLabels));
        binding.actvFilterDate.setText(dateLabels[0], false);
        binding.actvFilterDate.setOnItemClickListener((parent, view, pos, id) -> {
            dateFilter = (pos >= 0 && pos < dateCodes.length) ? dateCodes[pos] : AlertFilterUtils.FILTER_ALL;
            renderAlerts();
        });

        binding.actvFilterCrop.setOnItemClickListener((parent, view, pos, id) -> {
            cropFilter = pos == 0 ? AlertFilterUtils.FILTER_ALL : String.valueOf(parent.getItemAtPosition(pos));
            renderAlerts();
        });

        binding.actvFilterDisease.setOnItemClickListener((parent, view, pos, id) -> {
            diseaseFilter = pos == 0 ? AlertFilterUtils.FILTER_ALL : String.valueOf(parent.getItemAtPosition(pos));
            renderAlerts();
        });

        binding.btnClearFilters.setOnClickListener(v -> {
            cropFilter = AlertFilterUtils.FILTER_ALL;
            diseaseFilter = AlertFilterUtils.FILTER_ALL;
            severityFilter = AlertFilterUtils.FILTER_ALL;
            dateFilter = AlertFilterUtils.FILTER_ALL;
            binding.actvFilterCrop.setText(allLabel, false);
            binding.actvFilterDisease.setText(allLabel, false);
            binding.actvFilterSeverity.setText(sevLabels[0], false);
            binding.actvFilterDate.setText(dateLabels[0], false);
            renderAlerts();
        });

        refreshFacetDropdowns();
    }

    private void setupMapAndFab() {
        binding.alertMapView.setOnAlertSelectedListener(alert -> {
            selectedMapAlert = alert;
            bindMapSelectionCard(alert);
        });

        binding.btnMapViewDetails.setOnClickListener(v -> {
            if (selectedMapAlert != null) {
                openAlertDetail(selectedMapAlert);
            }
        });

        binding.fabReportAlert.setOnClickListener(v -> openSubmitReport("", ""));
    }

    private void openSubmitReport(String preCrop, String preDisease) {
        Intent intent = new Intent(this, SubmitDiseaseReportActivity.class);
        if (!preCrop.isEmpty()) intent.putExtra(SubmitDiseaseReportActivity.EXTRA_PREFILL_CROP, preCrop);
        if (!preDisease.isEmpty()) intent.putExtra(SubmitDiseaseReportActivity.EXTRA_PREFILL_DISEASE, preDisease);
        submitReportLauncher.launch(intent);
    }

    private void openAlertDetail(DiseaseAlert alert) {
        Intent intent = new Intent(this, AlertDetailActivity.class);
        intent.putExtra(AlertDetailActivity.EXTRA_ALERT_ID, alert.id);
        if (farmerLat != null && farmerLon != null) {
            intent.putExtra(AlertDetailActivity.EXTRA_FARMER_LAT, farmerLat);
            intent.putExtra(AlertDetailActivity.EXTRA_FARMER_LON, farmerLon);
        }
        startActivity(intent);
    }

    private void onRefreshRequested() {
        if (cloudRepo.isSignedIn()) {
            syncFromCloud(true);
        } else {
            binding.swipeRefreshAlerts.setRefreshing(false);
            renderAlerts();
            Toast.makeText(this, R.string.alert_cloud_sync_hint, Toast.LENGTH_SHORT).show();
        }
    }

    private void syncFromCloud(boolean showFeedback) {
        binding.tvCloudStatus.setText(R.string.alert_cloud_syncing);
        binding.swipeRefreshAlerts.setRefreshing(true);

        cloudRepo.fetchVerifiedAlerts(null, null, new DiseaseAlertsRepository.ListCallback() {
            @Override
            public void onSuccess(List<DiseaseAlert> verifiedItems) {
                String fState = currentFarmer != null ? currentFarmer.state : null;
                String fDist = currentFarmer != null ? currentFarmer.district : null;
                for (DiseaseAlert remote : verifiedItems) {
                    long localId = repository.upsertCloudAlert(remote);
                    if (localId > 0L) {
                        DiseaseAlert saved = repository.findAlertById(localId);
                        if (saved != null) {
                            AlertNotificationHelper.notifyIfImportant(
                                    DiseaseAlertsActivity.this, saved, fState, fDist, farmerLat, farmerLon);
                        }
                    }
                }
                syncMyReports(showFeedback);
            }

            @Override
            public void onError(String message) {
                binding.swipeRefreshAlerts.setRefreshing(false);
                updateCloudBanner();
                if (showFeedback) {
                    Toast.makeText(DiseaseAlertsActivity.this,
                            getString(R.string.alert_cloud_sync_err, message), Toast.LENGTH_LONG).show();
                }
                renderAlerts();
            }
        });
    }

    private void syncMyReports(boolean showFeedback) {
        cloudRepo.fetchReports(false, new DiseaseAlertsRepository.ListCallback() {
            @Override
            public void onSuccess(List<DiseaseAlert> reportItems) {
                for (DiseaseAlert remote : reportItems) {
                    repository.upsertCloudAlert(remote);
                }
                binding.swipeRefreshAlerts.setRefreshing(false);
                updateCloudBanner();
                refreshFacetDropdowns();
                renderAlerts();
                if (showFeedback) {
                    Toast.makeText(DiseaseAlertsActivity.this, R.string.alert_cloud_connected, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(String message) {
                binding.swipeRefreshAlerts.setRefreshing(false);
                updateCloudBanner();
                refreshFacetDropdowns();
                renderAlerts();
            }
        });
    }

    private void requestFarmerGps() {
        binding.btnUseLocation.setEnabled(false);
        AlertGeoHelper.fetchCurrentLocation(this, new AlertGeoHelper.LocationResultCallback() {
            @Override
            public void onLocation(Double latitude, Double longitude) {
                if (isFinishing() || isDestroyed()) return;
                binding.btnUseLocation.setEnabled(true);
                farmerLat = latitude;
                farmerLon = longitude;
                showLocationBanner(getString(R.string.alert_location_active), R.color.mint_primary);
                renderAlerts();
            }

            @Override
            public void onUnavailable() {
                if (isFinishing() || isDestroyed()) return;
                binding.btnUseLocation.setEnabled(true);
                farmerLat = null;
                farmerLon = null;
                showLocationBanner(getString(R.string.alert_location_unavailable), R.color.amber_warning);
                renderAlerts();
            }
        });
    }

    private void showLocationBanner(String msg, int colorRes) {
        binding.tvLocationBanner.setText(msg);
        binding.tvLocationBanner.setTextColor(ContextCompat.getColor(this, colorRes));
        binding.tvLocationBanner.setVisibility(View.VISIBLE);
    }

    private void updateCloudBanner() {
        if (cloudRepo.isSignedIn()) {
            binding.tvCloudStatus.setText(R.string.alert_cloud_connected);
            binding.tvCloudStatus.setTextColor(ContextCompat.getColor(this, R.color.emerald_success));
            binding.ivCloudStatus.setColorFilter(ContextCompat.getColor(this, R.color.emerald_success));
            binding.btnCloudSignIn.setVisibility(View.GONE);
        } else {
            binding.tvCloudStatus.setText(R.string.alert_cloud_sync_hint);
            binding.tvCloudStatus.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            binding.ivCloudStatus.setColorFilter(ContextCompat.getColor(this, R.color.mint_primary));
            binding.btnCloudSignIn.setVisibility(View.VISIBLE);
        }
    }

    private void updateNotifBanner() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && sessionManager.isNotificationsEnabled()
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            binding.cardNotifBanner.setVisibility(View.VISIBLE);
        } else {
            binding.cardNotifBanner.setVisibility(View.GONE);
        }
    }

    private List<DiseaseAlert> loadScopedList() {
        String stateFilter = null;
        String districtFilter = null;
        if (currentFarmer != null) {
            if ("DISTRICT".equals(regionFilter)) {
                stateFilter = currentFarmer.state;
                districtFilter = currentFarmer.district;
            } else if ("STATE".equals(regionFilter)) {
                stateFilter = currentFarmer.state;
            }
        }
        return showVerifiedTab
                ? repository.getVerifiedAlerts(stateFilter, districtFilter)
                : repository.getUnverifiedSubmissions(stateFilter, districtFilter);
    }

    private void refreshFacetDropdowns() {
        List<DiseaseAlert> scoped = loadScopedList();
        String allLabel = getString(R.string.alert_filter_all);

        List<String> crops = new ArrayList<>();
        crops.add(allLabel);
        crops.addAll(AlertFilterUtils.distinctCrops(scoped));
        binding.actvFilterCrop.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, crops));
        binding.actvFilterCrop.setText(
                AlertFilterUtils.FILTER_ALL.equals(cropFilter) ? allLabel : cropFilter, false);

        List<String> diseases = new ArrayList<>();
        diseases.add(allLabel);
        diseases.addAll(AlertFilterUtils.distinctDiseases(scoped));
        binding.actvFilterDisease.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, diseases));
        binding.actvFilterDisease.setText(
                AlertFilterUtils.FILTER_ALL.equals(diseaseFilter) ? allLabel : diseaseFilter, false);
    }

    private void renderAlerts() {
        List<DiseaseAlert> scoped = loadScopedList();
        List<DiseaseAlert> filtered = AlertFilterUtils.filter(
                scoped, cropFilter, diseaseFilter, severityFilter, dateFilter, System.currentTimeMillis());
        List<DiseaseAlert> ordered = AlertFilterUtils.sortByProximityIfAvailable(filtered, farmerLat, farmerLon);

        int countRes = showVerifiedTab ? R.string.alert_count_verified : R.string.alert_count_submissions;
        binding.tvResultsCount.setText(getString(countRes, ordered.size()));

        boolean activeMap = showVerifiedTab && showMapMode;
        binding.containerMapSection.setVisibility(activeMap ? View.VISIBLE : View.GONE);
        binding.containerAlerts.setVisibility(activeMap ? View.GONE : View.VISIBLE);

        if (activeMap) {
            binding.alertMapView.setAlerts(ordered, farmerLat, farmerLon);
            if (selectedMapAlert != null && binding.alertMapView.getSelectedAlertId() == selectedMapAlert.id) {
                bindMapSelectionCard(selectedMapAlert);
            } else {
                selectedMapAlert = null;
                binding.cardMapSelection.setVisibility(View.GONE);
            }
            return;
        }

        binding.containerAlerts.removeAllViews();
        if (ordered.isEmpty()) {
            boolean hasFilters = !AlertFilterUtils.FILTER_ALL.equals(cropFilter)
                    || !AlertFilterUtils.FILTER_ALL.equals(diseaseFilter)
                    || !AlertFilterUtils.FILTER_ALL.equals(severityFilter)
                    || !AlertFilterUtils.FILTER_ALL.equals(dateFilter);
            int emptyRes;
            if (hasFilters && !scoped.isEmpty()) {
                emptyRes = R.string.alert_empty_filtered;
            } else {
                emptyRes = showVerifiedTab ? R.string.alert_empty_verified : R.string.alert_empty_submissions;
            }
            addEmptyState(getString(emptyRes));
            return;
        }

        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy", Locale.US);
        for (DiseaseAlert alert : ordered) {
            binding.containerAlerts.addView(buildAlertCard(alert, fmt));
        }
    }

    private void bindMapSelectionCard(DiseaseAlert alert) {
        if (alert == null) {
            binding.cardMapSelection.setVisibility(View.GONE);
            return;
        }
        binding.cardMapSelection.setVisibility(View.VISIBLE);
        binding.tvMapSelTitle.setText(alert.cropName + " — " + alert.diseaseName);
        Double dist = AlertGeoHelper.distanceKm(farmerLat, farmerLon, alert.latitude, alert.longitude);
        String distText = dist != null
                ? getString(R.string.alert_distance_approx, AlertGeoHelper.formatDistance(dist))
                : getString(R.string.alert_distance_unknown);
        binding.tvMapSelMeta.setText(localizedSeverity(alert.severity) + " • "
                + alert.district + ", " + alert.state + " • " + distText);
    }

    private MaterialCardView buildAlertCard(DiseaseAlert a, SimpleDateFormat fmt) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);
        card.setRadius(dp(16));
        card.setCardElevation(dp(1));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));

        int sevColor = severityColorRes(a.severity);
        card.setStrokeColor(ContextCompat.getColor(this, a.isVerified() ? R.color.mint_divider : sevColor));
        card.setStrokeWidth(dp(1));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> openAlertDetail(a));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        row.setGravity(Gravity.CENTER_VERTICAL);

        if (a.hasPhoto()) {
            Bitmap thumb = AlertGeoHelper.decodePhoto(a.photoPath, a.photoThumbnailBase64);
            if (thumb != null) {
                ImageView iv = new ImageView(this);
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(64), dp(64));
                ivLp.setMarginEnd(dp(12));
                iv.setLayoutParams(ivLp);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageBitmap(thumb);
                iv.setContentDescription(a.cropName + " " + a.diseaseName);
                row.addView(iv);
            }
        }

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        // Badge row: status + severity
        LinearLayout badges = new LinearLayout(this);
        badges.setOrientation(LinearLayout.HORIZONTAL);

        TextView statusBadge = new TextView(this);
        statusBadge.setText(localizedStatus(a.status));
        statusBadge.setTextSize(10.5f);
        statusBadge.setTypeface(null, Typeface.BOLD);
        int statusColor = a.isVerified() ? R.color.emerald_success
                : (a.isRejected() ? R.color.coral_danger : R.color.amber_warning);
        statusBadge.setTextColor(ContextCompat.getColor(this, statusColor));
        badges.addView(statusBadge);

        TextView sep = new TextView(this);
        sep.setText("  •  ");
        sep.setTextSize(10.5f);
        sep.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
        badges.addView(sep);

        TextView sevBadge = new TextView(this);
        sevBadge.setText(localizedSeverity(a.severity).toUpperCase(Locale.ROOT));
        sevBadge.setTextSize(10.5f);
        sevBadge.setTypeface(null, Typeface.BOLD);
        sevBadge.setTextColor(ContextCompat.getColor(this, sevColor));
        badges.addView(sevBadge);

        TextView title = new TextView(this);
        title.setText(a.cropName + " — " + a.diseaseName);
        title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        title.setTextSize(15.5f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, dp(4), 0, dp(2));

        Double dist = AlertGeoHelper.distanceKm(farmerLat, farmerLon, a.latitude, a.longitude);
        String distPart = dist != null
                ? getString(R.string.alert_distance_approx, AlertGeoHelper.formatDistance(dist))
                : getString(R.string.alert_distance_unknown);

        TextView meta = new TextView(this);
        meta.setText(a.district + ", " + a.state + " • " + fmt.format(new Date(a.reportedAt)) + " • " + distPart);
        meta.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
        meta.setTextSize(12f);

        body.addView(badges);
        body.addView(title);
        body.addView(meta);

        if (a.affectedArea != null && !a.affectedArea.trim().isEmpty()) {
            TextView area = new TextView(this);
            area.setText(getString(R.string.alert_label_affected_area) + ": " + a.affectedArea);
            area.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            area.setTextSize(12f);
            area.setPadding(0, dp(3), 0, 0);
            body.addView(area);
        }

        row.addView(body);
        card.addView(row);
        return card;
    }

    private void addEmptyState(String message) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(0f);
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.mint_tint));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
        card.setStrokeWidth(dp(1));

        TextView tv = new TextView(this);
        tv.setText(message);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(13.5f);
        tv.setPadding(dp(20), dp(36), dp(20), dp(36));
        card.addView(tv);
        binding.containerAlerts.addView(card);
    }

    private String localizedStatus(String status) {
        if (DiseaseAlert.STATUS_VERIFIED.equalsIgnoreCase(status) || "ACTIVE".equalsIgnoreCase(status)) {
            return getString(R.string.alert_status_verified);
        } else if (DiseaseAlert.STATUS_REJECTED.equalsIgnoreCase(status)) {
            return getString(R.string.alert_status_rejected);
        } else if (DiseaseAlert.STATUS_RESOLVED.equalsIgnoreCase(status)) {
            return getString(R.string.alert_status_resolved);
        } else if (DiseaseAlert.STATUS_SUSPECTED.equalsIgnoreCase(status)) {
            return getString(R.string.alert_status_suspected);
        }
        return getString(R.string.alert_status_pending);
    }

    private String localizedSeverity(String severity) {
        if ("HIGH".equalsIgnoreCase(severity)) return getString(R.string.alert_sev_high);
        if ("MODERATE".equalsIgnoreCase(severity)) return getString(R.string.alert_sev_moderate);
        return getString(R.string.alert_sev_low);
    }

    private int severityColorRes(String severity) {
        if ("HIGH".equalsIgnoreCase(severity)) return R.color.coral_danger;
        if ("MODERATE".equalsIgnoreCase(severity)) return R.color.amber_warning;
        return R.color.mint_primary;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
