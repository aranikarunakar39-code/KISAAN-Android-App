package com.example.ui;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.example.R;
import com.example.data.AlertFilterUtils;
import com.example.data.AlertGeoHelper;
import com.example.data.AlertNotificationHelper;
import com.example.data.KisaanDbHelper;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.firebase.DiseaseAlertsRepository;
import com.example.model.DiseaseAlert;
import com.google.android.material.chip.ChipGroup;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {36})
public class DiseaseAlertsTest {
    private Context context;
    private KisaanRepository repo;
    private SessionManager session;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        KisaanDbHelper.resetInstance(context);
        repo = new KisaanRepository(context);
        session = new SessionManager(context);
        session.logoutFarmer();
        SessionManager.endAdminSession();

        long fid = repo.registerFarmer("Kiran", "9876543210", "Telangana", "Warangal", "en");
        session.saveFarmerSession(fid, "9876543210", "en");
    }

    @After
    public void tearDown() {
        SessionManager.endAdminSession();
    }

    @Test
    public void testZeroFabricatedAlertsOnFreshDatabase() {
        assertTrue(repo.getDiseaseAlerts(null, null).isEmpty());
        assertTrue(repo.getVerifiedAlerts(null, null).isEmpty());
        assertTrue(repo.getUnverifiedSubmissions(null, null).isEmpty());
        assertEquals(0, repo.countActiveAlertsInDistrict("Telangana", "Warangal"));
    }

    @Test
    public void testStrictPendingVsVerifiedSeparationAndRejection() {
        long r1 = repo.addDiseaseReport("Telangana", "Warangal", "Cotton", "Bollworm",
                "HIGH", "2 acres", "Larvae seen", 17.9689, 79.5941, "", "", "", "uid1", "9876543210", false);
        long r2 = repo.addDiseaseReport("Telangana", "Warangal", "Tomato", "Late blight",
                "MODERATE", "1 acre", "Dark leaf lesions", null, null, "", "", "", "uid2", "9876543210", false);

        assertTrue(repo.getVerifiedAlerts("Telangana", "Warangal").isEmpty());
        assertEquals(2, repo.getUnverifiedSubmissions("Telangana", "Warangal").size());

        repo.verifyDiseaseAlert(r1, "HIGH", "Bored bolls", "Use pheromone traps", "farmadmin");
        repo.rejectDiseaseAlert(r2, "Insufficient evidence");

        List<DiseaseAlert> verified = repo.getVerifiedAlerts("Telangana", "Warangal");
        assertEquals(1, verified.size());
        assertEquals("Cotton", verified.get(0).cropName);
        assertTrue(verified.get(0).isVerified());
        assertEquals("Bored bolls", verified.get(0).symptoms);

        List<DiseaseAlert> unverified = repo.getUnverifiedSubmissions("Telangana", "Warangal");
        assertEquals(1, unverified.size());
        assertTrue(unverified.get(0).isRejected());
        assertEquals("Insufficient evidence", unverified.get(0).adminNote);
    }

    @Test
    public void testDistanceMathAndFormatting() {
        assertNull(AlertGeoHelper.distanceKm(null, 79.0, 17.0, 79.0));
        assertNull(AlertGeoHelper.distanceKm(Double.NaN, 79.0, 17.0, 79.0));

        // Warangal to Hyderabad ~135-145 km
        Double km = AlertGeoHelper.distanceKm(17.9689, 79.5941, 17.3850, 78.4867);
        assertNotNull(km);
        assertTrue("Expected ~134 km, got " + km, km > 125.0 && km < 145.0);
        assertEquals("< 1 km", AlertGeoHelper.formatDistance(0.4));
        assertEquals("5.2 km", AlertGeoHelper.formatDistance(5.23));
        assertEquals("134 km", AlertGeoHelper.formatDistance(134.1));
    }

    @Test
    public void testAlertFilterUtilsAndProximitySort() {
        long now = System.currentTimeMillis();
        long day = 86_400_000L;

        DiseaseAlert near = new DiseaseAlert(1L, "f1", "u1", "Telangana", "Warangal",
                "Tomato", "Late blight", "HIGH", "1 acre", "", 17.97, 79.60, "", "",
                "", "", now - 3600_000L, "", DiseaseAlert.STATUS_VERIFIED, "admin", now, "", true);
        DiseaseAlert far = new DiseaseAlert(2L, "f2", "u2", "Telangana", "Hyderabad",
                "Chilli", "Leaf curl", "LOW", "3 acres", "", 17.38, 78.48, "", "",
                "", "", now - (5L * day), "", DiseaseAlert.STATUS_VERIFIED, "admin", now, "", true);
        DiseaseAlert old = new DiseaseAlert(3L, "f3", "u3", "Andhra Pradesh", "Guntur",
                "Tomato", "Early blight", "MODERATE", "2 acres", "", null, null, "", "",
                "", "", now - (20L * day), "", DiseaseAlert.STATUS_VERIFIED, "admin", now, "", true);

        List<DiseaseAlert> all = Arrays.asList(far, old, near);

        assertEquals(2, AlertFilterUtils.filter(all, "Tomato", "ALL", "ALL", "ALL", now).size());
        assertEquals(1, AlertFilterUtils.filter(all, "ALL", "Leaf curl", "ALL", "ALL", now).size());
        assertEquals(1, AlertFilterUtils.filter(all, "ALL", "ALL", "HIGH", "ALL", now).size());
        assertEquals(1, AlertFilterUtils.filter(all, "ALL", "ALL", "ALL", AlertFilterUtils.DATE_24H, now).size());
        assertEquals(2, AlertFilterUtils.filter(all, "ALL", "ALL", "ALL", AlertFilterUtils.DATE_7D, now).size());
        assertEquals(3, AlertFilterUtils.filter(all, "ALL", "ALL", "ALL", AlertFilterUtils.DATE_30D, now).size());

        assertEquals(2, AlertFilterUtils.distinctCrops(all).size());
        assertEquals(3, AlertFilterUtils.distinctDiseases(all).size());

        List<DiseaseAlert> sorted = AlertFilterUtils.sortByProximityIfAvailable(all, 17.9689, 79.5941);
        assertEquals(1L, sorted.get(0).id);
        assertEquals(2L, sorted.get(1).id);
        assertEquals(3L, sorted.get(2).id); // No coords sorts last
    }

    @Test
    public void testNotificationGatingAndDeduplication() {
        DiseaseAlert pendingHigh = new DiseaseAlert(1L, "rep1", "u1", "Telangana", "Warangal",
                "Cotton", "Bollworm", "HIGH", "", "", 17.97, 79.60, "", "",
                "", "", System.currentTimeMillis(), "", DiseaseAlert.STATUS_PENDING, "", 0L, "", true);
        DiseaseAlert verifiedLow = new DiseaseAlert(2L, "a2", "u1", "Telangana", "Warangal",
                "Cotton", "Leaf spot", "LOW", "", "", 17.97, 79.60, "", "",
                "", "", System.currentTimeMillis(), "", DiseaseAlert.STATUS_VERIFIED, "admin", 1L, "", true);
        DiseaseAlert verifiedFar = new DiseaseAlert(3L, "a3", "u1", "Kerala", "Wayanad",
                "Pepper", "Wilt", "HIGH", "", "", 11.68, 76.13, "", "",
                "", "", System.currentTimeMillis(), "", DiseaseAlert.STATUS_VERIFIED, "admin", 1L, "", true);
        DiseaseAlert verifiedNear = new DiseaseAlert(4L, "a4", "u1", "Telangana", "Warangal",
                "Tomato", "Late blight", "HIGH", "", "", 17.97, 79.60, "", "",
                "", "", System.currentTimeMillis(), "", DiseaseAlert.STATUS_VERIFIED, "admin", 1L, "", true);

        assertFalse(AlertNotificationHelper.isImportantNearbyVerifiedAlert(
                pendingHigh, "Telangana", "Warangal", 17.96, 79.59));
        assertFalse(AlertNotificationHelper.isImportantNearbyVerifiedAlert(
                verifiedLow, "Telangana", "Warangal", 17.96, 79.59));
        assertFalse(AlertNotificationHelper.isImportantNearbyVerifiedAlert(
                verifiedFar, "Telangana", "Warangal", 17.96, 79.59));
        assertTrue(AlertNotificationHelper.isImportantNearbyVerifiedAlert(
                verifiedNear, "Telangana", "Warangal", 17.96, 79.59));
        // District match works even when farmer GPS is null
        assertTrue(AlertNotificationHelper.isImportantNearbyVerifiedAlert(
                verifiedNear, "Telangana", "Warangal", null, null));

        String key = AlertNotificationHelper.notificationKeyFor(verifiedNear);
        assertFalse(AlertNotificationHelper.hasBeenNotified(context, key));
        AlertNotificationHelper.markNotified(context, key);
        assertTrue(AlertNotificationHelper.hasBeenNotified(context, key));
    }

    @Test
    public void testCloudPayloadHasZeroPiiAlwaysPendingAndValidatesCoords() {
        Map<String, Object> payload = DiseaseAlertsRepository.buildReportPayload(
                "uid_abc", "Telangana", "Warangal", "Cotton", "Bollworm",
                "extreme", "2 acres", "Observed in field",
                999.0, 79.5, "abc");

        assertEquals(DiseaseAlert.STATUS_PENDING, payload.get("status"));
        assertEquals("MODERATE", payload.get("severity"));
        assertFalse(payload.containsKey("latitude"));
        assertFalse(payload.containsKey("longitude"));
        assertFalse(payload.containsKey("phone"));
        assertFalse(payload.containsKey("reportedByPhone"));
        assertFalse(payload.containsKey("email"));
        assertFalse(payload.containsKey("fullName"));
        assertFalse(payload.containsKey("adminNote"));
        assertEquals("abc", payload.get("photoThumbnailBase64"));

        // Valid coordinates are kept
        Map<String, Object> withGeo = DiseaseAlertsRepository.buildReportPayload(
                "uid_abc", "Telangana", "Warangal", "Cotton", "Bollworm",
                "high", "", "", 17.9689, 79.5941, "");
        assertEquals("HIGH", withGeo.get("severity"));
        assertEquals(17.9689, (Double) withGeo.get("latitude"), 0.0001);
        assertEquals(79.5941, (Double) withGeo.get("longitude"), 0.0001);
        assertFalse(withGeo.containsKey("photoThumbnailBase64"));
    }

    @Test
    public void testAlertMapViewPlotsOnlyVerifiedWithCoordinates() {
        AlertMapView map = new AlertMapView(context);
        DiseaseAlert pending = new DiseaseAlert(1L, "", "", "Telangana", "Warangal",
                "Cotton", "Bollworm", "HIGH", "", "", 17.97, 79.60, "", "",
                "", "", System.currentTimeMillis(), "", DiseaseAlert.STATUS_PENDING, "", 0L, "", false);
        DiseaseAlert verifiedNoCoords = new DiseaseAlert(2L, "", "", "Telangana", "Warangal",
                "Tomato", "Early blight", "MODERATE", "", "", null, null, "", "",
                "", "", System.currentTimeMillis(), "", DiseaseAlert.STATUS_VERIFIED, "admin", 1L, "", false);
        DiseaseAlert verifiedWithCoords = new DiseaseAlert(3L, "", "", "Telangana", "Warangal",
                "Chilli", "Leaf curl", "LOW", "", "", 17.96, 79.59, "", "",
                "", "", System.currentTimeMillis(), "", DiseaseAlert.STATUS_VERIFIED, "admin", 1L, "", false);

        map.setAlerts(Arrays.asList(pending, verifiedNoCoords, verifiedWithCoords), 17.95, 79.58);
        assertEquals(1, map.getPlottedCount());

        map.setAlerts(Collections.emptyList(), null, null);
        assertEquals(0, map.getPlottedCount());
    }

    @Test
    public void testActivitiesInflateAndSeparateVerifiedFromSubmissions() {
        long pendingId = repo.addDiseaseReport("Telangana", "Warangal", "Cotton", "Bollworm",
                "HIGH", "2 acres", "Pending desc", 17.96, 79.59, "", "", "", "", "9876543210", false);
        long verifiedId = repo.addDiseaseReport("Telangana", "Warangal", "Tomato", "Late blight",
                "MODERATE", "1 acre", "Verified desc", 17.97, 79.60, "", "", "", "", "9876543210", false);
        repo.verifyDiseaseAlert(verifiedId, "MODERATE", "Water-soaked spots", "Copper spray", "farmadmin");

        DiseaseAlertsActivity listAct = Robolectric.buildActivity(DiseaseAlertsActivity.class).setup().get();
        TextView tvCount = listAct.findViewById(R.id.tvResultsCount);
        assertTrue(tvCount.getText().toString().contains("1"));

        ChipGroup tabs = listAct.findViewById(R.id.chipGroupSectionTabs);
        tabs.check(R.id.chipTabSubmissions);
        assertTrue(tvCount.getText().toString().contains("1"));

        // Map toggle works on Verified tab
        tabs.check(R.id.chipTabVerified);
        ChipGroup mode = listAct.findViewById(R.id.chipGroupViewMode);
        mode.check(R.id.chipViewMap);
        assertEquals(View.VISIBLE, listAct.findViewById(R.id.containerMapSection).getVisibility());

        // SubmitDiseaseReportActivity inflates cleanly
        SubmitDiseaseReportActivity submitAct = Robolectric.buildActivity(SubmitDiseaseReportActivity.class).create().get();
        assertNotNull(submitAct.findViewById(R.id.btnSubmitReport));
        assertNotNull(submitAct.findViewById(R.id.btnPickPhoto));
        assertNotNull(submitAct.findViewById(R.id.btnCaptureGps));

        // AlertDetailActivity inflates for both verified and pending alerts
        Intent verifiedIntent = new Intent(context, AlertDetailActivity.class);
        verifiedIntent.putExtra(AlertDetailActivity.EXTRA_ALERT_ID, verifiedId);
        verifiedIntent.putExtra(AlertDetailActivity.EXTRA_FARMER_LAT, 17.9689);
        verifiedIntent.putExtra(AlertDetailActivity.EXTRA_FARMER_LON, 79.5941);
        AlertDetailActivity detailAct = Robolectric.buildActivity(AlertDetailActivity.class, verifiedIntent).create().get();
        assertEquals(View.VISIBLE, detailAct.findViewById(R.id.btnShareAlert).getVisibility());
        assertEquals(View.VISIBLE, detailAct.findViewById(R.id.btnOpenInMaps).getVisibility());

        Intent pendingIntent = new Intent(context, AlertDetailActivity.class);
        pendingIntent.putExtra(AlertDetailActivity.EXTRA_ALERT_ID, pendingId);
        AlertDetailActivity pendingDetail = Robolectric.buildActivity(AlertDetailActivity.class, pendingIntent).create().get();
        assertEquals(View.GONE, pendingDetail.findViewById(R.id.btnShareAlert).getVisibility());

        // AdminDashboardActivity Alerts tab inflates cleanly with Pending & Verified sections
        SessionManager.startAdminSession("farmadmin");
        AdminDashboardActivity adminAct = Robolectric.buildActivity(AdminDashboardActivity.class).setup().get();
        ChipGroup adminTabs = adminAct.findViewById(R.id.chipGroupAdminTabs);
        adminTabs.check(R.id.chipTabAlerts);
        assertNotNull(adminAct.findViewById(R.id.containerAdminList));
    }

    @Test
    @Config(qualifiers = "te")
    public void testTeluguInflation() {
        assertNotNull(Robolectric.buildActivity(DiseaseAlertsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(SubmitDiseaseReportActivity.class).create().get());
    }

    @Test
    @Config(qualifiers = "hi")
    public void testHindiInflation() {
        assertNotNull(Robolectric.buildActivity(DiseaseAlertsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(SubmitDiseaseReportActivity.class).create().get());
    }

    @Test
    @Config(qualifiers = "ta")
    public void testTamilInflation() {
        assertNotNull(Robolectric.buildActivity(DiseaseAlertsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(SubmitDiseaseReportActivity.class).create().get());
    }

    @Test
    @Config(qualifiers = "kn")
    public void testKannadaInflation() {
        assertNotNull(Robolectric.buildActivity(DiseaseAlertsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(SubmitDiseaseReportActivity.class).create().get());
    }

    @Test
    @Config(qualifiers = "night")
    public void testDarkModeInflation() {
        assertNotNull(Robolectric.buildActivity(DiseaseAlertsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(SubmitDiseaseReportActivity.class).create().get());
        long id = repo.addDiseaseReport("Telangana", "Warangal", "Cotton", "Bollworm",
                "HIGH", "", "", 17.96, 79.59, "", "", "", "", "", false);
        Intent intent = new Intent(context, AlertDetailActivity.class);
        intent.putExtra(AlertDetailActivity.EXTRA_ALERT_ID, id);
        assertNotNull(Robolectric.buildActivity(AlertDetailActivity.class, intent).create().get());
    }
}
