package com.example.data;

import java.util.Locale;

/**
 * Provides localized detailed diagnosis explanations in English, Telugu, Hindi,
 * Tamil, and Kannada covering scientific name (preserved accurately), description,
 * symptoms, causes, organic treatment, chemical treatment, prevention, recovery,
 * safety warning, and audio speech text for all PlantVillage classes.
 * NEVER alters the underlying AI model prediction or confidence percentage.
 */
public final class DiagnosisTranslator {

    public static final class DiagnosisDetails {
        public final String languageCode;
        public final String heading;
        public final String scientificName;
        public final String commonName;
        public final String summary;
        public final String symptoms;
        public final String causes;
        public final String organicTreatment;
        public final String chemicalTreatment;
        public final String prevention;
        public final String recovery;
        public final String safetyWarning;
        public final String severityLabel;
        public final boolean healthy;

        public DiagnosisDetails(String languageCode, String heading, String scientificName,
                                String commonName, String summary, String symptoms, String causes,
                                String organicTreatment, String chemicalTreatment,
                                String prevention, String recovery, String safetyWarning,
                                String severityLabel, boolean healthy) {
            this.languageCode = languageCode;
            this.heading = heading;
            this.scientificName = scientificName;
            this.commonName = commonName;
            this.summary = summary;
            this.symptoms = symptoms;
            this.causes = causes;
            this.organicTreatment = organicTreatment;
            this.chemicalTreatment = chemicalTreatment;
            this.prevention = prevention;
            this.recovery = recovery;
            this.safetyWarning = safetyWarning;
            this.severityLabel = severityLabel;
            this.healthy = healthy;
        }

        public String toSpeechText(String cropName, String conditionName, float confidence) {
            int pct = Math.round(confidence * 100f);
            return heading + ". " + pct + "%. "
                    + summary + " " + symptoms + " " + causes + " "
                    + organicTreatment + " " + chemicalTreatment + " "
                    + prevention + " " + recovery + " " + safetyWarning;
        }
    }

    private enum Category {
        HEALTHY,
        FUNGAL_BLIGHT,
        MILDEW_RUST,
        LEAF_SPOT,
        BACTERIAL,
        VIRAL,
        PEST_MITE,
        BLACK_ROT_SCAB,
        GENERAL_STRESS
    }

    private DiagnosisTranslator() {
    }

    public static Locale ttsLocaleFor(String languageCode) {
        String lang = LocaleHelper.normalizeCode(languageCode);
        switch (lang) {
            case "te": return new Locale("te", "IN");
            case "hi": return new Locale("hi", "IN");
            case "ta": return new Locale("ta", "IN");
            case "kn": return new Locale("kn", "IN");
            default: return new Locale("en", "IN");
        }
    }

    public static String scientificNameFor(String rawLabel, String conditionName) {
        String text = ((rawLabel != null ? rawLabel : "") + " " + (conditionName != null ? conditionName : ""))
                .toLowerCase(Locale.ROOT);
        if (text.contains("healthy")) return "— (Healthy tissue)";
        if (text.contains("late_blight") || text.contains("late blight")) return "Phytophthora infestans";
        if (text.contains("early_blight") || text.contains("early blight")) return "Alternaria solani";
        if (text.contains("powdery_mildew") || text.contains("powdery mildew")) return "Erysiphe / Podosphaera spp.";
        if (text.contains("common_rust") || text.contains("common rust")) return "Puccinia sorghi";
        if (text.contains("cedar_apple_rust")) return "Gymnosporangium juniperi-virginianae";
        if (text.contains("bacterial_spot") || text.contains("bacterial spot")) return "Xanthomonas spp.";
        if (text.contains("yellow_leaf_curl")) return "Tomato yellow leaf curl virus (TYLCV)";
        if (text.contains("mosaic_virus")) return "Tobacco mosaic virus (TMV)";
        if (text.contains("haunglongbing") || text.contains("greening")) return "Candidatus Liberibacter asiaticus";
        if (text.contains("spider_mites") || text.contains("spider mite")) return "Tetranychus urticae";
        if (text.contains("apple_scab")) return "Venturia inaequalis";
        if (text.contains("black_rot") && text.contains("grape")) return "Guignardia bidwellii";
        if (text.contains("black_rot")) return "Botryosphaeria obtusa";
        if (text.contains("esca")) return "Phaeomoniella / Phaeoacremonium spp.";
        if (text.contains("leaf_blight") && text.contains("grape")) return "Pseudocercospora vitis";
        if (text.contains("leaf_scorch")) return "Diplocarpon earliana";
        if (text.contains("cercospora") || text.contains("gray_leaf_spot")) return "Cercospora zeae-maydis";
        if (text.contains("northern_leaf_blight")) return "Exserohilum turcicum";
        if (text.contains("leaf_mold")) return "Passalora fulva";
        if (text.contains("septoria")) return "Septoria lycopersici";
        if (text.contains("target_spot")) return "Corynespora cassiicola";
        return "Pathogen confirmation via KVK recommended";
    }

