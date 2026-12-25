package com.example.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.AlertGeoHelper;
import com.example.data.KisaanDbHelper;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.SessionManager;
import com.example.databinding.ActivityAdminDashboardBinding;
import com.example.firebase.DiseaseAlertsRepository;
import com.example.model.DiseaseAlert;
import com.example.model.Farmer;
import com.example.model.MarketplaceItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class AdminDashboardActivity extends AppCompatActivity {
    private ActivityAdminDashboardBinding binding;
    private KisaanRepository repository;
    private DiseaseAlertsRepository cloudAlertsRepo;
    private boolean isCloudAdmin = false;
    private String activeTab = "FARMERS";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!SessionManager.isAdminSessionActive()) {
            startActivity(new Intent(this, AdminLoginActivity.class));
            finish();
            return;
        }

        binding = ActivityAdminDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        cloudAlertsRepo = new DiseaseAlertsRepository(this);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.tvAdminSessionLabel.setText(getString(R.string.admin_signed_in_as, SessionManager.getActiveAdminUsername()));

        cloudAlertsRepo.checkIsCloudAdmin(admin -> {
            isCloudAdmin = admin;
            if (admin && !isFinishing() && !isDestroyed()) {
                syncCloudAdminQueue();
            }
        });

        binding.btnAdminLogout.setOnClickListener(v -> {
            SessionManager.endAdminSession();
            finish();
        });
        binding.btnRotatePasscode.setOnClickListener(v -> showRotatePasscodeDialog());
        binding.btnModelManagement.setOnClickListener(
                v -> startActivity(new Intent(this, ModelManagementActivity.class)));

        binding.chipGroupAdminTabs.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipTabAlerts) activeTab = "ALERTS";
            else if (id == R.id.chipTabMarket) activeTab = "MARKET";
            else activeTab = "FARMERS";
            refreshContent();
        });

        refreshContent();
    }

    private void refreshContent() {
        int farmers = repository.countTable(KisaanDbHelper.T_FARMERS);
        int crops = repository.countTable(KisaanDbHelper.T_CROPS);
        int scans = repository.countTable(KisaanDbHelper.T_SCANS);
        int alerts = repository.countTable(KisaanDbHelper.T_ALERTS);
        int market = repository.countTable(KisaanDbHelper.T_MARKET);
        double finVol = repository.sumTotalFinanceVolume();

        binding.tvAdminMetricsSummary.setText(String.format(Locale.US,
                "Farmers: %d   •   Crops: %d   •   Leaf Scans: %d\nAlerts: %d   •   Listings: %d   •   Finance Vol: ₹%,.0f",
                farmers, crops, scans, alerts, market, finVol));

        binding.containerAdminList.removeAllViews();
        if ("ALERTS".equals(activeTab)) {
            renderAlerts();
        } else if ("MARKET".equals(activeTab)) {
            renderMarket();
        } else {
            renderFarmers();
        }
    }

    private void renderFarmers() {
        List<Farmer> list = repository.getAllFarmers();
        if (list.isEmpty()) {
            addEmpty(getString(R.string.empty_admin_farmers));
            return;
        }
        for (Farmer f : list) {
            LinearLayout body = makeCard();
            TextView title = makeText(f.fullName + " (+91 " + f.phone + ")", 15f, R.color.text_primary, true);
            TextView meta = makeText(f.district + ", " + f.state + " • " + LocaleHelper.labelFromCode(f.languageCode),
                    12.5f, R.color.text_muted, false);
            MaterialButton btnDel = makeAction(getString(R.string.btn_remove_farmer), R.color.coral_danger, () -> {
                repository.deleteFarmer(f.id);
                refreshContent();
            });
            body.addView(title);
            body.addView(meta);
            body.addView(btnDel);
        }
    }

    private void syncCloudAdminQueue() {
        cloudAlertsRepo.fetchReports(true, new DiseaseAlertsRepository.ListCallback() {
            @Override
            public void onSuccess(List<DiseaseAlert> items) {
                for (DiseaseAlert remote : items) {
                    repository.upsertCloudAlert(remote);
                }
                if (!isFinishing() && !isDestroyed() && "ALERTS".equals(activeTab)) {
                    refreshContent();
                }
            }

            @Override
            public void onError(String message) {
                // Keep local review queue usable offline
            }
        });
    }

    private void renderAlerts() {
        // Cloud admin role indicator
        TextView roleNote = makeText(
                getString(isCloudAdmin ? R.string.admin_cloud_role_active : R.string.admin_cloud_role_note),
                12f,
                isCloudAdmin ? R.color.emerald_success : R.color.text_muted,
                isCloudAdmin);
        roleNote.setPadding(dp(2), 0, dp(2), dp(10));
        binding.containerAdminList.addView(roleNote);

        List<DiseaseAlert> all = repository.getDiseaseAlerts(null, null);
        if (all.isEmpty()) {
            addEmpty(getString(R.string.empty_admin_alerts));
            return;
        }

        List<DiseaseAlert> pending = new ArrayList<>();
        List<DiseaseAlert> reviewed = new ArrayList<>();
        for (DiseaseAlert a : all) {
            if (a.isVerified() || a.isResolved()) {
                reviewed.add(a);
            } else {
                pending.add(a);
            }
        }

        TextView pendingHeader = makeText(
                getString(R.string.admin_section_pending_review) + " (" + pending.size() + ")",
                14f, R.color.amber_warning, true);
        pendingHeader.setPadding(dp(2), dp(4), dp(2), dp(6));
        binding.containerAdminList.addView(pendingHeader);

        if (pending.isEmpty()) {
            TextView none = makeText(getString(R.string.alert_empty_submissions), 12.5f, R.color.text_muted, false);
            none.setPadding(dp(4), dp(4), dp(4), dp(12));
            binding.containerAdminList.addView(none);
        } else {
            for (DiseaseAlert a : pending) {
                renderPendingAlertCard(a);
            }
        }

        TextView verifiedHeader = makeText(
                getString(R.string.admin_section_verified_alerts) + " (" + reviewed.size() + ")",
                14f, R.color.emerald_success, true);
        verifiedHeader.setPadding(dp(2), dp(12), dp(2), dp(6));
        binding.containerAdminList.addView(verifiedHeader);

        if (reviewed.isEmpty()) {
            TextView none = makeText(getString(R.string.alert_empty_verified), 12.5f, R.color.text_muted, false);
            none.setPadding(dp(4), dp(4), dp(4), dp(12));
            binding.containerAdminList.addView(none);
        } else {
            for (DiseaseAlert a : reviewed) {
                renderReviewedAlertCard(a);
            }
        }
    }

    private void renderPendingAlertCard(DiseaseAlert a) {
        LinearLayout body = makeCard();
        if (a.hasPhoto()) {
            Bitmap thumb = AlertGeoHelper.decodePhoto(a.photoPath, a.photoThumbnailBase64);
            if (thumb != null) {
                ImageView iv = new ImageView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(140));
                lp.bottomMargin = dp(8);
                iv.setLayoutParams(lp);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageBitmap(thumb);
                iv.setContentDescription(a.cropName + " " + a.diseaseName);
                body.addView(iv);
            }
        }

        TextView badge = makeText(a.status + " • " + a.severity, 11f, R.color.amber_warning, true);
        TextView title = makeText(a.cropName + " — " + a.diseaseName, 15f, R.color.text_primary, true);
        String areaPart = (a.affectedArea != null && !a.affectedArea.isEmpty()) ? (" • " + a.affectedArea) : "";
        TextView meta = makeText(a.district + ", " + a.state + areaPart, 12.5f, R.color.text_muted, false);
        body.addView(badge);
        body.addView(title);
        body.addView(meta);

        if (a.description != null && !a.description.trim().isEmpty()) {
            TextView desc = makeText(a.description, 12.5f, R.color.text_secondary, false);
            desc.setPadding(0, dp(4), 0, dp(4));
            body.addView(desc);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(makeAction(getString(R.string.admin_btn_review_verify), R.color.emerald_success,
                () -> showVerifyDialog(a)));
        actions.addView(makeAction(getString(R.string.admin_btn_reject), R.color.amber_warning,
                () -> showRejectDialog(a)));
        actions.addView(makeAction(getString(R.string.btn_delete), R.color.coral_danger, () -> {
            repository.deleteAlert(a.id);
            refreshContent();
        }));
        body.addView(actions);
    }

    private void renderReviewedAlertCard(DiseaseAlert a) {
        LinearLayout body = makeCard();
        int statusColor = a.isVerified() ? R.color.emerald_success : R.color.text_muted;
        TextView title = makeText(a.cropName + " — " + a.diseaseName + " [" + a.severity + "]",
                15f, R.color.text_primary, true);
        TextView meta = makeText(a.district + ", " + a.state + " • " + a.status,
                12.5f, statusColor, false);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        String nextStatus = a.isVerified() ? DiseaseAlert.STATUS_RESOLVED : DiseaseAlert.STATUS_VERIFIED;
        String label = a.isVerified()
                ? getString(R.string.alert_status_resolved)
                : getString(R.string.admin_btn_review_verify);
        actions.addView(makeAction(label, R.color.mint_primary, () -> {
            repository.updateAlertStatus(a.id, nextStatus);
            if (isCloudAdmin && a.firestoreId != null && !a.firestoreId.isEmpty()
                    && DiseaseAlert.STATUS_RESOLVED.equals(nextStatus)) {
                cloudAlertsRepo.resolveVerifiedAlert(a.firestoreId, new DiseaseAlertsRepository.ActionCallback() {
                    @Override
                    public void onSuccess(String documentId) {}
                    @Override
                    public void onError(String message) {}
                });
            }
            refreshContent();
        }));
        actions.addView(makeAction(getString(R.string.btn_delete), R.color.coral_danger, () -> {
            repository.deleteAlert(a.id);
            refreshContent();
        }));
        body.addView(title);
        body.addView(meta);
        body.addView(actions);
    }

    private void showVerifyDialog(DiseaseAlert alert) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(4));

        String[] severities = {"LOW", "MODERATE", "HIGH"};
        AutoCompleteTextView severityInput = new AutoCompleteTextView(this);
        severityInput.setHint(getString(R.string.hint_severity));
        severityInput.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, severities));
        severityInput.setText(alert.severity != null && !alert.severity.isEmpty() ? alert.severity : "MODERATE", false);
        severityInput.setInputType(0);
        severityInput.setOnClickListener(v -> severityInput.showDropDown());

        EditText etSymptoms = new EditText(this);
        etSymptoms.setHint(getString(R.string.admin_hint_symptoms));
        etSymptoms.setText(alert.symptoms);
        etSymptoms.setMinLines(2);

        EditText etPrevention = new EditText(this);
        etPrevention.setHint(getString(R.string.admin_hint_prevention));
        etPrevention.setText(alert.preventiveMeasures);
        etPrevention.setMinLines(2);

        form.addView(severityInput);
        form.addView(etSymptoms);
        form.addView(etPrevention);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_dialog_verify_title)
                .setView(form)
                .setPositiveButton(R.string.admin_btn_review_verify, (dialog, which) -> {
                    String sev = severityInput.getText().toString().trim();
                    if (sev.isEmpty()) sev = "MODERATE";
                    String sym = etSymptoms.getText().toString().trim();
                    String prev = etPrevention.getText().toString().trim();
                    String adminName = SessionManager.getActiveAdminUsername();

                    repository.verifyDiseaseAlert(alert.id, sev, sym, prev, adminName);

                    if (isCloudAdmin && alert.firestoreId != null && !alert.firestoreId.trim().isEmpty()) {
                        cloudAlertsRepo.verifyAndPublishReport(alert, sev, sym, prev, "Verified by admin",
                                new DiseaseAlertsRepository.ActionCallback() {
                                    @Override
                                    public void onSuccess(String documentId) {
                                        if (!isFinishing() && !isDestroyed()) {
                                            Toast.makeText(AdminDashboardActivity.this,
                                                    R.string.admin_msg_verified_ok, Toast.LENGTH_SHORT).show();
                                        }
                                    }

                                    @Override
                                    public void onError(String message) {
                                        if (!isFinishing() && !isDestroyed()) {
                                            Toast.makeText(AdminDashboardActivity.this,
                                                    getString(R.string.alert_cloud_sync_err, message),
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    }
                                });
                    } else {
                        Toast.makeText(this, R.string.admin_msg_verified_ok, Toast.LENGTH_SHORT).show();
                    }
                    refreshContent();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showRejectDialog(DiseaseAlert alert) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(4));

        EditText etNote = new EditText(this);
        etNote.setHint(getString(R.string.admin_hint_reject_note));
        etNote.setMinLines(2);
        form.addView(etNote);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_btn_reject)
                .setView(form)
                .setPositiveButton(R.string.admin_btn_reject, (dialog, which) -> {
                    String note = etNote.getText().toString().trim();
                    repository.rejectDiseaseAlert(alert.id, note);
                    if (isCloudAdmin && alert.firestoreId != null && !alert.firestoreId.trim().isEmpty()) {
                        cloudAlertsRepo.rejectReport(alert.firestoreId, note,
                                new DiseaseAlertsRepository.ActionCallback() {
                                    @Override
                                    public void onSuccess(String documentId) {}
                                    @Override
                                    public void onError(String message) {}
                                });
                    }
                    Toast.makeText(this, R.string.admin_msg_rejected_ok, Toast.LENGTH_SHORT).show();
                    refreshContent();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void renderMarket() {
        List<MarketplaceItem> list = repository.getMarketplaceItems("All", "");
        if (list.isEmpty()) {
            addEmpty(getString(R.string.empty_admin_listings));
            return;
        }
        for (MarketplaceItem m : list) {
            LinearLayout body = makeCard();
            TextView title = makeText(m.title + String.format(Locale.US, " (₹%,.0f / %s)", m.priceInr, m.unit),
                    15f, R.color.text_primary, true);
            TextView meta = makeText(m.category + " • By " + m.sellerName + " • " + m.district,
                    12.5f, R.color.text_muted, false);
            body.addView(title);
            body.addView(meta);
            body.addView(makeAction(getString(R.string.btn_remove_listing), R.color.coral_danger, () -> {
                repository.deleteMarketplaceItem(m.id);
                refreshContent();
            }));
        }
    }

    private void showRotatePasscodeDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(4));

        EditText etCurr = new EditText(this);
        etCurr.setHint(getString(R.string.hint_current_passcode));
        etCurr.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);

        EditText etNew = new EditText(this);
        etNew.setHint(getString(R.string.hint_new_passcode));
        etNew.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);

        form.addView(etCurr);
        form.addView(etNew);

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.title_change_passcode))
                .setView(form)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    char[] curr = etCurr.getText().toString().toCharArray();
                    char[] next = etNew.getText().toString().toCharArray();
                    try {
                        boolean ok = repository.rotateAdminPasscode(curr, next);
                        Toast.makeText(this, getString(ok ? R.string.msg_passcode_updated : R.string.msg_passcode_invalid),
                                Toast.LENGTH_SHORT).show();
                    } finally {
                        Arrays.fill(curr, '\0');
                        Arrays.fill(next, '\0');
                    }
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private LinearLayout makeCard() {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);
        card.setRadius(dp(16));
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
        card.setStrokeWidth(dp(1));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(12), dp(14), dp(8));
        card.addView(body);
        binding.containerAdminList.addView(card);
        return body;
    }

    private TextView makeText(String s, float sp, int colorRes, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(ContextCompat.getColor(this, colorRes));
        if (bold) tv.setTypeface(null, android.graphics.Typeface.BOLD);
        return tv;
    }

    private MaterialButton makeAction(String label, int colorRes, Runnable action) {
        MaterialButton btn = new MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle);
        btn.setText(label);
        btn.setMinimumHeight(dp(48));
        btn.setTextColor(ContextCompat.getColor(this, colorRes));
        btn.setOnClickListener(v -> action.run());
        return btn;
    }

    private void addEmpty(String text) {
        TextView tv = makeText(text, 13.5f, R.color.text_muted, false);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(16), dp(36), dp(16), dp(36));
        binding.containerAdminList.addView(tv);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
