package com.example.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.DiagnosisTranslator;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.model.DiseaseScan;
import com.example.model.Farmer;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.io.File;
import java.util.Locale;

public class DiagnosisDetailActivity extends AppCompatActivity {
    public static final String EXTRA_SCAN_ID = "extra_scan_id";
    public static final String EXTRA_RAW_LABEL = "extra_raw_label";
    public static final String EXTRA_CROP_NAME = "extra_crop_name";
    public static final String EXTRA_CONDITION_NAME = "extra_condition_name";
    public static final String EXTRA_CONFIDENCE = "extra_confidence";
    public static final String EXTRA_TOP_PREDS = "extra_top_preds";
    public static final String EXTRA_IMAGE_PATH = "extra_image_path";

    private KisaanRepository repo;
    private SessionManager session;
    private Farmer farmer;

    private long scanId = -1L;
    private String rawLabel = "";
    private String cropName = "";
    private String conditionName = "";
    private float confidence = 0f;
    private String topPreds = "";
    private String imagePath = "";
    private String activeLang = "en";
    private DiagnosisTranslator.DiagnosisDetails currentDetails;

    private MaterialToolbar toolbar;
    private TextView tvSeverityBadge;
    private TextView tvHeading;
    private TextView tvScientificName;
    private TextView tvConfidence;
    private TextView tvSummary;
    private TextView tvSymptomsLabel;
    private TextView tvSymptoms;
    private TextView tvCausesLabel;
    private TextView tvCauses;
    private TextView tvTopPreds;
    private TextView tvTranslateSectionLabel;
    private TextView tvOrganicLabel;
    private TextView tvOrganic;
    private TextView tvChemicalLabel;
    private TextView tvChemical;
    private TextView tvSafetyWarning;
    private TextView tvPreventionLabel;
    private TextView tvPrevention;
    private TextView tvRecoveryLabel;
    private TextView tvRecovery;
    private TextView tvAudioStatus;
    private LinearProgressIndicator progressConfidence;
    private MaterialButton btnPlayAudio;
    private MaterialButton btnStopAudio;
    private MaterialButton btnShareDiagnosis;
    private MaterialButton btnDetailReportAlert;
    private MaterialButton btnDelete;