    public static DiagnosisDetails translate(String rawLabel, String cropName,
                                             String conditionName, float confidence,
                                             String languageCode) {
        String lang = LocaleHelper.normalizeCode(languageCode);
        Category cat = classify(rawLabel, conditionName);
        boolean healthy = cat == Category.HEALTHY;
        String sciName = scientificNameFor(rawLabel, conditionName);
        String commonName = localizedCommonName(cat, condOrDefault(conditionName), lang);
        String severity = severityLabel(healthy, confidence, lang);
        String heading = buildHeading(cropOrDefault(cropName), commonName, lang);
        String crop = cropOrDefault(cropName);
        String safety = safetyWarning(healthy, lang);

        switch (lang) {
            case "te":
                return buildTe(cat, crop, commonName, sciName, heading, severity, safety, healthy);
            case "hi":
                return buildHi(cat, crop, commonName, sciName, heading, severity, safety, healthy);
            case "ta":
                return buildTa(cat, crop, commonName, sciName, heading, severity, safety, healthy);
            case "kn":
                return buildKn(cat, crop, commonName, sciName, heading, severity, safety, healthy);
            default:
                return buildEn(cat, crop, commonName, sciName, heading, severity, safety, healthy);
        }
    }

    private static String cropOrDefault(String s) {
        return (s != null && !s.trim().isEmpty()) ? s.trim() : "Crop";
    }

    private static String condOrDefault(String s) {
        return (s != null && !s.trim().isEmpty()) ? s.trim() : "Leaf Condition";
    }

    private static Category classify(String rawLabel, String conditionName) {
        String text = ((rawLabel != null ? rawLabel : "") + " " + (conditionName != null ? conditionName : ""))
                .toLowerCase(Locale.ROOT);
        if (text.contains("healthy")) return Category.HEALTHY;
        if (text.contains("mosaic") || text.contains("curl") || text.contains("virus") || text.contains("greening")) {
            return Category.VIRAL;
        }
        if (text.contains("bacterial")) return Category.BACTERIAL;
        if (text.contains("mite")) return Category.PEST_MITE;
        if (text.contains("mildew") || text.contains("rust")) return Category.MILDEW_RUST;
        if (text.contains("blight") || text.contains("scorch")) return Category.FUNGAL_BLIGHT;
        if (text.contains("black rot") || text.contains("scab") || text.contains("measles") || text.contains("esca")) {
            return Category.BLACK_ROT_SCAB;
        }
        if (text.contains("spot") || text.contains("mold")) return Category.LEAF_SPOT;
        return Category.GENERAL_STRESS;
    }

    private static String localizedCommonName(Category cat, String fallback, String lang) {
        switch (cat) {
            case HEALTHY: return pick(lang, fallback, "ఆరోగ్యకరమైన ఆకు", "स्वस्थ पत्ती", "ஆரோக்கியமான இலை", "ಆರೋಗ್ಯಕರ ಎಲೆ");
            case FUNGAL_BLIGHT: return pick(lang, fallback, "ఫంగల్ బ్లైట్ / ఆకు ఎండు తెగులు", "फफूंद झुलसा रोग", "பூஞ்சை கருகல் நோய்", "ಶಿಲೀಂಧ್ರ ಅಂಗಮಾರಿ ರೋಗ");
            case MILDEW_RUST: return pick(lang, fallback, "బూజు / తుప్పు తెగులు", "चूर्णिल फफूंदी / रतुआ", "சாம்பல் / துரு நோய்", "ಬೂದಿ / ತುಕ್ಕು ರೋಗ");
            case BACTERIAL: return pick(lang, fallback, "బ్యాక్టీరియా మచ్చ తెగులు", "जीवाणु धब्बा रोग", "பாக்டீரியா புள்ளி நோய்", "ಬ್ಯಾಕ್ಟೀರಿಯಾ ಚುಕ್ಕೆ ರೋಗ");
            case VIRAL: return pick(lang, fallback, "వైరస్ తెగులు", "वायरस रोग", "வைரஸ் நோய்", "ವೈರಸ್ ರೋಗ");
            case PEST_MITE: return pick(lang, fallback, "నల్లి / మైట్స్ దాడి", "माइट्स / लाल मकड़ी प्रकोप", "சிலந்திப் பேன் தாக்குதல்", "ನುಸಿ / ಮೈಟ್ಸ್ ದಾಳಿ");
            case BLACK_ROT_SCAB: return pick(lang, fallback, "నల్ల కుళ్ళు / స్కాబ్ తెగులు", "ब्लैक रॉट / स्कैब रोग", "கருப்பு அழுகல் / ஸ்கேಬ್ நோய்", "ಕಪ್ಪು ಕೊಳೆ / ಸ್ಕ್ಯಾಬ್ ರೋಗ");
            default: return pick(lang, fallback, "ఆకు మచ్చ తెగులు", "पत्ती धब्बा रोग", "இலைப்புள்ளி நோய்", "ಎಲೆ ಚುಕ್ಕೆ ರೋಗ");
        }
    }

