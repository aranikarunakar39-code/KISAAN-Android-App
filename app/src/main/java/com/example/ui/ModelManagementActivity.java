package com.example.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.R;
import com.example.data.DiseaseClassifier;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.model.DiseaseScan;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ModelManagementActivity extends AppCompatActivity {
    private KisaanRepository repo;
    private List<String> allLabels = new ArrayList<>();
    private LinearLayout containerLabels;
    private TextView tvModelStatus;
    private TextView tvDatasetStats;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!SessionManager.isAdminSessionActive()) {
            startActivity(new Intent(this, AdminLoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_model_management);
        EdgeToEdgeHelper.enable(
                this,
                findViewById(R.id.rootModelMgmt),
                findViewById(R.id.toolbar),
                findViewById(R.id.scrollModelMgmt)
        );

        repo = new KisaanRepository(this);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvModelStatus = findViewById(R.id.tvModelFileStatus);
        tvDatasetStats = findViewById(R.id.tvDatasetStats);
        containerLabels = findViewById(R.id.containerLabels);
        TextInputEditText etSearch = findViewById(R.id.etSearchLabels);

        allLabels = DiseaseClassifier.readAllLabels(this);
        inspectModel();
        renderDatasetStats();
        renderLabels("");

        findViewById(R.id.btnVerifyModel).setOnClickListener(v -> {
            inspectModel();
            Toast.makeText(this, R.string.msg_model_verified, Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.btnExportScansCsv).setOnClickListener(v -> exportScansCsv());

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderLabels(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private void inspectModel() {
        long[] info = DiseaseClassifier.inspectModelAsset(this);
        double sizeMb = info[0] / (1024.0 * 1024.0);
        boolean valid = info[1] == 1L;
        String status = getString(valid ? R.string.model_status_valid : R.string.model_status_invalid);
        tvModelStatus.setText(getString(
                R.string.model_details_format,
                "plant_disease_model.tflite",
                String.format(Locale.US, "%.1f MB", sizeMb),
                info[2] + " x " + info[2] + " x 3 (RGB float32)",
                allLabels.size(),
                status
        ));
    }

    private void renderDatasetStats() {
        List<DiseaseScan> scans = repo.getAllScans();
        int total = scans.size();
        int healthy = 0;
        double confSum = 0.0;
        for (DiseaseScan s : scans) {
            confSum += s.confidence;
            if (s.predictedLabel != null && s.predictedLabel.toLowerCase(Locale.ROOT).contains("healthy")) {
                healthy++;
            }
        }
        int diseased = total - healthy;
        int avgConf = total == 0 ? 0 : (int) Math.round((confSum / total) * 100.0);
        tvDatasetStats.setText(getString(
                R.string.dataset_stats_format,
                total, healthy, diseased, avgConf
        ));
    }

    private void renderLabels(String query) {
        containerLabels.removeAllViews();
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        int shown = 0;
        for (int i = 0; i < allLabels.size(); i++) {
            String raw = allLabels.get(i);
            String[] parsed = DiseaseClassifier.parseRawLabel(raw);
            String display = parsed[0] + " — " + parsed[1];
            if (!q.isEmpty() && !display.toLowerCase(Locale.ROOT).contains(q)
                    && !raw.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            TextView tv = new TextView(this);
            tv.setText(String.format(Locale.US, "%02d. %s", i, display));
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tv.setTextSize(13f);
            tv.setPadding(0, 12, 0, 12);
            containerLabels.addView(tv);
            shown++;
        }
        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText(R.string.label_empty);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            empty.setPadding(0, 12, 0, 12);
            containerLabels.addView(empty);
        }
    }

    private void exportScansCsv() {
        List<DiseaseScan> scans = repo.getAllScans();
        if (scans.isEmpty()) {
            Toast.makeText(this, R.string.msg_no_scans_to_export, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File dir = new File(getCacheDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            File csvFile = new File(dir, "kisaan_disease_scans.csv");

            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            StringBuilder sb = new StringBuilder();
            sb.append("id,farmer_id,crop,condition,confidence_pct,predicted_label,scanned_at\n");
            for (DiseaseScan s : scans) {
                sb.append(s.id).append(',')
                        .append(s.farmerId).append(',')
                        .append(csvEscape(s.cropName)).append(',')
                        .append(csvEscape(s.conditionName)).append(',')
                        .append(Math.round(s.confidence * 100f)).append(',')
                        .append(csvEscape(s.predictedLabel)).append(',')
                        .append(csvEscape(fmt.format(new Date(s.scannedAt))))
                        .append('\n');
            }
            try (FileOutputStream fos = new FileOutputStream(csvFile)) {
                fos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", csvFile);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/csv");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, "KISAAN Disease Scan Dataset CSV");
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, getString(R.string.btn_export_csv)));
        } catch (Exception e) {
            Toast.makeText(this, R.string.msg_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    /** Prevents CSV formula injection when opened in spreadsheet software. */
    private static String csvEscape(String value) {
        if (value == null) return "\"\"";
        String s = value.replace("\r", " ").replace("\n", " ");
        if (!s.isEmpty()) {
            char c = s.charAt(0);
            if (c == '=' || c == '+' || c == '-' || c == '@') {
                s = "'" + s;
            }
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
