package com.example;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.example.data.AgronomyKnowledge;
import com.example.data.AiRepository;
import com.example.data.DiseaseClassifier;
import com.example.data.IndianLocations;
import com.example.data.KisaanDbHelper;
import com.example.data.KisaanRepository;
import com.example.data.LocaleHelper;
import com.example.data.LocalNoticeAiRepository;
import com.example.data.SessionManager;
import com.example.model.CropItem;
import com.example.model.DiseaseAlert;
import com.example.model.Farmer;
import com.example.model.FinanceEntry;
import com.example.model.MarketplaceItem;
import com.example.model.ReminderItem;
import com.example.ui.AdminDashboardActivity;
import com.example.ui.LoginActivity;
import com.example.ui.RegisterActivity;
import com.example.ui.WelcomeActivity;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {36})
public class KisaanAppTest {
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
    }

    @After
    public void tearDown() {
        SessionManager.endAdminSession();
    }

    @Test
    public void testAll28StatesAnd8UnionTerritoriesWithDistricts() {
        IndianLocations loc = IndianLocations.getInstance(context);
        assertEquals(28, loc.countByType("State"));
        assertEquals(8, loc.countByType("Union Territory"));
        assertEquals(36, loc.getStatesAndUts().size());

        for (String region : loc.getStatesAndUts()) {
            List<String> districts = loc.getDistrictsFor(region);
            assertFalse("Region must have districts: " + region, districts.isEmpty());
        }
        assertTrue(loc.getDistrictsFor("Telangana").contains("Warangal"));
        assertTrue(loc.getDistrictsFor("Andhra Pradesh").contains("Guntur"));
        assertTrue(loc.getDistrictsFor("Ladakh").contains("Leh"));
    }

    @Test
    public void testFiveLanguageMapping() {
        assertEquals(5, LocaleHelper.LANGUAGE_CODES.length);
        for (String code : new String[]{"en", "te", "hi", "ta", "kn"}) {
            String label = LocaleHelper.labelFromCode(code);
            assertEquals(code, LocaleHelper.codeFromLabel(label));
        }
    }

    @Test
    public void testFarmerRegistrationAndPhoneOnlyLogin() {
        long id = repo.registerFarmer("Ramesh Kumar", "9876543210", "Telangana", "Warangal", "te");
        assertTrue(id > 0);

        // Duplicate phone must be rejected
        long dup = repo.registerFarmer("Another", "9876543210", "Tamil Nadu", "Chennai", "ta");
        assertEquals(-2L, dup);

        // Returning login by phone only
        Farmer found = repo.findFarmerByPhone("9876543210");
        assertNotNull(found);
        assertEquals("Ramesh Kumar", found.fullName);
        assertEquals("Telangana", found.state);
        assertEquals("Warangal", found.district);
        assertEquals("te", found.languageCode);

        // Non-existent phone returns null
        assertNull(repo.findFarmerByPhone("9999999999"));
        assertFalse(KisaanRepository.isValidPhone("12345"));
        assertFalse(KisaanRepository.isValidPhone("abcdefghij"));
        assertTrue(KisaanRepository.isValidPhone("9876543210"));
    }

    @Test
    public void testCropsFinanceRemindersAlertsMarketplace() {
        long farmerId = repo.registerFarmer("Sita Devi", "9123456789", "Andhra Pradesh", "Guntur", "en");

        // Crops
        long cropId = repo.addCrop(farmerId, "Chilli", "Guntur Sannam", 2.5, "Seedling", "2026-12-01", "");
        List<CropItem> crops = repo.getCropsForFarmer(farmerId);
        assertEquals(1, crops.size());
        repo.updateCropStage(cropId, "Flowering");
        assertEquals("Flowering", repo.getCropsForFarmer(farmerId).get(0).stage);

        // Finance
        repo.addFinanceEntry(farmerId, FinanceEntry.TYPE_INCOME, "Harvest Sale", "Sold batch 1", 45000, "2026-12-10", "");
        repo.addFinanceEntry(farmerId, FinanceEntry.TYPE_EXPENSE, "Fertilizer", "Urea bags", 5000, "2026-12-11", "");
        assertEquals(45000.0, repo.getFinanceTotalByType(farmerId, FinanceEntry.TYPE_INCOME), 0.01);
        assertEquals(5000.0, repo.getFinanceTotalByType(farmerId, FinanceEntry.TYPE_EXPENSE), 0.01);

        // Reminders
        long remId = repo.addReminder(farmerId, "Spray Neem oil", "Pest Spray", System.currentTimeMillis() + 3600_000, "");
        repo.setReminderCompleted(remId, farmerId, true);
        List<ReminderItem> rems = repo.getReminders(farmerId);
        assertEquals(1, rems.size());
        assertTrue(rems.get(0).completed);

        // Disease Alerts (farmer reports start PENDING until admin verifies)
        long alertId = repo.addDiseaseAlert("Andhra Pradesh", "Guntur", "Chilli", "Leaf Curl", "HIGH", "Seen in plot", "9123456789");
        assertEquals(0, repo.countActiveAlertsInDistrict("Andhra Pradesh", "Guntur"));
        assertTrue(repo.getVerifiedAlerts("Andhra Pradesh", "Guntur").isEmpty());
        assertEquals(1, repo.getUnverifiedSubmissions("Andhra Pradesh", "Guntur").size());

        repo.verifyDiseaseAlert(alertId, "HIGH", "Curled leaves", "Remove infected plants", "farmadmin");
        assertEquals(1, repo.countActiveAlertsInDistrict("Andhra Pradesh", "Guntur"));
        assertEquals(1, repo.getVerifiedAlerts("Andhra Pradesh", "Guntur").size());
        assertTrue(repo.getUnverifiedSubmissions("Andhra Pradesh", "Guntur").isEmpty());

        repo.updateAlertStatus(alertId, DiseaseAlert.STATUS_RESOLVED);
        assertEquals(0, repo.countActiveAlertsInDistrict("Andhra Pradesh", "Guntur"));

        // Marketplace
        long itemId = repo.addMarketplaceItem(farmerId, "Sita Devi", "9123456789",
                "Organic Vermicompost", "Inputs", 400, "bag", "Andhra Pradesh", "Guntur", "Fresh");
        List<MarketplaceItem> found = repo.getMarketplaceItems("Inputs", "vermi");
        assertEquals(1, found.size());
        repo.deleteMarketplaceItem(itemId);
        assertTrue(repo.getMarketplaceItems("All", "").isEmpty());
    }

    @Test
    public void testAgronomyCalculatorsAndGuides() {
        assertEquals(12, AgronomyKnowledge.getAllGuides().size());

        AgronomyKnowledge.FertilizerResult fr = AgronomyKnowledge.calculateFertilizer("Paddy (Rice)", 2.0, "Medium", false);
        assertTrue(fr.dapKg > 0 && fr.ureaKg > 0 && fr.mopKg > 0);
        assertEquals(96.0, fr.totalN, 0.01);
        assertEquals(48.0, fr.totalP, 0.01);
        assertEquals(32.0, fr.totalK, 0.01);

        AgronomyKnowledge.IrrigationResult ir = AgronomyKnowledge.calculateIrrigation("Tomato", "Sandy", "Flowering", 1.0);
        assertTrue(ir.waterLitersPerCycle > 0);
        assertEquals(3, ir.intervalDays);
    }

    @Test
    public void testAdminSecurityClaimVerifyRotateAndGate() {
        assertFalse(repo.isAdminConfigured());
        char[] pass = "Kisaan#2026".toCharArray();
        assertTrue(repo.claimAdminAccount("farmadmin", pass));
        assertTrue(repo.isAdminConfigured());

        // Second claim attempt must fail
        assertFalse(repo.claimAdminAccount("attacker", "123456".toCharArray()));

        assertFalse(repo.verifyAdminLogin("farmadmin", "wrongpass".toCharArray()));
        assertFalse(repo.verifyAdminLogin("other", pass));
        assertTrue(repo.verifyAdminLogin("farmadmin", pass));

        char[] nextPass = "NewPass#999".toCharArray();
        assertFalse(repo.rotateAdminPasscode("wrong".toCharArray(), nextPass));
        assertTrue(repo.rotateAdminPasscode(pass, nextPass));
        assertTrue(repo.verifyAdminLogin("farmadmin", nextPass));

        // Unauthorized AdminDashboardActivity finishes immediately
        AdminDashboardActivity act = Robolectric.buildActivity(AdminDashboardActivity.class).create().get();
        assertTrue(act.isFinishing());
    }

    @Test
    public void testDiseaseModelAssetsAndLabelParsing() throws Exception {
        try (InputStream is = context.getAssets().open("plant_disease_model.tflite")) {
            byte[] header = new byte[16];
            int n = is.read(header);
            assertEquals(16, n);
            String magic = new String(header, 4, 4, StandardCharsets.US_ASCII);
            assertEquals("TFL3", magic);
        }
        try (InputStream is = context.getAssets().open("plant_disease_labels.json");
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[1024];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            JSONObject obj = new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
            assertEquals(38, obj.length());
        }
        String[] parts = DiseaseClassifier.parseRawLabel("Tomato___Late_blight");
        assertEquals("Tomato", parts[0]);
        assertEquals("Late blight", parts[1]);
        assertTrue(AgronomyKnowledge.getDiseaseAdvice("Tomato___Late_blight").contains("Mancozeb"));
    }

    @Test
    public void testAiSampleRepositoryLabelsResponse() {
        AiRepository ai = new LocalNoticeAiRepository();
        AtomicReference<String> replyRef = new AtomicReference<>();
        ai.askFarmingAssistant("How to split urea fertilizer?", "Paddy", "Warangal", "en",
                (text, isSample) -> {
                    assertTrue(isSample);
                    replyRef.set(text);
                });
        assertNotNull(replyRef.get());
        assertTrue(replyRef.get().contains("Sample Response"));
    }

    @Test
    public void testCoreActivitiesLaunchAndNoExcludedFeatures() {
        WelcomeActivity welcome = Robolectric.buildActivity(WelcomeActivity.class).setup().get();
        assertNotNull(welcome.findViewById(R.id.btnGoRegister));
        assertNotNull(welcome.findViewById(R.id.btnGoLogin));

        RegisterActivity reg = Robolectric.buildActivity(RegisterActivity.class).setup().get();
        assertNotNull(reg.findViewById(R.id.etFullName));
        assertNotNull(reg.findViewById(R.id.etPhone));
        assertNotNull(reg.findViewById(R.id.actvState));
        assertNotNull(reg.findViewById(R.id.actvDistrict));
        assertNotNull(reg.findViewById(R.id.actvLanguage));

        LoginActivity login = Robolectric.buildActivity(LoginActivity.class).setup().get();
        assertNotNull(login.findViewById(R.id.etLoginPhone));

        long fid = repo.registerFarmer("Kiran Rao", "9848012345", "Telangana", "Hyderabad", "en");
        session.saveFarmerSession(fid, "9848012345", "en");
        MainActivity dash = Robolectric.buildActivity(MainActivity.class).setup().get();
        TextView greeting = dash.findViewById(R.id.tvGreeting);
        assertTrue(greeting.getText().toString().contains("Kiran Rao"));

        String allText = collectAllText(dash.getWindow().getDecorView()).toLowerCase();
        assertFalse("Dashboard must NOT contain Crop Market Prices", allText.contains("crop market prices"));
        assertFalse("Dashboard must NOT contain Government Schemes", allText.contains("government schemes"));
        assertFalse("Dashboard must NOT contain mandi", allText.contains("mandi"));
    }

    @Test
    public void testAllSecondaryScreensInflateCleanly() {
        long fid = repo.registerFarmer("Meena Nair", "9000011111", "Kerala", "Wayanad", "en");
        session.saveFarmerSession(fid, "9000011111", "en");

        assertNotNull(Robolectric.buildActivity(com.example.ui.DiseaseDetectionActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.WeatherActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.DiseaseAlertsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.MarketplaceActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.FarmFinanceActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.FertilizerCalculatorActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.CultivationGuideActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.IrrigationPlannerActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.RemindersActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.MyCropsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.AiAssistantActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.AdminLoginActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.SplashActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.ProfileActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.SettingsActivity.class).create().get());

        android.content.Intent detailIntent = new android.content.Intent(context, com.example.ui.DiagnosisDetailActivity.class);
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_RAW_LABEL, "Tomato___Late_blight");
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_CROP_NAME, "Tomato");
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_CONDITION_NAME, "Late blight");
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_CONFIDENCE, 0.88f);
        assertNotNull(Robolectric.buildActivity(com.example.ui.DiagnosisDetailActivity.class, detailIntent).create().get());

        // ModelManagementActivity must block unauthorized callers
        com.example.ui.ModelManagementActivity blocked =
                Robolectric.buildActivity(com.example.ui.ModelManagementActivity.class).create().get();
        assertTrue(blocked.isFinishing());

        // Authorized admin can open ModelManagementActivity
        SessionManager.startAdminSession("farmadmin");
        com.example.ui.ModelManagementActivity allowed =
                Robolectric.buildActivity(com.example.ui.ModelManagementActivity.class).create().get();
        assertFalse(allowed.isFinishing());
    }

    @Test
    public void testDiagnosisTranslatorAllFiveLanguages() {
        String[] langs = {"en", "te", "hi", "ta", "kn"};
        String[] samples = {
                "Tomato___healthy",
                "Tomato___Late_blight",
                "Grape___Black_rot",
                "Tomato___Bacterial_spot",
                "Tomato___Tomato_Yellow_Leaf_Curl_Virus",
                "Tomato___Spider_mites Two-spotted_spider_mite"
        };
        for (String lang : langs) {
            for (String raw : samples) {
                String[] parts = DiseaseClassifier.parseRawLabel(raw);
                com.example.data.DiagnosisTranslator.DiagnosisDetails d =
                        com.example.data.DiagnosisTranslator.translate(raw, parts[0], parts[1], 0.82f, lang);
                assertFalse("Summary empty for " + lang + "/" + raw, d.summary.trim().isEmpty());
                assertFalse("Scientific name empty for " + lang + "/" + raw, d.scientificName.trim().isEmpty());
                assertFalse("Symptoms empty for " + lang + "/" + raw, d.symptoms.trim().isEmpty());
                assertFalse("Causes empty for " + lang + "/" + raw, d.causes.trim().isEmpty());
                assertFalse("Organic empty for " + lang + "/" + raw, d.organicTreatment.trim().isEmpty());
                assertFalse("Chemical empty for " + lang + "/" + raw, d.chemicalTreatment.trim().isEmpty());
                assertFalse("Prevention empty for " + lang + "/" + raw, d.prevention.trim().isEmpty());
                assertFalse("Recovery empty for " + lang + "/" + raw, d.recovery.trim().isEmpty());
                assertFalse("Safety warning empty for " + lang + "/" + raw, d.safetyWarning.trim().isEmpty());
                assertFalse("Speech empty for " + lang + "/" + raw, d.toSpeechText(parts[0], parts[1], 0.82f).trim().isEmpty());
            }
            assertNotNull(com.example.data.DiagnosisTranslator.ttsLocaleFor(lang));
        }
        // Scientific name must be preserved identically across languages for Late blight
        String enSci = com.example.data.DiagnosisTranslator.translate("Tomato___Late_blight", "Tomato", "Late blight", 0.91f, "en").scientificName;
        String teSci = com.example.data.DiagnosisTranslator.translate("Tomato___Late_blight", "Tomato", "Late blight", 0.91f, "te").scientificName;
        assertEquals(enSci, teSci);
    }

    @Test
    public void testDynamicTranslatorWeatherAndAiAllFiveLanguages() {
        String[] langs = {"en", "te", "hi", "ta", "kn"};
        com.example.data.WeatherService.describeCode(0, "en");
        for (String lang : langs) {
            String seeds = com.example.data.DynamicTranslator.translateTerm("Seeds", lang);
            assertFalse(seeds.trim().isEmpty());
            if (!"en".equals(lang)) {
                assertFalse("Non-English term must translate: " + lang, "Seeds".equals(seeds));
            }
            com.example.data.DynamicTranslator.TranslationResult free =
                    com.example.data.DynamicTranslator.translateFreeText("Custom farmer plot note #123", lang);
            assertEquals("Custom farmer plot note #123", free.text);
            if (!"en".equals(lang)) {
                assertFalse("Free-form text must honestly flag unavailable", free.translated);
            }

            String weatherDesc = com.example.data.WeatherService.describeCode(63, lang);
            assertFalse(weatherDesc.trim().isEmpty());
            String advisory = com.example.data.WeatherService.buildFarmingAdvisory(null, lang);
            assertFalse(advisory.trim().isEmpty());

            AiRepository ai = new LocalNoticeAiRepository();
            AtomicReference<String> ref = new AtomicReference<>();
            ai.askFarmingAssistant("fertilizer", "Paddy", "Warangal", lang, (reply, isSample) -> {
                assertTrue(isSample);
                ref.set(reply);
            });
            assertNotNull(ref.get());
            assertFalse(ref.get().trim().isEmpty());
        }
    }

    @Test
    public void testDiagnosisDetailSwitchesLanguageWithoutChangingConfidence() {
        long fid = repo.registerFarmer("Lakshmi", "9666655555", "Telangana", "Warangal", "en");
        session.saveFarmerSession(fid, "9666655555", "en");
        android.content.Intent detailIntent = new android.content.Intent(context, com.example.ui.DiagnosisDetailActivity.class);
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_RAW_LABEL, "Tomato___Late_blight");
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_CROP_NAME, "Tomato");
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_CONDITION_NAME, "Late blight");
        detailIntent.putExtra(com.example.ui.DiagnosisDetailActivity.EXTRA_CONFIDENCE, 0.87f);

        com.example.ui.DiagnosisDetailActivity act =
                Robolectric.buildActivity(com.example.ui.DiagnosisDetailActivity.class, detailIntent).setup().get();
        TextView tvConf = act.findViewById(R.id.tvDetailConfidence);
        TextView tvSci = act.findViewById(R.id.tvDetailScientificName);
        TextView tvSymptoms = act.findViewById(R.id.tvDetailSymptoms);
        TextView tvCauses = act.findViewById(R.id.tvDetailCauses);
        TextView tvRecovery = act.findViewById(R.id.tvRecoveryTips);

        assertTrue(tvConf.getText().toString().contains("87"));
        assertTrue(tvSci.getText().toString().contains("Phytophthora"));
        assertFalse(tvSymptoms.getText().toString().isEmpty());
        assertFalse(tvCauses.getText().toString().isEmpty());
        assertFalse(tvRecovery.getText().toString().isEmpty());

        String enHeading = ((TextView) act.findViewById(R.id.tvDetailHeading)).getText().toString();
        com.google.android.material.chip.ChipGroup chips = act.findViewById(R.id.chipGroupTranslateLang);
        chips.check(R.id.chipLangTe);
        String teHeading = ((TextView) act.findViewById(R.id.tvDetailHeading)).getText().toString();

        assertFalse("Heading must switch to Telugu", enHeading.equals(teHeading));
        assertTrue("Confidence must remain exactly 87% after translation", tvConf.getText().toString().contains("87"));
        assertEquals("te", session.getLanguageCode());
    }

    @Test
    @Config(qualifiers = "te")
    public void testTeluguLocaleInflation() {
        long fid = repo.registerFarmer("రామేష్", "9555544444", "Telangana", "Warangal", "te");
        session.saveFarmerSession(fid, "9555544444", "te");
        assertNotNull(Robolectric.buildActivity(MainActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(LoginActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(RegisterActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.WeatherActivity.class).create().get());
    }

    @Test
    @Config(qualifiers = "hi")
    public void testHindiLocaleInflation() {
        long fid = repo.registerFarmer("रमेश", "9444433333", "Uttar Pradesh", "Lucknow", "hi");
        session.saveFarmerSession(fid, "9444433333", "hi");
        assertNotNull(Robolectric.buildActivity(MainActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.FarmFinanceActivity.class).create().get());
    }

    @Test
    @Config(qualifiers = "ta")
    public void testTamilLocaleInflation() {
        long fid = repo.registerFarmer("கார்த்திக்", "9333322222", "Tamil Nadu", "Madurai", "ta");
        session.saveFarmerSession(fid, "9333322222", "ta");
        assertNotNull(Robolectric.buildActivity(MainActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.MarketplaceActivity.class).create().get());
    }

    @Test
    @Config(qualifiers = "kn")
    public void testKannadaLocaleInflation() {
        long fid = repo.registerFarmer("ಪ್ರಿಯಾ", "9222211111", "Karnataka", "Mysuru", "kn");
        session.saveFarmerSession(fid, "9222211111", "kn");
        assertNotNull(Robolectric.buildActivity(MainActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.MyCropsActivity.class).create().get());
    }

    @Test
    public void testProfileEditScanCrudModelInspectAndSettings() {
        long fid = repo.registerFarmer("Arjun", "9888877777", "Telangana", "Warangal", "en");
        assertTrue(repo.updateFarmerProfile(fid, "Arjun Reddy", "Andhra Pradesh", "Guntur", "te"));
        Farmer updated = repo.findFarmerById(fid);
        assertEquals("Arjun Reddy", updated.fullName);
        assertEquals("Guntur", updated.district);
        assertEquals("te", updated.languageCode);

        long cid = repo.addCrop(fid, "Rice", "Sona Masoori", 1.5, "Seedling", "2026-11-01", "");
        repo.updateCrop(cid, fid, "Paddy", "BPT 5204", 3.0, "Vegetative", "2026-11-01", "Healthy");
        assertEquals(3.0, repo.getTotalAreaAcres(fid), 0.01);

        long finId = repo.addFinanceEntry(fid, FinanceEntry.TYPE_EXPENSE, "Seeds", "Seed bag", 1200, "2026-11-02", "");
        repo.updateFinanceEntry(finId, fid, FinanceEntry.TYPE_EXPENSE, "Seeds", "Certified seeds", 1500, "2026-11-02", "");
        assertEquals(1500.0, repo.getFinanceTotalByType(fid, FinanceEntry.TYPE_EXPENSE), 0.01);

        long scanId = repo.saveDiseaseScan(fid, "Tomato___Early_blight", "Tomato", "Early blight", 0.75f, "Top", "Advice", "");
        assertNotNull(repo.findScanById(scanId));
        assertEquals(1, repo.getAllScans().size());
        repo.deleteScan(scanId, fid);
        assertNull(repo.findScanById(scanId));

        long[] modelInfo = DiseaseClassifier.inspectModelAsset(context);
        assertTrue("Model file size must be > 1MB", modelInfo[0] > 1_000_000L);
        assertEquals("Model magic must be valid TFL3", 1L, modelInfo[1]);
        assertEquals(38, DiseaseClassifier.readAllLabels(context).size());

        session.setThemeMode(SessionManager.THEME_DARK);
        assertEquals(SessionManager.THEME_DARK, session.getThemeMode());
        session.setNotificationsEnabled(false);
        assertFalse(session.isNotificationsEnabled());

        com.example.data.WeatherService ws = new com.example.data.WeatherService(context);
        ws.clearCache();
        assertEquals(0, ws.getCachedLocationCount());
    }

    @Test
    @Config(qualifiers = "night")
    public void testDarkModeInflation() {
        long fid = repo.registerFarmer("Priya", "9777766666", "Karnataka", "Mysuru", "kn");
        session.saveFarmerSession(fid, "9777766666", "kn");
        assertNotNull(Robolectric.buildActivity(MainActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.SettingsActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.ProfileActivity.class).create().get());
        assertNotNull(Robolectric.buildActivity(com.example.ui.DiseaseDetectionActivity.class).create().get());
    }

    private String collectAllText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) {
            sb.append(((TextView) v).getText()).append(" ");
        } else if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                sb.append(collectAllText(vg.getChildAt(i)));
            }
        }
        return sb.toString();
    }
}