    private static String severityLabel(boolean healthy, float confidence, String lang) {
        int level = healthy ? 0 : (confidence >= 0.78f ? 3 : (confidence >= 0.50f ? 2 : 1));
        switch (lang) {
            case "te":
                return level == 0 ? "ఆరోగ్యకరమైనది" : level == 3 ? "అధిక నమ్మకం — తక్షణ చర్య" : level == 2 ? "మధ్యస్థ తీవ్రత" : "తక్కువ నమ్మకం — మళ్ళీ స్కాన్ చేయండి";
            case "hi":
                return level == 0 ? "स्वस्थ पत्ती" : level == 3 ? "उच्च विश्वास — तुरंत कार्रवाई" : level == 2 ? "मध्यम गंभीरता" : "कम विश्वास — दोबारा स्कैन करें";
            case "ta":
                return level == 0 ? "ஆரோக்கியமானது" : level == 3 ? "அதிக நம்பிக்கை — உடனடி நடவடிக்கை" : level == 2 ? "மிதமான தீவிரம்" : "குறைந்த நம்பிக்கை — மீண்டும் ஸ்கேன் செய்க";
            case "kn":
                return level == 0 ? "ಆರೋಗ್ಯಕರ ಎಲೆ" : level == 3 ? "ಹೆಚ್ಚಿನ ವಿಶ್ವಾಸ — ತಕ್ಷಣ ಕ್ರಮ" : level == 2 ? "ಮಧ್ಯಮ ತೀವ್ರತೆ" : "ಕಡಿಮೆ ವಿಶ್ವಾಸ — ಮತ್ತೊಮ್ಮೆ ಸ್ಕ್ಯಾನ್ ಮಾಡಿ";
            default:
                return level == 0 ? "Healthy Leaf" : level == 3 ? "High Confidence — Act Soon" : level == 2 ? "Moderate Confidence" : "Low Confidence — Rescan";
        }
    }

    private static String safetyWarning(boolean healthy, String lang) {
        if (healthy) {
            return pick(lang,
                    "No chemical spray required. Avoid unnecessary pesticide application.",
                    "రసాయన పిచికారీ అవసరం లేదు. అనవసర పురుగుమందులు వాడవద్దు.",
                    "रासायनिक छिड़काव आवश्यक नहीं है। अनावश्यक कीटनाशक से बचें।",
                    "ரசாயன மருந்து தேவையில்லை. தேவையற்ற மருந்துகளைத் தவிர்க்கவும்.",
                    "ರಾಸಾಯನಿಕ ಸಿಂಪಡಣೆ ಅಗತ್ಯವಿಲ್ಲ. ಅನಗತ್ಯ ಕೀಟನಾಶಕ ಬಳಸಬೇಡಿ.");
        }
        return pick(lang,
                "Safety: Wear gloves, mask, and full sleeves. Follow label dose, spray in calm morning/evening air, avoid rain/bees, and obey pre-harvest interval.",
                "భద్రత: గ్లౌజులు, మాస్క్, పూర్తి చేతుల చొక్కా ధరించండి. లేబుల్ మోతాదు పాటించండి. గాలి/వర్షంలో పిచికారీ చేయవద్దు.",
                "सुरक्षा: दस्ताने, मास्क और पूरी बांह के कपड़े पहनें। लेबल खुराक का पालन करें, तेज हवा/बारिश में स्प्रे न करें।",
                "பாதுகாப்பு: கையுறை, முகமூடி அணியவும். லேபிள் அளவைப் பின்பற்றி அமைதியான காற்றில் தெளிக்கவும்.",
                "ಸುರಕ್ಷತೆ: ಕೈಗವಸು, ಮಾಸ್ಕ್ ಧರಿಸಿ. ಲೇಬಲ್ ಪ್ರಮಾಣ ಅನುಸರಿಸಿ ಮತ್ತು ಗಾಳಿ/ಮಳೆಯಲ್ಲಿ ಸಿಂಪಡಿಸಬೇಡಿ.");
    }

    private static String buildHeading(String crop, String common, String lang) {
        switch (lang) {
            case "te": return crop + " — " + common;
            case "hi": return crop + " — " + common;
            case "ta": return crop + " — " + common;
            case "kn": return crop + " — " + common;
            default: return crop + " — " + common;
        }
    }

