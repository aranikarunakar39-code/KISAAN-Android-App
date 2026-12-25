package com.example.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.example.R;
import com.example.data.AgronomyKnowledge;
import com.example.data.AlertGeoHelper;
import com.example.data.IndianLocations;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivitySubmitDiseaseReportBinding;
import com.example.firebase.DiseaseAlertsRepository;
import com.example.model.Farmer;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Allows farmers to submit suspected disease reports with optional leaf photo
 * (via zero-permission Photo Picker or Camera + FileProvider), state/district,
 * optional real GPS coordinates, affected area, severity, and description.
 * Always saves as PENDING REVIEW — never publishes directly as verified.
 * Zero PII (phone/email/name) is uploaded to Firestore.
 */
public class SubmitDiseaseReportActivity extends AppCompatActivity {
    public static final String EXTRA_PREFILL_CROP = "prefill_crop";
    public static final String EXTRA_PREFILL_DISEASE = "prefill_disease";

    private ActivitySubmitDiseaseReportBinding binding;
    private KisaanRepository repository;
    private DiseaseAlertsRepository cloudRepo;
    private IndianLocations locations;
    private Farmer currentFarmer;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private String selectedSeverityCode = "MODERATE";
    private Double capturedLat = null;
    private Double capturedLon = null;
    private String localPhotoPath = "";
    private String photoThumbBase64 = "";
    private Uri pendingCameraUri = null;
    private boolean submitting = false;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) processSelectedPhoto(uri);
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && pendingCameraUri != null) {
                    processSelectedPhoto(pendingCameraUri);
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (Boolean.TRUE.equals(granted)) {
                    launchCameraCapture();
                } else {
                    Toast.makeText(this, R.string.alert_photo_error, Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), results -> {
                Boolean fine = results.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarse = results.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    fetchOptionalGps();
                } else {
                    binding.tvGpsStatus.setText(R.string.alert_location_denied_fallback);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySubmitDiseaseReportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, binding.scrollSubmitReport);

        repository = new KisaanRepository(this);
        cloudRepo = new DiseaseAlertsRepository(this);
        locations = IndianLocations.getInstance(this);
        SessionManager session = new SessionManager(this);
        currentFarmer = repository.findFarmerById(session.getFarmerId());

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        setupDropdowns();
        applyPrefills();
        setupListeners();
    }

    private void setupDropdowns() {
        // Crop suggestions (allows free typing too)
        binding.actvReportCrop.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, AgronomyKnowledge.CALCULATOR_CROPS));

        // Localized severity labels mapped back to stable codes
        String[] sevLabels = {
                getString(R.string.alert_sev_low),
                getString(R.string.alert_sev_moderate),
                getString(R.string.alert_sev_high)
        };
        String[] sevCodes = {"LOW", "MODERATE", "HIGH"};
        binding.actvReportSeverity.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, sevLabels));
        binding.actvReportSeverity.setText(sevLabels[1], false);
        binding.actvReportSeverity.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < sevCodes.length) {
                selectedSeverityCode = sevCodes[position];
            }
        });

        // All 28 Indian states + 8 UTs with dependent district list
        List<String> states = locations.getStatesAndUts();
        binding.actvReportState.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, states));

        binding.actvReportState.setOnItemClickListener((parent, view, position, id) -> {
            String pickedState = (String) parent.getItemAtPosition(position);
            updateDistrictOptions(pickedState, null);
        });

        if (currentFarmer != null && !currentFarmer.state.isEmpty()) {
            binding.actvReportState.setText(currentFarmer.state, false);
            updateDistrictOptions(currentFarmer.state, currentFarmer.district);
        } else if (!states.isEmpty()) {
            binding.actvReportState.setText(states.get(0), false);
            updateDistrictOptions(states.get(0), null);
        }
    }

    private void updateDistrictOptions(String state, String preferredDistrict) {
        List<String> districts = locations.getDistrictsFor(state);
        binding.actvReportDistrict.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, districts));
        if (preferredDistrict != null && districts.contains(preferredDistrict)) {
            binding.actvReportDistrict.setText(preferredDistrict, false);
        } else if (!districts.isEmpty()) {
            binding.actvReportDistrict.setText(districts.get(0), false);
        } else {
            binding.actvReportDistrict.setText("", false);
        }
    }

    private void applyPrefills() {
        String preCrop = getIntent().getStringExtra(EXTRA_PREFILL_CROP);
        String preDisease = getIntent().getStringExtra(EXTRA_PREFILL_DISEASE);
        if (preCrop != null && !preCrop.trim().isEmpty()) {
            binding.actvReportCrop.setText(preCrop.trim(), false);
        }
        if (preDisease != null && !preDisease.trim().isEmpty()) {
            binding.etReportDisease.setText(preDisease.trim());
        }
    }

    private void setupListeners() {
        binding.btnPickPhoto.setOnClickListener(v -> pickMediaLauncher.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        binding.btnTakePhoto.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                launchCameraCapture();
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        binding.btnRemovePhoto.setOnClickListener(v -> {
            localPhotoPath = "";
            photoThumbBase64 = "";
            binding.ivLeafPreview.setImageDrawable(null);
            binding.ivLeafPreview.setVisibility(View.GONE);
            binding.btnRemovePhoto.setVisibility(View.GONE);
        });

        binding.btnCaptureGps.setOnClickListener(v -> {
            if (AlertGeoHelper.hasLocationPermission(this)) {
                fetchOptionalGps();
            } else {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            }
        });

        binding.btnClearGps.setOnClickListener(v -> {
            capturedLat = null;
            capturedLon = null;
            binding.tvGpsStatus.setText(R.string.alert_distance_unknown);
            binding.btnClearGps.setVisibility(View.GONE);
        });

        binding.btnSubmitReport.setOnClickListener(v -> submitReport());
    }

    private void launchCameraCapture() {
        try {
            File dir = new File(getCacheDir(), "captures");
            if (!dir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }
            File photo = new File(dir, "alert_leaf_" + System.currentTimeMillis() + ".jpg");
            pendingCameraUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", photo);
            takePictureLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, R.string.alert_photo_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void processSelectedPhoto(Uri uri) {
        binding.btnPickPhoto.setEnabled(false);
        binding.btnTakePhoto.setEnabled(false);
        executor.execute(() -> {
            try {
                AlertGeoHelper.PhotoResult res = AlertGeoHelper.saveAndCompressLeafPhoto(this, uri);
                Bitmap preview = AlertGeoHelper.decodePhoto(res.localPath, res.thumbnailBase64);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    binding.btnPickPhoto.setEnabled(true);
                    binding.btnTakePhoto.setEnabled(true);
                    localPhotoPath = res.localPath;
                    photoThumbBase64 = res.thumbnailBase64;
                    if (preview != null) {
                        binding.ivLeafPreview.setImageBitmap(preview);
                        binding.ivLeafPreview.setVisibility(View.VISIBLE);
                        binding.btnRemovePhoto.setVisibility(View.VISIBLE);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    binding.btnPickPhoto.setEnabled(true);
                    binding.btnTakePhoto.setEnabled(true);
                    Toast.makeText(this, R.string.alert_photo_error, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void fetchOptionalGps() {
        binding.btnCaptureGps.setEnabled(false);
        AlertGeoHelper.fetchCurrentLocation(this, new AlertGeoHelper.LocationResultCallback() {
            @Override
            public void onLocation(Double latitude, Double longitude) {
                if (isFinishing() || isDestroyed()) return;
                binding.btnCaptureGps.setEnabled(true);
                capturedLat = latitude;
                capturedLon = longitude;
                binding.tvGpsStatus.setText(String.format(Locale.US,
                        getString(R.string.alert_gps_captured), latitude, longitude));
                binding.btnClearGps.setVisibility(View.VISIBLE);
            }

            @Override
            public void onUnavailable() {
                if (isFinishing() || isDestroyed()) return;
                binding.btnCaptureGps.setEnabled(true);
                binding.tvGpsStatus.setText(R.string.alert_location_unavailable);
            }
        });
    }

    private void submitReport() {
        if (submitting) return;
        String crop = binding.actvReportCrop.getText() != null
                ? binding.actvReportCrop.getText().toString().trim() : "";
        String disease = binding.etReportDisease.getText() != null
                ? binding.etReportDisease.getText().toString().trim() : "";
        String area = binding.etAffectedArea.getText() != null
                ? binding.etAffectedArea.getText().toString().trim() : "";
        String state = binding.actvReportState.getText() != null
                ? binding.actvReportState.getText().toString().trim() : "";
        String district = binding.actvReportDistrict.getText() != null
                ? binding.actvReportDistrict.getText().toString().trim() : "";
        String desc = binding.etReportDescription.getText() != null
                ? binding.etReportDescription.getText().toString().trim() : "";

        if (crop.isEmpty() || disease.isEmpty() || state.isEmpty() || district.isEmpty()) {
            Toast.makeText(this, R.string.err_alert_fields, Toast.LENGTH_SHORT).show();
            return;
        }

        submitting = true;
        binding.btnSubmitReport.setEnabled(false);
        binding.progressSubmit.setVisibility(View.VISIBLE);

        // Local record keeps reporter phone strictly on-device (never sent to Firestore)
        String localPhone = currentFarmer != null ? currentFarmer.phone : "";
        String uid = cloudRepo.getCurrentUid() != null ? cloudRepo.getCurrentUid() : "";
        long localId = repository.addDiseaseReport(
                state, district, crop, disease, selectedSeverityCode, area, desc,
                capturedLat, capturedLon, localPhotoPath, photoThumbBase64,
                "", uid, localPhone, false
        );

        if (!cloudRepo.isSignedIn()) {
            finishWithResult(getString(R.string.alert_submitted_local_only));
            return;
        }

        cloudRepo.submitPendingReport(
                state, district, crop, disease, selectedSeverityCode, area, desc,
                capturedLat, capturedLon, photoThumbBase64,
                new DiseaseAlertsRepository.ActionCallback() {
                    @Override
                    public void onSuccess(String documentId) {
                        repository.markAlertCloudSynced(localId, documentId, uid);
                        if (isFinishing() || isDestroyed()) return;
                        finishWithResult(getString(R.string.alert_submitted_cloud_ok));
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing() || isDestroyed()) return;
                        finishWithResult(getString(R.string.alert_cloud_sync_err, message));
                    }
                }
        );
    }

    private void finishWithResult(String message) {
        submitting = false;
        binding.progressSubmit.setVisibility(View.GONE);
        binding.btnSubmitReport.setEnabled(true);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        setResult(RESULT_OK);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
