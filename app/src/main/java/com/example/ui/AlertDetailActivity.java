package com.example.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.AlertGeoHelper;
import com.example.data.DiagnosisTranslator;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityAlertDetailBinding;
import com.example.model.DiseaseAlert;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Full details view for a verified alert or farmer-submitted report.
 * Displays status banner, leaf photo, metadata, real approximate distance,
 * symptoms, preventive measures, admin review note, and optional Maps/Share intents.
 */
public class AlertDetailActivity extends AppCompatActivity {
    public static final String EXTRA_ALERT_ID = "extra_alert_id";
    public static final String EXTRA_FARMER_LAT = "extra_farmer_lat";
    public static final String EXTRA_FARMER_LON = "extra_farmer_lon";

    private ActivityAlertDetailBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAlertDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, binding.scrollAlertDetail);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        long alertId = getIntent().getLongExtra(EXTRA_ALERT_ID, -1L);
        KisaanRepository repo = new KisaanRepository(this);
        DiseaseAlert alert = alertId > 0 ? repo.findAlertById(alertId) : null;
        if (alert == null) {
            finish();
            return;
        }

        Double farmerLat = getIntent().hasExtra(EXTRA_FARMER_LAT)
                ? getIntent().getDoubleExtra(EXTRA_FARMER_LAT, 0.0) : null;
        Double farmerLon = getIntent().hasExtra(EXTRA_FARMER_LON)
                ? getIntent().getDoubleExtra(EXTRA_FARMER_LON, 0.0) : null;
        String lang = new SessionManager(this).getLanguageCode();

        bindStatusBanner(alert);
        bindPhoto(alert);
        bindMetadata(alert, farmerLat, farmerLon);
        bindAdvice(alert, lang);

        if (alert.adminNote != null && !alert.adminNote.trim().isEmpty()) {
            binding.cardAdminNote.setVisibility(View.VISIBLE);
            binding.tvDetailAdminNote.setText(alert.adminNote);
        }

        if (alert.isVerified()) {
            binding.btnShareAlert.setVisibility(View.VISIBLE);
            binding.btnShareAlert.setOnClickListener(v -> shareAlert(alert));
        }
    }

    private void bindStatusBanner(DiseaseAlert alert) {
        int bgColor;
        int strokeColor;
        int iconRes;
        String statusText;
        String bannerText;

        if (alert.isVerified()) {
            bgColor = R.color.emerald_success_bg;
            strokeColor = R.color.emerald_success;
            iconRes = R.drawable.ic_check;
            statusText = getString(R.string.alert_status_verified);
            bannerText = getString(R.string.alert_detail_verified_banner);
        } else if (alert.isRejected()) {
            bgColor = R.color.coral_danger_bg;
            strokeColor = R.color.coral_danger;
            iconRes = R.drawable.ic_alert;
            statusText = getString(R.string.alert_status_rejected);
            bannerText = getString(R.string.alert_detail_rejected_banner);
        } else if (alert.isResolved()) {
            bgColor = R.color.mint_soft;
            strokeColor = R.color.mint_outline;
            iconRes = R.drawable.ic_check;
            statusText = getString(R.string.alert_status_resolved);
            bannerText = getString(R.string.alert_detail_verified_banner);
        } else if (DiseaseAlert.STATUS_SUSPECTED.equalsIgnoreCase(alert.status)) {
            bgColor = R.color.amber_warning_bg;
            strokeColor = R.color.amber_warning;
            iconRes = R.drawable.ic_shield;
            statusText = getString(R.string.alert_status_suspected);
            bannerText = getString(R.string.alert_detail_pending_banner);
        } else {
            bgColor = R.color.amber_warning_bg;
            strokeColor = R.color.amber_warning;
            iconRes = R.drawable.ic_shield;
            statusText = getString(R.string.alert_status_pending);
            bannerText = getString(R.string.alert_detail_pending_banner);
        }

        binding.cardStatusBanner.setCardBackgroundColor(ContextCompat.getColor(this, bgColor));
        binding.cardStatusBanner.setStrokeColor(ContextCompat.getColor(this, strokeColor));
        binding.ivStatusIcon.setImageResource(iconRes);
        binding.ivStatusIcon.setColorFilter(ContextCompat.getColor(this, strokeColor));
        binding.tvStatusLabel.setText(statusText);
        binding.tvStatusLabel.setTextColor(ContextCompat.getColor(this, strokeColor));
        binding.tvStatusBannerText.setText(bannerText);
    }

    private void bindPhoto(DiseaseAlert alert) {
        if (!alert.hasPhoto()) return;
        Bitmap bmp = AlertGeoHelper.decodePhoto(alert.photoPath, alert.photoThumbnailBase64);
        if (bmp != null) {
            binding.ivAlertPhoto.setImageBitmap(bmp);
            binding.cardAlertPhoto.setVisibility(View.VISIBLE);
        }
    }

    private void bindMetadata(DiseaseAlert alert, Double farmerLat, Double farmerLon) {
        int sevBg;
        int sevFg;
        String sevLabel;
        if ("HIGH".equalsIgnoreCase(alert.severity)) {
            sevBg = R.color.coral_danger_bg;
            sevFg = R.color.coral_danger;
            sevLabel = getString(R.string.alert_sev_high);
        } else if ("MODERATE".equalsIgnoreCase(alert.severity)) {
            sevBg = R.color.amber_warning_bg;
            sevFg = R.color.amber_warning;
            sevLabel = getString(R.string.alert_sev_moderate);
        } else {
            sevBg = R.color.emerald_success_bg;
            sevFg = R.color.emerald_success;
            sevLabel = getString(R.string.alert_sev_low);
        }
        binding.tvSeverityBadge.setText(sevLabel.toUpperCase(Locale.ROOT));
        binding.tvSeverityBadge.setBackgroundColor(ContextCompat.getColor(this, sevBg));
        binding.tvSeverityBadge.setTextColor(ContextCompat.getColor(this, sevFg));

        binding.tvDetailTitle.setText(alert.cropName + " — " + alert.diseaseName);
        binding.tvDetailRegion.setText(alert.district + ", " + alert.state);

        Double dist = AlertGeoHelper.distanceKm(farmerLat, farmerLon, alert.latitude, alert.longitude);
        if (dist != null) {
            binding.tvDetailDistance.setText(
                    getString(R.string.alert_distance_approx, AlertGeoHelper.formatDistance(dist)));
        } else {
            binding.tvDetailDistance.setText(R.string.alert_distance_unknown);
        }

        if (alert.affectedArea != null && !alert.affectedArea.trim().isEmpty()) {
            binding.tvDetailAffectedArea.setVisibility(View.VISIBLE);
            binding.tvDetailAffectedArea.setText(
                    getString(R.string.alert_label_affected_area) + ": " + alert.affectedArea);
        }

        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US);
        binding.tvDetailReportedOn.setText(
                getString(R.string.alert_label_reported_on) + ": " + fmt.format(new Date(alert.reportedAt)));

        if (alert.isVerified() && alert.verifiedAt > 0L) {
            binding.tvDetailVerifiedOn.setVisibility(View.VISIBLE);
            binding.tvDetailVerifiedOn.setText(
                    getString(R.string.alert_label_verified_on) + ": " + fmt.format(new Date(alert.verifiedAt)));
        }

        if (alert.hasCoordinates()) {
            binding.tvDetailCoords.setVisibility(View.VISIBLE);
            binding.tvDetailCoords.setText(String.format(Locale.US, "%s: %.4f, %.4f",
                    getString(R.string.alert_label_coordinates), alert.latitude, alert.longitude));
            binding.btnOpenInMaps.setVisibility(View.VISIBLE);
            binding.btnOpenInMaps.setOnClickListener(v -> openExternalMaps(alert));
        }

        if (alert.description != null && !alert.description.trim().isEmpty()) {
            binding.cardDescription.setVisibility(View.VISIBLE);
            binding.tvDetailDescription.setText(alert.description);
        }
    }

    private void bindAdvice(DiseaseAlert alert, String lang) {
        String symptoms = alert.symptoms != null ? alert.symptoms.trim() : "";
        String prevention = alert.preventiveMeasures != null ? alert.preventiveMeasures.trim() : "";

        if (symptoms.isEmpty() || prevention.isEmpty()) {
            String rawGuess = alert.cropName + "___" + alert.diseaseName.replace(' ', '_');
            DiagnosisTranslator.DiagnosisDetails fallback = DiagnosisTranslator.translate(
                    rawGuess, alert.cropName, alert.diseaseName, 0.0f, lang);
            if (symptoms.isEmpty()) {
                symptoms = (fallback != null && fallback.symptoms != null && !fallback.symptoms.trim().isEmpty())
                        ? fallback.symptoms : getString(R.string.alert_default_symptoms);
            }
            if (prevention.isEmpty()) {
                prevention = (fallback != null && fallback.prevention != null && !fallback.prevention.trim().isEmpty())
                        ? fallback.prevention : getString(R.string.alert_default_prevention);
            }
        }

        binding.tvDetailSymptoms.setText(symptoms);
        binding.tvDetailPrevention.setText(prevention);
    }

    private void openExternalMaps(DiseaseAlert alert) {
        String label = Uri.encode(alert.cropName + " - " + alert.diseaseName);
        Uri geoUri = Uri.parse(String.format(Locale.US, "geo:%f,%f?q=%f,%f(%s)",
                alert.latitude, alert.longitude, alert.latitude, alert.longitude, label));
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);
        try {
            startActivity(mapIntent);
        } catch (Exception e) {
            Toast.makeText(this, R.string.alert_location_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareAlert(DiseaseAlert alert) {
        String text = getString(R.string.alert_share_text,
                alert.cropName, alert.diseaseName, alert.severity, alert.district, alert.state);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, getString(R.string.btn_share)));
    }
}