    private static DiagnosisDetails buildEn(Category cat, String crop, String common, String sci,
                                            String heading, String sev, String safety, boolean healthy) {
        switch (cat) {
            case HEALTHY:
                return new DiagnosisDetails("en", heading, sci, common,
                        "The analyzed " + crop + " leaf shows healthy green tissue with no strong disease pattern detected.",
                        "Uniform green leaf color, firm margins, no necrotic lesions or powdery coating.",
                        "Balanced moisture, nutrition, and low pathogen pressure.",
                        "Continue vermicompost/FYM and monthly neem cake soil enrichment. Apply Trichoderma viride as preventive soil drench.",
                        "No chemical treatment needed for a healthy crop.",
                        "Scout leaves weekly, water at the base, and keep balanced NPK nutrition.",
                        "Maintain current irrigation and nutrition plan; re-scan if spots appear.",
                        safety, sev, true);
            case FUNGAL_BLIGHT:
                return new DiagnosisDetails("en", heading, sci, common,
                        "Fungal blight detected on " + crop + ". Humid conditions speed up lesion growth across nearby leaves.",
                        "Brown/black water-soaked spots with yellow halos that merge and dry out leaf edges.",
                        "Fungal spores thriving in warm humidity, prolonged leaf wetness, and poor airflow.",
                        "Remove blighted leaves outside the field. Spray neem oil (3 ml/L) or Pseudomonas/Trichoderma (5 g/L) in evening.",
                        "Spray Mancozeb 75% WP (2 g/L), Chlorothalonil (2 g/L), or Azoxystrobin (1 ml/L) per label.",
                        "Avoid overhead irrigation, increase spacing, and rotate away from host crops.",
                        "New leaves emerging clean after 7–10 days indicate control. Repeat bio-spray after rain.",
                        safety, sev, false);
            case MILDEW_RUST:
                return new DiagnosisDetails("en", heading, sci, common,
                        "Airborne fungal infection (" + common + ") detected on " + crop + ".",
                        "White powdery patches or orange/brown rust pustules on upper or lower leaf surfaces.",
                        "Cool humid nights followed by warm dry days and dense canopy shade.",
                        "Spray neem oil (3 ml/L) or diluted sour buttermilk (100 ml/L) every 7 days.",
                        "Use Wettable Sulphur 80% WP (2.5 g/L) for mildew or Hexaconazole (1 ml/L) for rust.",
                        "Prune dense leaves for airflow and avoid excess nitrogen top-dressing.",
                        "Existing scars remain; inspect new shoots for stopping of powder/pustules.",
                        safety, sev, false);
            case BACTERIAL:
                return new DiagnosisDetails("en", heading, sci, common,
                        "Bacterial infection detected on " + crop + ". Spreads rapidly via rain splash and wet tools.",
                        "Small dark angular spots, often water-soaked with faint yellow margins.",
                        "Pathogenic bacteria entering through stomata, insect wounds, or pruning cuts.",
                        "Prune affected shoots with disinfected blades; spray Pseudomonas fluorescens (5 g/L).",
                        "Apply Copper Oxychloride 50% WP (2.5–3 g/L) per local agriculture guidelines.",
                        "Avoid working in wet fields; use certified disease-free seeds and drip watering.",
                        "Monitor emerging foliage over 10–14 days and isolate heavily infected plants.",
                        safety, sev, false);
            case VIRAL:
                return new DiagnosisDetails("en", heading, sci, common,
                        "Viral infection pattern detected on " + crop + ". Transmitted primarily by insect vectors.",
                        "Yellow/green mosaic mottling, upward leaf curling, crinkled texture, or stunted shoots.",
                        "Viruses spread by whiteflies, aphids, or thrips feeding across plants.",
                        "Rogue severely infected plants, install 15–20 yellow/blue sticky traps per acre, spray neem oil (3 ml/L).",
                        "Chemicals cannot cure viruses inside plants. Target vectors only above threshold per label.",
                        "Plant virus-tolerant hybrids, keep bunds weed-free, raise seedlings under insect-proof nets.",
                        "Protected new plants recover vigor once vector numbers drop.",
                        safety, sev, false);
            case PEST_MITE:
                return new DiagnosisDetails("en", heading, sci, common,
                        "Mite infestation detected on " + crop + ". Rapid buildup occurs in dry, dusty weather.",
                        "Fine pale stippling, bronzed/curled leaves, and delicate webbing underneath.",
                        "Dry heat and dusty winds suppressing natural predatory mites.",
                        "Wash leaf undersides gently with water and spray neem oil (3 ml/L) thoroughly underneath.",
                        "For severe outbreaks, use Spiromesifen or Abamectin per approved label dose.",
                        "Avoid broad-spectrum pyrethroids and maintain steady soil moisture.",
                        "Green new flush within 7–10 days confirms mite population drop.",
                        safety, sev, false);
            default:
                return new DiagnosisDetails("en", heading, sci, common,
                        "Leaf spotting / fungal disorder detected on " + crop + ".",
                        "Scattered dark, gray, or tan spots reducing healthy green leaf area.",
                        "Wet foliage, splashing soil spores, and crowded plant canopy.",
                        "Pick off heavily spotted leaves; spray neem oil (3 ml/L) or Trichoderma (5 g/L) in evening.",
                        "If spreading, apply Mancozeb 75% WP (2 g/L) or Copper Oxychloride (2.5 g/L) per label.",
                        "Keep field hygiene, proper spacing, and consult your district KVK for confirmation.",
                        "Check new leaves weekly; dry weather + airflow slows further spread.",
                        safety, sev, false);
        }
    }

