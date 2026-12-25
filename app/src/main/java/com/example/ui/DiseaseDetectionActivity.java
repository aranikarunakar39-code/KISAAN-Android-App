package com.example.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.R;
import com.example.data.AgronomyKnowledge;
import com.example.data.DiseaseClassifier;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityDiseaseDetectionBinding;
import com.example.model.DiseasePrediction;
import com.example.model.DiseaseScan;
import com.example.model.Farmer;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DiseaseDetectionActivity extends AppCompatActivity {
    private ActivityDiseaseDetectionBinding binding;
    private KisaanRepository repository;
    private SessionManager sessionManager;
    private Farmer currentFarmer;
    private DiseaseClassifier classifier;
    private Bitmap selectedBitmap;
    private Uri cameraCaptureUri;
    private String lastCropName = "";
    private String lastConditionName = "";
    private String lastRawLabel = "";
    private float lastConfidence = 0f;
    private String lastTopPreds = "";
    private long lastScanId = -1L;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) loadBitmapFromUri(uri);
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && cameraCaptureUri != null) {
                    loadBitmapFromUri(cameraCaptureUri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    launchCamera();
                } else {
                    Toast.makeText(this, getString(R.string.err_camera_permission), Toast.LENGTH_SHORT).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDiseaseDetectionBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        sessionManager = new SessionManager(this);
        currentFarmer = repository.findFarmerById(sessionManager.getFarmerId());

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        binding.btnPickGallery.setOnClickListener(v ->
                pickMediaLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        binding.btnTakePhoto.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                launchCamera();
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        binding.btnAnalyze.setOnClickListener(v -> runInference());

        binding.btnReportFromScan.setOnClickListener(v -> {
            Intent intent = new Intent(this, DiseaseAlertsActivity.class);
            intent.putExtra("prefill_crop", lastCropName);
            intent.putExtra("prefill_disease", lastConditionName);
            startActivity(intent);
        });

        binding.btnViewDetailDiagnosis.setOnClickListener(v -> openLastDiagnosisDetail());
        binding.cardResult.setOnClickListener(v -> openLastDiagnosisDetail());

        refreshHistory();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) {
            refreshHistory();
        }
    }

    private void openLastDiagnosisDetail() {
        if (lastCropName.isEmpty() && lastScanId <= 0L) return;
        Intent intent = new Intent(this, DiagnosisDetailActivity.class);
        if (lastScanId > 0L) intent.putExtra(DiagnosisDetailActivity.EXTRA_SCAN_ID, lastScanId);
        intent.putExtra(DiagnosisDetailActivity.EXTRA_RAW_LABEL, lastRawLabel);
        intent.putExtra(DiagnosisDetailActivity.EXTRA_CROP_NAME, lastCropName);
        intent.putExtra(DiagnosisDetailActivity.EXTRA_CONDITION_NAME, lastConditionName);
        intent.putExtra(DiagnosisDetailActivity.EXTRA_CONFIDENCE, lastConfidence);
        intent.putExtra(DiagnosisDetailActivity.EXTRA_TOP_PREDS, lastTopPreds);
        startActivity(intent);
    }

    private void launchCamera() {
        try {
            File dir = new File(getCacheDir(), "captures");
            if (!dir.exists() && !dir.mkdirs()) {
                Toast.makeText(this, getString(R.string.err_capture_dir), Toast.LENGTH_SHORT).show();
                return;
            }
            File photo = new File(dir, "leaf_" + System.currentTimeMillis() + ".jpg");
            cameraCaptureUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", photo);
            takePictureLauncher.launch(cameraCaptureUri);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.err_camera_unavailable, e.getMessage()), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadBitmapFromUri(Uri uri) {
        try {
            ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
            selectedBitmap = ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                decoder.setMutableRequired(true);
            });
            binding.ivLeafPreview.setImageBitmap(selectedBitmap);
            binding.tvImageBadge.setText(R.string.badge_ready_to_analyze);
            binding.btnAnalyze.setEnabled(true);
            binding.cardResult.setVisibility(View.GONE);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.err_image_load), Toast.LENGTH_SHORT).show();
        }
    }

    private void runInference() {
        if (selectedBitmap == null) return;
        binding.btnAnalyze.setEnabled(false);
        binding.layoutAnalyzing.setVisibility(View.VISIBLE);
        binding.cardResult.setVisibility(View.GONE);

        final Bitmap input = selectedBitmap;
        executor.execute(() -> {
            try {
                if (classifier == null) {
                    classifier = new DiseaseClassifier(DiseaseDetectionActivity.this);
                }
                List<DiseasePrediction> top = classifier.classify(input, 3);
                if (top.isEmpty()) throw new IllegalStateException("No predictions produced.");
                DiseasePrediction best = top.get(0);
                String advice = AgronomyKnowledge.getDiseaseAdvice(best.rawLabel);

                StringBuilder topSummary = new StringBuilder();
                for (DiseasePrediction p : top) {
                    if (topSummary.length() > 0) topSummary.append(" | ");
                    topSummary.append(p.cropName).append(" - ").append(p.conditionName)
                            .append(" (").append(String.format(Locale.US, "%.1f%%", p.confidence * 100f)).append(")");
                }

                long savedId = -1L;
                if (currentFarmer != null) {
                    savedId = repository.saveDiseaseScan(currentFarmer.id, best.rawLabel, best.cropName,
                            best.conditionName, best.confidence, topSummary.toString(), advice, "");
                }

                final long finalSavedId = savedId;
                final String finalTopSummary = topSummary.toString();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    binding.layoutAnalyzing.setVisibility(View.GONE);
                    binding.btnAnalyze.setEnabled(true);
                    lastScanId = finalSavedId;
                    lastRawLabel = best.rawLabel;
                    lastConfidence = best.confidence;
                    lastTopPreds = finalTopSummary;
                    displayPredictions(top, advice);
                    refreshHistory();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    binding.layoutAnalyzing.setVisibility(View.GONE);
                    binding.btnAnalyze.setEnabled(true);
                    Toast.makeText(this, getString(R.string.err_inference, e.getMessage()), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void displayPredictions(List<DiseasePrediction> top, String advice) {
        DiseasePrediction best = top.get(0);
        lastCropName = best.cropName;
        lastConditionName = best.conditionName;

        binding.cardResult.setVisibility(View.VISIBLE);
        binding.tvResultCrop.setText(best.cropName.toUpperCase(Locale.ROOT));
        binding.tvResultCondition.setText(best.conditionName);
        binding.tvResultConfidence.setText(getString(best.isHealthy ? R.string.label_scan_confidence_healthy : R.string.label_scan_confidence_attention, best.confidence * 100f));
        binding.tvResultConfidence.setTextColor(ContextCompat.getColor(this,
                best.isHealthy ? R.color.emerald_success : R.color.coral_danger));
        binding.tvResultAdvice.setText(advice);
        binding.btnReportFromScan.setVisibility(best.isHealthy ? View.GONE : View.VISIBLE);

        binding.containerTopPredictions.removeAllViews();
        for (DiseasePrediction p : top) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(8);
            row.setLayoutParams(rlp);

            LinearLayout labelRow = new LinearLayout(this);
            labelRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView tvName = new TextView(this);
            tvName.setText(p.cropName + " — " + p.conditionName);
            tvName.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvName.setTextSize(12.5f);
            tvName.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView tvPct = new TextView(this);
            tvPct.setText(String.format(Locale.US, "%.1f%%", p.confidence * 100f));
            tvPct.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvPct.setTextSize(12.5f);
            labelRow.addView(tvName);
            labelRow.addView(tvPct);

            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(Math.round(p.confidence * 100f));
            bar.setProgressTintList(ContextCompat.getColorStateList(this,
                    p.isHealthy ? R.color.emerald_success : R.color.mint_primary));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(8));
            blp.topMargin = dp(3);
            bar.setLayoutParams(blp);

            row.addView(labelRow);
            row.addView(bar);
            binding.containerTopPredictions.addView(row);
        }
    }

    private void refreshHistory() {
        binding.containerScanHistory.removeAllViews();
        if (currentFarmer == null) return;
        List<DiseaseScan> scans = repository.getScansForFarmer(currentFarmer.id);
        if (scans.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.empty_scan_history);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(12), dp(20), dp(12), dp(20));
            binding.containerScanHistory.addView(empty);
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM, hh:mm a", Locale.US);
        for (DiseaseScan s : scans) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            card.setLayoutParams(lp);
            card.setRadius(dp(16));
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));
            card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
            card.setStrokeWidth(dp(1));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> {
                Intent detail = new Intent(this, DiagnosisDetailActivity.class);
                detail.putExtra(DiagnosisDetailActivity.EXTRA_SCAN_ID, s.id);
                detail.putExtra(DiagnosisDetailActivity.EXTRA_RAW_LABEL, s.predictedLabel);
                detail.putExtra(DiagnosisDetailActivity.EXTRA_CROP_NAME, s.cropName);
                detail.putExtra(DiagnosisDetailActivity.EXTRA_CONDITION_NAME, s.conditionName);
                detail.putExtra(DiagnosisDetailActivity.EXTRA_CONFIDENCE, s.confidence);
                detail.putExtra(DiagnosisDetailActivity.EXTRA_TOP_PREDS, s.topPredictions);
                startActivity(detail);
            });

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(10), dp(6), dp(10));

            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            title.setText(s.cropName + " • " + s.conditionName);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView meta = new TextView(this);
            meta.setText(String.format(Locale.US, "%.1f%% • %s",
                    s.confidence * 100f, fmt.format(new Date(s.scannedAt))));
            meta.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            meta.setTextSize(12f);

            android.widget.ImageButton btnDel = new android.widget.ImageButton(this);
            btnDel.setImageResource(R.drawable.ic_delete);
            btnDel.setBackgroundResource(android.R.color.transparent);
            btnDel.setColorFilter(ContextCompat.getColor(this, R.color.coral_danger));
            btnDel.setContentDescription(getString(R.string.btn_delete_scan));
            btnDel.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            btnDel.setOnClickListener(v -> {
                repository.deleteScan(s.id, currentFarmer.id);
                refreshHistory();
            });

            body.addView(title);
            body.addView(meta);
            row.addView(body);
            row.addView(btnDel);
            card.addView(row);
            binding.containerScanHistory.addView(card);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.execute(() -> {
            if (classifier != null) {
                classifier.close();
                classifier = null;
            }
        });
        executor.shutdown();
    }
}