    private TextToSpeech tts;
    private boolean ttsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diagnosis_detail);
        EdgeToEdgeHelper.enable(
                this,
                findViewById(R.id.rootDiagnosisDetail),
                findViewById(R.id.toolbar),
                findViewById(R.id.scrollDiagnosis)
        );

        repo = new KisaanRepository(this);
        session = new SessionManager(this);
        farmer = repo.findFarmerById(session.getFarmerId());
        activeLang = LocaleHelper.normalizeCode(session.getLanguageCode());

        toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvSeverityBadge = findViewById(R.id.tvDetailSeverityBadge);
        tvHeading = findViewById(R.id.tvDetailHeading);
        tvScientificName = findViewById(R.id.tvDetailScientificName);
        tvConfidence = findViewById(R.id.tvDetailConfidence);
        tvSummary = findViewById(R.id.tvDetailSummary);
        tvSymptomsLabel = findViewById(R.id.tvDetailSymptomsLabel);
        tvSymptoms = findViewById(R.id.tvDetailSymptoms);
        tvCausesLabel = findViewById(R.id.tvDetailCausesLabel);
        tvCauses = findViewById(R.id.tvDetailCauses);
        tvTopPreds = findViewById(R.id.tvDetailTopPreds);
        tvTranslateSectionLabel = findViewById(R.id.tvTranslateSectionLabel);
        tvOrganicLabel = findViewById(R.id.tvOrganicLabel);
        tvOrganic = findViewById(R.id.tvOrganicTreatment);
        tvChemicalLabel = findViewById(R.id.tvChemicalLabel);
        tvChemical = findViewById(R.id.tvChemicalTreatment);
        tvSafetyWarning = findViewById(R.id.tvSafetyWarning);
        tvPreventionLabel = findViewById(R.id.tvPreventionLabel);
        tvPrevention = findViewById(R.id.tvPreventionTips);
        tvRecoveryLabel = findViewById(R.id.tvRecoveryLabel);
        tvRecovery = findViewById(R.id.tvRecoveryTips);
        tvAudioStatus = findViewById(R.id.tvAudioStatus);
        progressConfidence = findViewById(R.id.progressConfidence);
        btnPlayAudio = findViewById(R.id.btnPlayAudio);
        btnStopAudio = findViewById(R.id.btnStopAudio);
        btnShareDiagnosis = findViewById(R.id.btnShareDiagnosis);
        btnDetailReportAlert = findViewById(R.id.btnDetailReportAlert);
        btnDelete = findViewById(R.id.btnDeleteScan);
        ImageView ivLeaf = findViewById(R.id.ivScanLeaf);

        loadIntentData();

        if (imagePath != null && !imagePath.isEmpty()) {
            File f = new File(imagePath);
            if (f.exists()) {
                Bitmap bmp = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bmp != null) {
                    ivLeaf.setImageBitmap(bmp);
                    ivLeaf.setVisibility(View.VISIBLE);
                }
            }
        }

        if (scanId > 0L) {
            btnDelete.setVisibility(View.VISIBLE);
            btnDelete.setOnClickListener(v -> confirmDeleteScan());
        }

        ChipGroup langChips = findViewById(R.id.chipGroupTranslateLang);
        selectLangChip(langChips, activeLang);
        langChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipLangTe) activeLang = "te";
            else if (id == R.id.chipLangHi) activeLang = "hi";
            else if (id == R.id.chipLangTa) activeLang = "ta";
            else if (id == R.id.chipLangKn) activeLang = "kn";
            else activeLang = "en";
            stopAudio();
            // Persist language globally without re-running ML inference or altering confidence
            session.setLanguageCode(activeLang);
            if (farmer != null) {
                repo.updateFarmerLanguage(farmer.id, activeLang);
            }
            LocaleHelper.applyLanguage(activeLang);
            renderDiagnosis();
        });

        btnPlayAudio.setOnClickListener(v -> playAudio());
        btnStopAudio.setOnClickListener(v -> stopAudio());
        btnShareDiagnosis.setOnClickListener(v -> shareDiagnosis());
        btnDetailReportAlert.setOnClickListener(v -> reportNearbyAlert());

        initTts();
        renderDiagnosis();
    }

    private void loadIntentData() {
        Intent in = getIntent();
        scanId = in.getLongExtra(EXTRA_SCAN_ID, -1L);
        if (scanId > 0L) {
            DiseaseScan scan = repo.findScanById(scanId);
            if (scan != null) {
                rawLabel = scan.predictedLabel;
                cropName = scan.cropName;
                conditionName = scan.conditionName;
                confidence = scan.confidence;
                topPreds = scan.topPredictions;
                imagePath = scan.imagePath;
                return;
            }
        }
        rawLabel = in.getStringExtra(EXTRA_RAW_LABEL);
        cropName = in.getStringExtra(EXTRA_CROP_NAME);
        conditionName = in.getStringExtra(EXTRA_CONDITION_NAME);
        confidence = in.getFloatExtra(EXTRA_CONFIDENCE, 0f);
        topPreds = in.getStringExtra(EXTRA_TOP_PREDS);
        imagePath = in.getStringExtra(EXTRA_IMAGE_PATH);

        if (cropName == null || cropName.trim().isEmpty()) cropName = "Crop";
        if (conditionName == null || conditionName.trim().isEmpty()) conditionName = "Unknown Condition";
        if (rawLabel == null) rawLabel = "";
        if (topPreds == null) topPreds = "";
    }

    private void selectLangChip(ChipGroup group, String code) {
        if ("te".equals(code)) group.check(R.id.chipLangTe);
        else if ("hi".equals(code)) group.check(R.id.chipLangHi);
        else if ("ta".equals(code)) group.check(R.id.chipLangTa);
        else if ("kn".equals(code)) group.check(R.id.chipLangKn);
        else group.check(R.id.chipLangEn);
    }

    private Context locCtx() {
        return LocaleHelper.getLocalizedContext(this, activeLang);
    }

    private void renderDiagnosis() {
        Context lctx = locCtx();
        currentDetails = DiagnosisTranslator.translate(rawLabel, cropName, conditionName, confidence, activeLang);
        int pct = Math.max(0, Math.min(100, Math.round(confidence * 100f)));

        // Translate all chrome labels immediately using localized context
        toolbar.setTitle(lctx.getString(R.string.title_diagnosis_detail));
        tvSymptomsLabel.setText(lctx.getString(R.string.section_symptoms));
        tvCausesLabel.setText(lctx.getString(R.string.section_causes));
        tvTranslateSectionLabel.setText(lctx.getString(R.string.section_translate_diagnosis));
        tvOrganicLabel.setText(lctx.getString(R.string.section_organic_treatment));
        tvChemicalLabel.setText(lctx.getString(R.string.section_chemical_treatment));
        tvPreventionLabel.setText(lctx.getString(R.string.section_prevention));
        tvRecoveryLabel.setText(lctx.getString(R.string.section_recovery));
        btnPlayAudio.setText(lctx.getString(R.string.btn_play_audio));
        btnStopAudio.setText(lctx.getString(R.string.btn_stop_audio));
        btnShareDiagnosis.setText(lctx.getString(R.string.btn_share));
        btnDetailReportAlert.setText(lctx.getString(R.string.btn_report_alert));
        btnDelete.setText(lctx.getString(R.string.btn_delete_scan));
        tvAudioStatus.setText(lctx.getString(R.string.audio_ready_hint));

        tvSeverityBadge.setText(currentDetails.severityLabel);
        int badgeColor = currentDetails.healthy
                ? ContextCompat.getColor(this, R.color.emerald_success)
                : (confidence >= 0.78f
                ? ContextCompat.getColor(this, R.color.coral_danger)
                : ContextCompat.getColor(this, R.color.amber_warning));
        tvSeverityBadge.setTextColor(badgeColor);

        tvHeading.setText(currentDetails.heading);
        if (currentDetails.scientificName != null && !currentDetails.scientificName.isEmpty()) {
            tvScientificName.setVisibility(View.VISIBLE);
            tvScientificName.setText(lctx.getString(R.string.label_scientific_name, currentDetails.scientificName));
        } else {
            tvScientificName.setVisibility(View.GONE);
        }
        tvConfidence.setText(lctx.getString(R.string.label_confidence_pct, pct));
        progressConfidence.setProgress(pct);
        tvSummary.setText(currentDetails.summary);
        tvSymptoms.setText(currentDetails.symptoms);
        tvCauses.setText(currentDetails.causes);
        tvOrganic.setText(currentDetails.organicTreatment);
        tvChemical.setText(currentDetails.chemicalTreatment);
        tvSafetyWarning.setText(currentDetails.safetyWarning);
        tvPrevention.setText(currentDetails.prevention);
        tvRecovery.setText(currentDetails.recovery);

        if (topPreds != null && !topPreds.trim().isEmpty()) {
            tvTopPreds.setVisibility(View.VISIBLE);
            tvTopPreds.setText(lctx.getString(R.string.label_top_matches_prefix, topPreds));
        } else {
            tvTopPreds.setVisibility(View.GONE);
        }
    }

    private void initTts() {
        try {
            tts = new TextToSpeech(this, status -> {
                ttsReady = status == TextToSpeech.SUCCESS;
                if (ttsReady && tts != null) {
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override
                        public void onStart(String utteranceId) {
                            runOnUiThread(() -> {
                                btnStopAudio.setEnabled(true);
                                tvAudioStatus.setText(locCtx().getString(R.string.audio_playing));
                            });
                        }

                        @Override
                        public void onDone(String utteranceId) {
                            runOnUiThread(() -> {
                                btnStopAudio.setEnabled(false);
                                tvAudioStatus.setText(locCtx().getString(R.string.audio_ready_hint));
                            });
                        }

                        @Override
                        public void onError(String utteranceId) {
                            runOnUiThread(() -> {
                                btnStopAudio.setEnabled(false);
                                tvAudioStatus.setText(locCtx().getString(R.string.audio_unavailable));
                            });
                        }
                    });
                }
            });
        } catch (Exception ignored) {
            ttsReady = false;
        }
    }

    private void playAudio() {
        if (currentDetails == null) return;
        Context lctx = locCtx();
        if (!ttsReady || tts == null) {
            tvAudioStatus.setText(lctx.getString(R.string.audio_unavailable));
            Toast.makeText(this, lctx.getString(R.string.audio_unavailable), Toast.LENGTH_SHORT).show();
            return;
        }
        Locale loc = DiagnosisTranslator.ttsLocaleFor(activeLang);
        int langResult = tts.setLanguage(loc);
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            tvAudioStatus.setText(lctx.getString(R.string.audio_lang_fallback));
            tts.setLanguage(new Locale("en", "IN"));
        } else {
            tvAudioStatus.setText(lctx.getString(R.string.audio_playing));
        }
        String text = currentDetails.toSpeechText(cropName, conditionName, confidence);
        btnStopAudio.setEnabled(true);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kisaan_diagnosis_tts");
    }

    private void stopAudio() {
        if (tts != null) {
            try {
                tts.stop();
            } catch (Exception ignored) {
            }
        }
        if (btnStopAudio != null) btnStopAudio.setEnabled(false);
        if (tvAudioStatus != null) tvAudioStatus.setText(locCtx().getString(R.string.audio_ready_hint));
    }

    private void shareDiagnosis() {
        if (currentDetails == null) return;
        Context lctx = locCtx();
        int pct = Math.round(confidence * 100f);
        String body = lctx.getString(R.string.app_name) + " — " + lctx.getString(R.string.title_diagnosis_detail) + "\n"
                + currentDetails.heading + " (" + pct + "%)\n"
                + (currentDetails.scientificName != null && !currentDetails.scientificName.isEmpty()
                ? lctx.getString(R.string.label_scientific_name, currentDetails.scientificName) + "\n" : "")
                + "\n" + lctx.getString(R.string.section_symptoms) + ":\n" + currentDetails.symptoms
                + "\n\n" + lctx.getString(R.string.section_causes) + ":\n" + currentDetails.causes
                + "\n\n" + lctx.getString(R.string.section_organic_treatment) + ":\n" + currentDetails.organicTreatment
                + "\n\n" + lctx.getString(R.string.section_chemical_treatment) + ":\n" + currentDetails.chemicalTreatment
                + "\n\n" + lctx.getString(R.string.section_prevention) + ":\n" + currentDetails.prevention
                + "\n\n" + lctx.getString(R.string.section_recovery) + ":\n" + currentDetails.recovery;
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_SUBJECT, currentDetails.heading);
        share.putExtra(Intent.EXTRA_TEXT, body);
        startActivity(Intent.createChooser(share, lctx.getString(R.string.btn_share)));
    }

    private void reportNearbyAlert() {
        Context lctx = locCtx();
        if (farmer == null) {
            Toast.makeText(this, lctx.getString(R.string.err_phone_not_found), Toast.LENGTH_SHORT).show();
            return;
        }
        int pct = Math.round(confidence * 100f);
        repo.addDiseaseAlert(
                farmer.state,
                farmer.district,
                cropName,
                conditionName,
                confidence >= 0.78f ? "HIGH" : "MEDIUM",
                lctx.getString(R.string.alert_note_from_scan, pct),
                farmer.phone
        );
        Toast.makeText(this, lctx.getString(R.string.msg_alert_reported), Toast.LENGTH_SHORT).show();
    }

    private void confirmDeleteScan() {
        if (farmer == null || scanId <= 0L) return;
        Context lctx = locCtx();
        new MaterialAlertDialogBuilder(this, R.style.Widget_Kisaan_Dialog)
                .setTitle(lctx.getString(R.string.btn_delete_scan))
                .setMessage(lctx.getString(R.string.msg_confirm_delete_scan))
                .setNegativeButton(lctx.getString(R.string.btn_cancel), null)
                .setPositiveButton(lctx.getString(R.string.btn_delete), (d, w) -> {
                    repo.deleteScan(scanId, farmer.id);
                    Toast.makeText(this, lctx.getString(R.string.msg_deleted), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .show();
    }

    @Override
    protected void onDestroy() {
        stopAudio();
        if (tts != null) {
            try {
                tts.shutdown();
            } catch (Exception ignored) {
            }
            tts = null;
        }
        super.onDestroy();
    }
}