    private static DiagnosisDetails buildTe(Category cat, String crop, String common, String sci,
                                            String heading, String sev, String safety, boolean healthy) {
        if (healthy) {
            return new DiagnosisDetails("te", heading, sci, common,
                    crop + " ఆకు ఆరోగ్యంగా ఉంది. ఆన్-డివైస్ LiteRT మోడల్ ప్రకారం ఎటువంటి ప్రధాన వ్యాధి లక్షణాలు లేవు.",
                    "సమానమైన ఆకుపచ్చ రంగు, మచ్చలు లేదా బూజు లేకపోవడం.",
                    "సరైన తేమ, పోషకాలు మరియు తక్కువ రోగ ఒత్తిడి.",
                    "వర్మీకంపోస్ట్/పశువుల ఎరువు మరియు నెలకు ఒకసారి వేప పిండి వాడండి. ట్రైకోడెర్మా విరిడే నేలలో వేయండి.",
                    "ఆరోగ్యకరమైన పంటకు రసాయన మందులు అవసరం లేదు.",
                    "వారంకొకసారి ఆకుల కింది భాగాన్ని పరిశీలించి సమతుల్య NPK ఇవ్వండి.",
                    "ప్రస్తుత నీటిపారుదల, ఎరువుల ప్రణాళిక కొనసాగించండి.",
                    safety, sev, true);
        }
        return new DiagnosisDetails("te", heading, sci, common,
                crop + " పై " + common + " లక్షణాలు గుర్తించబడ్డాయి. తేమ మరియు గాలి లేని పరిస్థితుల్లో ఇది వేగంగా వ్యాపిస్తుంది.",
                cat == Category.VIRAL ? "ఆకులు పసుపు రంగులోకి మారడం, ముడుచుకోవడం మరియు మొక్క పెరుగుదల తగ్గడం."
                        : cat == Category.PEST_MITE ? "ఆకులపై చిన్న మచ్చలు, కంచు రంగు మరియు ఆకుల కింద సన్నని గూడు."
                        : "ఆకులపై గోధుమ/నలుపు/బూడిద రంగు మచ్చలు లేదా పొడి పొర కనిపించడం.",
                cat == Category.VIRAL ? "తెల్లదోమ, పేనుబంక, తామర పురుగుల ద్వారా వైరస్ వ్యాప్తి."
                        : cat == Category.BACTERIAL ? "వర్షపు చినుకులు, గాయాలు మరియు తడి పనిముట్ల ద్వారా బ్యాక్టీరియా వ్యాప్తి."
                        : "అధిక తేమ, తడి ఆకులు మరియు దట్టమైన పంట వల్ల వ్యాధి బీజాంశాలు పెరుగుతాయి.",
                cat == Category.VIRAL ? "తీవ్రంగా సోకిన మొక్కలను పీకి నాశనం చేయండి. ఎకరాకు 15–20 జిగురు అట్టలు పెట్టి వేప నూనె (3 మి.లీ./లీ.) పిచికారీ చేయండి."
                        : "సోకిన ఆకులను తొలగించండి. సాయంత్రం వేప నూనె (3 మి.లీ./లీ.) లేదా సూడోమోనాస్/ట్రైకోడెర్మా (5 గ్రా./లీ.) పిచికారీ చేయండి.",
                cat == Category.VIRAL ? "వైరస్‌ను రసాయనాలు నయం చేయవు. రసం పీల్చే పురుగులు ఎక్కువైతేనే సిఫారసు చేసిన మందును లేబుల్ ప్రకారం వాడండి."
                        : cat == Category.BACTERIAL ? "కాపర్ ఆక్సిక్లోరైడ్ 50% WP (2.5–3 గ్రా./లీ.) వ్యవసాయ నిపుణుల సూచన ప్రకారం వాడండి."
                        : cat == Category.MILDEW_RUST ? "సల్ఫర్ 80% WP (2.5 గ్రా./లీ.) లేదా హెక్సాకొనజోల్ (1 మి.లీ./లీ.) లేబుల్ ప్రకారం వాడండి."
                        : "మాంకోజెబ్ 75% WP (2 గ్రా./లీ.) లేదా క్లోరోథలోనిల్ (2 గ్రా./లీ.) లేబుల్ ప్రకారం వాడండి.",
                "డ్రిప్ నీటిపారుదల వాడండి, మొక్కల మధ్య గాలి తగిలేలా దూరం ఉంచండి మరియు పంట మార్పిడి చేయండి.",
                "7–14 రోజులలో కొత్త ఆకులు ఆరోగ్యంగా వస్తే నియంత్రణ విజయవంతమైనట్లు. తీవ్రమైతే జిల్లా KVK ని సంప్రదించండి.",
                safety, sev, false);
    }

    private static DiagnosisDetails buildHi(Category cat, String crop, String common, String sci,
                                            String heading, String sev, String safety, boolean healthy) {
        if (healthy) {
            return new DiagnosisDetails("hi", heading, sci, common,
                    crop + " की पत्ती स्वस्थ है। ऑन-डिवाइस LiteRT मॉडल को कोई गंभीर रोग पैटर्न नहीं मिला।",
                    "समान हरा रंग, कोई धब्बे, फफूंदी या कीट क्षति नहीं।",
                    "संतुलित नमी, पोषण और कम रोग दबाव।",
                    "वर्मीकम्पोस्ट/गोबर की खाद और महीने में एक बार नीम खली डालें। ट्राइकोडर्मा का उपयोग करें।",
                    "स्वस्थ फसल में रासायनिक छिड़काव आवश्यक नहीं है।",
                    "सप्ताह में एक बार पत्तियों के निचले हिस्से की जांच करें और संतुलित NPK दें।",
                    "वर्तमान सिंचाई व पोषण जारी रखें; नए धब्बे दिखने पर पुनः स्कैन करें।",
                    safety, sev, true);
        }
        return new DiagnosisDetails("hi", heading, sci, common,
                crop + " पर " + common + " के लक्षण पाए गए हैं। नमी और कम हवा के प्रवाह से संक्रमण तेजी से फैलता है।",
                cat == Category.VIRAL ? "पत्तियों का पीला पड़ना, मुड़ना, सिकुड़ना और पौधे की बढ़वार रुकना।"
                        : cat == Category.PEST_MITE ? "पत्तियों पर बारीक पीले बिंदु और निचली सतह पर जाला।"
                        : "पत्तियों पर भूरे, काले या सफ़ेद चूर्णिल धब्बे और किनारे सूखना।",
                cat == Category.VIRAL ? "सफेद मक्खी, माहू और थ्रिप्स जैसे रस चूसने वाले कीटों से फैलाव।"
                        : cat == Category.BACTERIAL ? "बारिश की छींटों, घावों और गीले औजारों से जीवाणु फैलाव।"
                        : "उच्च नमी, गीली पत्तियां और घने पौधों में फफूंद बीजाणुओं का तेजी से विकास।",
                cat == Category.VIRAL ? "संक्रमित पौधे उखाड़कर नष्ट करें। प्रति एकड़ 15–20 स्टिकी ट्रैप लगाएं और नीम तेल (3 मि.ली./ली.) छिड़कें।"
                        : "प्रभावित पत्तियां हटाएं। शाम को नीम तेल (3 मि.ली./ली.) या ट्राइकोडर्मा/स्यूडोमोनास (5 ग्रा./ली.) छिड़कें।",
                cat == Category.VIRAL ? "रासायनिक दवा वायरस को ठीक नहीं करती। केवल कीट संख्या अधिक होने पर लेबल अनुसार नियंत्रण करें।"
                        : cat == Category.BACTERIAL ? "कॉपर ऑक्सीक्लोराइड 50% WP (2.5–3 ग्रा./ली.) सुरक्षा गियर पहनकर उपयोग करें।"
                        : cat == Category.MILDEW_RUST ? "सल्फर 80% WP (2.5 ग्रा./ली.) या हेक्साकोनाजोल (1 मि.ली./ली.) लेबल अनुसार डालें।"
                        : "मैंकोजेब 75% WP (2 ग्रा./ली.) या क्लोरोथालोनिल (2 ग्रा./ली.) लेबल अनुसार छिड़कें।",
                "ड्रिप सिंचाई अपनाएं, पौधों के बीच हवा का प्रवाह रखें और फसल चक्र अपनाएं।",
                "7–14 दिनों में नई पत्तियां साफ़ आने पर नियंत्रण सफल माना जाता है। गंभीर स्थिति में KVK से संपर्क करें।",
                safety, sev, false);
    }

    private static DiagnosisDetails buildTa(Category cat, String crop, String common, String sci,
                                            String heading, String sev, String safety, boolean healthy) {
        if (healthy) {
            return new DiagnosisDetails("ta", heading, sci, common,
                    crop + " இலை ஆரோக்கியமாக உள்ளது. ஆன்-டிவைஸ் LiteRT மாதிரியில் எந்த நோயும் கண்டறியப்படவில்லை.",
                    "சீரான பச்சை நிறம், புள்ளிகள் அல்லது பூஞ்சை இல்லை.",
                    "சமச்சீர் ஈரப்பதம், ஊட்டச்சத்து மற்றும் குறைந்த நோய் அழுத்தம்.",
                    "மண்புழு உரம்/தொழு உரம் மற்றும் வேப்பம் பிண்ணாக்கு இடவும். டிரைக்கோடெர்மா பயன்படுத்தவும்.",
                    "ஆரோக்கியமான பயிருக்கு ரசாயன மருந்து தேவையில்லை.",
                    "வாரம் ஒருமுறை இலை அடிப்பகுதியை ஆய்வு செய்து சமச்சீர் NPK வழங்கவும்.",
                    "தற்போதைய பாசனம் மற்றும் உரத் திட்டத்தைத் தொடரவும்.",
                    safety, sev, true);
        }
        return new DiagnosisDetails("ta", heading, sci, common,
                crop + " பயிரில் " + common + " அறிகுறிகள் கண்டறியப்பட்டுள்ளன. அதிக ஈரப்பதம் நோயை வேகமாக பரப்பும்.",
                cat == Category.VIRAL ? "இலைகள் மஞ்சளாக மாறுதல், சுருளுதல் மற்றும் வளர்ச்சி குறைதல்."
                        : cat == Category.PEST_MITE ? "இலைகளில் சிறிய புள்ளிகள் மற்றும் அடிப்பகுதியில் சிலந்தி வலை."
                        : "இலைகளில் பழுப்பு, கருப்பு அல்லது வெள்ளை பூஞ்சைப் புள்ளிகள்.",
                cat == Category.VIRAL ? "வெள்ளை ஈ, அசுவினி மற்றும் இலைப்பேன்கள் மூலம் வைரஸ் பரவுகிறது."
                        : cat == Category.BACTERIAL ? "மழைத் துளிகள் மற்றும் காயங்கள் மூலம் பாக்டீரியா பரவுகிறது."
                        : "அதிக ஈரப்பதம், ஈர இலைகள் மற்றும் நெருக்கமான நடவு.",
                cat == Category.VIRAL ? "பாதிக்கப்பட்ட செடிகளை அகற்றி ஏக்கருக்கு 15–20 ஒட்டும் பொறிகள் வைத்து வேப்ப எண்ணெய் (3 மி.லி./லி.) தெளிக்கவும்."
                        : "நோயுற்ற இலைகளை நீக்கி மாலையில் வேப்ப எண்ணெய் (3 மி.லி./லி.) அல்லது சூடோமோனாஸ் (5 கி./லி.) தெளிக்கவும்.",
                cat == Category.VIRAL ? "வைரஸை ரசாயன மருந்து குணப்படுத்தாது. பரப்பும் பூச்சிகள் அதிகமானால் மட்டுமே லேபிள் அளவில் மருந்து தெளிக்கவும்."
                        : cat == Category.BACTERIAL ? "காப்பர் ஆக்ஸிகுளோரைடு (2.5–3 கி./லி.) பாதுகாப்பு உபகரணங்களுடன் தெளிக்கவும்."
                        : cat == Category.MILDEW_RUST ? "சல்பர் 80% WP (2.5 கி./லி.) அல்லது ஹெக்ஸாகொனசோல் (1 மி.லி./லி.) பயன்படுத்தவும்."
                        : "மேன்கோசெப் 75% WP (2 கி./லி.) அல்லது குளோரோதலோனில் (2 கி./லி.) லேபிள் அளவில் தெளிக்கவும்.",
                "சொட்டு நீர் பாசனம், காற்றோட்ட இடைவெளி மற்றும் பயிர் சுழற்சியைப் பின்பற்றவும்.",
                "7–14 நாட்களில் புதிய இலைகள் ஆரோக்கியமாக வந்தால் கட்டுப்பாடு உறுதி. தீவிர நிலையில் KVK அணுகவும்.",
                safety, sev, false);
    }

    private static DiagnosisDetails buildKn(Category cat, String crop, String common, String sci,
                                            String heading, String sev, String safety, boolean healthy) {
        if (healthy) {
            return new DiagnosisDetails("kn", heading, sci, common,
                    crop + " ಎಲೆ ಆರೋಗ್ಯಕರವಾಗಿದೆ. ಆನ್-ಡಿವೈಸ್ LiteRT ಮಾದರಿಯಲ್ಲಿ ಯಾವುದೇ ಪ್ರಮುಖ ರೋಗ ಕಂಡುಬಂದಿಲ್ಲ.",
                    "ಸಮಾನ ಹಸಿರು ಬಣ್ಣ, ಚುಕ್ಕೆ ಅಥವಾ ಬೂದಿ ಇಲ್ಲ.",
                    "ಸಮತೋಲಿತ ತೇವಾಂಶ, ಪೋಷಣೆ ಮತ್ತು ಕಡಿಮೆ ರೋಗದ ಒತ್ತಡ.",
                    "ಎರೆಹುಳು ಗೊಬ್ಬರ/ಕೊಟ್ಟಿಗೆ ಗೊಬ್ಬರ ಮತ್ತು ಬೇವಿನ ಹಿಂಡಿ ಹಾಕಿ. ಟ್ರೈಕೋಡರ್ಮಾ ಬಳಸಿ.",
                    "ಆರೋಗ್ಯಕರ ಬೆಳೆಗೆ ರಾಸಾಯನಿಕ ಸಿಂಪಡಣೆ ಅಗತ್ಯವಿಲ್ಲ.",
                    "ವಾರಕ್ಕೊಮ್ಮೆ ಎಲೆಯ ಕೆಳಭಾಗವನ್ನು ಪರಿಶೀಲಿಸಿ ಸಮತೋಲಿತ NPK ನೀಡಿ.",
                    "ಪ್ರಸ್ತುತ ನೀರಾವರಿ ಮತ್ತು ಪೋಷಣಾ ಕ್ರಮವನ್ನು ಮುಂದುವರಿಸಿ.",
                    safety, sev, true);
        }
        return new DiagnosisDetails("kn", heading, sci, common,
                crop + " ಬೆಳೆಯಲ್ಲಿ " + common + " ಲಕ್ಷಣಗಳು ಪತ್ತೆಯಾಗಿವೆ. ಹೆಚ್ಚಿನ ತೇವಾಂಶದಿಂದ ರೋಗ ವೇಗವಾಗಿ ಹರಡುತ್ತದೆ.",
                cat == Category.VIRAL ? "ಎಲೆಗಳು ಹಳದಿಯಾಗುವುದು, ಸುರುಳಿಯಾಗುವುದು ಮತ್ತು ಬೆಳವಣಿಗೆ ಕುಂಠಿತವಾಗುವುದು."
                        : cat == Category.PEST_MITE ? "ಎಲೆಗಳಲ್ಲಿ ಸಣ್ಣ ಚುಕ್ಕೆಗಳು ಮತ್ತು ಕೆಳಭಾಗದಲ್ಲಿ ಜೇಡರಬಲೆ."
                        : "ಎಲೆಗಳ ಮೇಲೆ ಕಂದು, ಕಪ್ಪು ಅಥವಾ ಬಿಳಿ ಬೂದಿ ಚುಕ್ಕೆಗಳು.",
                cat == Category.VIRAL ? "ಬಿಳಿ ನೊಣ, ಹೇನು ಮತ್ತು ಥ್ರಿಪ್ಸ್ ಮೂಲಕ ವೈರಸ್ ಹರಡುತ್ತದೆ."
                        : cat == Category.BACTERIAL ? "ಮಳೆ ಹನಿಗಳು ಮತ್ತು ಗಾಯಗಳಿಂದ ಬ್ಯಾಕ್ಟೀರಿಯಾ ಹರಡುತ್ತದೆ."
                        : "ಹೆಚ್ಚಿನ ತೇವಾಂಶ, ಒದ್ದೆ ಎಲೆಗಳು ಮತ್ತು ದಟ್ಟವಾದ ಗಿಡಗಳು.",
                cat == Category.VIRAL ? "ಸೋಂಕಿತ ಸಸಿಗಳನ್ನು ಕಿತ್ತು ನಾಶಪಡಿಸಿ. ಎಕರೆಗೆ 15–20 ಅಂಟು ಬಲೆಗಳನ್ನು ಇರಿಸಿ ಬೇವಿನ ಎಣ್ಣೆ (3 ಮಿ.ಲೀ./ಲೀ.) ಸಿಂಪಡಿಸಿ."
                        : "ರೋಗಪೀಡಿತ ಎಲೆಗಳನ್ನು ತೆಗೆದು ಸಂಜೆ ಬೇವಿನ ಎಣ್ಣೆ (3 ಮಿ.ಲೀ./ಲೀ.) ಅಥವಾ ಸೂಡೋಮೋನಾಸ್ (5 ಗ್ರಾಂ./ಲೀ.) ಸಿಂಪಡಿಸಿ.",
                cat == Category.VIRAL ? "ರಾಸಾಯನಿಕಗಳು ವೈರಸ್ ಗುಣಪಡಿಸುವುದಿಲ್ಲ. ಕೀಟ ಸಂಖ್ಯೆ ಹೆಚ್ಚಿದ್ದರೆ ಮಾತ್ರ ಲೇಬಲ್ ಪ್ರಮಾಣದಲ್ಲಿ ನಿಯಂತ್ರಣ ಮಾಡಿ."
                        : cat == Category.BACTERIAL ? "ಕಾಪರ್ ಆಕ್ಸಿಕ್ಲೋರೈಡ್ (2.5–3 ಗ್ರಾಂ./ಲೀ.) ಸುರಕ್ಷತಾ ಸಾಧನಗಳೊಂದಿಗೆ ಬಳಸಿ."
                        : cat == Category.MILDEW_RUST ? "ಸಲ್ಫರ್ 80% WP (2.5 ಗ್ರಾಂ./ಲೀ.) ಅಥವಾ ಹೆಕ್ಸಾಕೋನಜೋಲ್ (1 ಮಿ.ಲೀ./ಲೀ.) ಬಳಸಿ."
                        : "ಮ್ಯಾಂಕೋಜೆಬ್ 75% WP (2 ಗ್ರಾಂ./ಲೀ.) ಅಥವಾ ಕ್ಲೋರೋಥಲೋನಿಲ್ (2 ಗ್ರಾಂ./ಲೀ.) ಲೇಬಲ್ ಪ್ರಕಾರ ಸಿಂಪಡಿಸಿ.",
                "ಹನಿ ನೀರಾವರಿ, ಗಾಳಿಯಾಡುವ ಅಂತರ ಮತ್ತು ಬೆಳೆ ಪರಿವರ್ತನೆ ಅನುಸರಿಸಿ.",
                "7–14 ದಿನಗಳಲ್ಲಿ ಹೊಸ ಎಲೆಗಳು ಸ್ವಚ್ಛವಾಗಿ ಬಂದರೆ ನಿಯಂತ್ರಣ ಯಶಸ್ವಿ. ತೀವ್ರವಾಗಿದ್ದರೆ ಜಿಲ್ಲಾ KVK ಸಂಪರ್ಕಿಸಿ.",
                safety, sev, false);
    }

    private static String pick(String lang, String en, String te, String hi, String ta, String kn) {
        switch (lang) {
            case "te": return te;
            case "hi": return hi;
            case "ta": return ta;
            case "kn": return kn;
            default: return en;
        }
    }
}
