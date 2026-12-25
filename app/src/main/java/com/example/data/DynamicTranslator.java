package com.example.data;

import java.util.Locale;

/**
 * Provides reviewed offline agriculture translations for dynamic/database values
 * (categories, statuses, severities, growth stages, soil types, units) across
 * EN/TE/HI/TA/KN while preserving technical identifiers and scientific names.
 * For arbitrary free-form user-authored text without a configured cloud backend,
 * it preserves the original text and reports unavailable=true (never fabricating).
 */
public final class DynamicTranslator {

    public static final class TranslationResult {
        public final String text;
        public final boolean translated;

        public TranslationResult(String text, boolean translated) {
            this.text = text;
            this.translated = translated;
        }
    }

    private DynamicTranslator() {
    }

    public static String translateTerm(String englishTerm, String languageCode) {
        if (englishTerm == null) return "";
        String lang = LocaleHelper.normalizeCode(languageCode);
        String key = englishTerm.trim().toLowerCase(Locale.ROOT);
        if (lang.equals("en")) return englishTerm;

        // Statuses & severities
        switch (key) {
            case "active":
                return pick(lang, "సక్రియం", "सक्रिय", "செயலில்", "ಸಕ್ರಿಯ");
            case "resolved":
                return pick(lang, "పరిష్కరించబడింది", "हल किया गया", "தீர்க்கப்பட்டது", "ಪರಿಹರಿಸಲಾಗಿದೆ");
            case "sold":
                return pick(lang, "అమ్ముడైంది", "बिक गया", "விற்கப்பட்டது", "ಮಾರಾಟವಾಗಿದೆ");
            case "high":
                return pick(lang, "అధికం", "उच्च", "அதிகம்", "ಹೆಚ್ಚು");
            case "moderate":
            case "medium":
                return pick(lang, "మధ్యస్థం", "मध्यम", "மிதமானது", "ಮಧ್ಯಮ");
            case "low":
                return pick(lang, "తక్కువ", "कम", "குறைவு", "ಕಡಿಮೆ");

            // Marketplace categories
            case "all":
                return pick(lang, "అన్నీ", "सभी", "அனைத்தும்", "ಎಲ್ಲಾ");
            case "seeds":
                return pick(lang, "విత్తనాలు", "बीज", "விதைகள்", "ಬೀಜಗಳು");
            case "tools":
                return pick(lang, "పరికరాలు", "उपकरण", "கருவிகள்", "ಉಪಕರಣಗಳು");
            case "inputs":
                return pick(lang, "ఎరువులు/మందులు", "कृषि इनपुट", "உள்ளீடுகள்", "ಕೃಷಿ ಪರಿಕರಗಳು");
            case "direct produce":
                return pick(lang, "నేరుగా పంట", "सीधी उपज", "நேரடி விளைபொருள்", "ನೇರ ಬೆಳೆ");

            // Finance types & categories
            case "income":
                return pick(lang, "ఆదాయం", "आय", "வருமானம்", "ಆದಾಯ");
            case "expense":
                return pick(lang, "ఖర్చు", "खर्च", "செலவு", "ವೆಚ್ಚ");
            case "fertilizer":
                return pick(lang, "ఎరువు", "उर्वरक", "உரம்", "ಗೊಬ್ಬರ");
            case "labor":
                return pick(lang, "కూలీ", "मजदूरी", "கூலி", "ಕೂಲಿ");
            case "irrigation":
                return pick(lang, "నీటిపారుదల", "सिंचाई", "பாசனம்", "ನೀರಾವರಿ");
            case "pest spray":
                return pick(lang, "మందు పిచికారీ", "कीट छिड़काव", "பூச்சி மருந்து", "ಕೀಟನಾಶಕ ಸಿಂಪಡಣೆ");
            case "harvest sale":
                return pick(lang, "పంట అమ్మకం", "फसल बिक्री", "அறுவடை விற்பனை", "ಬೆಳೆ ಮಾರಾಟ");
            case "harvest":
                return pick(lang, "కోత", "कटाई", "அறுவடை", "ಕೊಯ್ಲು");

            // Crop growth stages
            case "seedling":
                return pick(lang, "నారు దశ", "अंकुर अवस्था", "நாற்று நிலை", "ಮೊಳಕೆ ಹಂತ");
            case "vegetative":
                return pick(lang, "పెరుగుదల దశ", "वानस्पतिक अवस्था", "வளர்ச்சி நிலை", "ಬೆಳವಣಿಗೆ ಹಂತ");
            case "flowering":
                return pick(lang, "పూత దశ", "फूल अवस्था", "பூக்கும் நிலை", "ಹೂ ಬಿಡುವ ಹಂತ");
            case "fruiting":
                return pick(lang, "కాయ దశ", "फल अवस्था", "காய்க்கும் நிலை", "ಕಾಯಿ ಹಂತ");
            case "harvest ready":
                return pick(lang, "కోతకు సిద్ధం", "कटाई हेतु तैयार", "அறுவடைக்குத் தயார்", "ಕೊಯ್ಲಿಗೆ ಸಿದ್ಧ");

            // Soil types
            case "sandy":
                return pick(lang, "ఇసుక నేల", "बलुई मिट्टी", "மணல் மண்", "ಮರಳು ಮಣ್ಣು");
            case "loamy":
                return pick(lang, "ఒండ్రు నేల", "दोमट मिट्टी", "களிமண் கலந்த மண்", "ಲೋಮಿ ಮಣ್ಣು");
            case "clay":
                return pick(lang, "బంకమట్టి", "चिकनी मिट्टी", "களிமண்", "ಜೇಡಿ ಮಣ್ಣು");
            case "black cotton":
                return pick(lang, "నల్ల రేగడి", "काली मिट्टी", "கரிசல் மண்", "ಕಪ್ಪು ಮಣ್ಣು");
            case "red soil":
                return pick(lang, "ఎర్ర నేల", "लाल मिट्टी", "செம்மண்", "ಕೆಂಪು ಮಣ್ಣು");

            // Common units
            case "acres":
            case "acre":
                return pick(lang, "ఎకరాలు", "एकड़", "ஏக்கர்", "ಎಕರೆ");
            case "hectares":
            case "hectare":
                return pick(lang, "హెక్టార్లు", "हेक्टेयर", "ஹெக்டேர்", "ಹೆಕ್ಟೇರ್");
            case "kg":
                return pick(lang, "కి.గ్రా.", "कि.ग्रा.", "கி.கி.", "ಕೆ.ಜಿ.");
            case "bag":
                return pick(lang, "బస్తా", "बोरी", "மூட்டை", "ಚೀಲ");
            case "piece":
                return pick(lang, "నగము", "नग", "துண்டு", "ತುಂಡು");

            // Weather status
            case "live":
                return pick(lang, "లైవ్", "लाइव", "நேரலை", "ಲೈವ್");
            case "cached":
                return pick(lang, "నిల్వ ఉన్నది", "कैश किया हुआ", "சேமித்தது", "ಸಂಗ್ರಹಿಸಿದ");
            case "offline":
                return pick(lang, "ఆఫ్‌లైన్", "ऑफ़लाइन", "ஆஃப்லைன்", "ಆಫ್‌ಲೈನ್");
            default:
                return englishTerm;
        }
    }

    /**
     * Attempts to translate free-form text safely. Because no live cloud translation
     * API key is embedded in the APK (Firebase was declined), arbitrary user-entered
     * notes return the original text with translated=false so the UI shows an honest
     * translation-unavailable message instead of fabricating output.
     */
    public static TranslationResult translateFreeText(String rawText, String targetLang) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return new TranslationResult("", false);
        }
        String lang = LocaleHelper.normalizeCode(targetLang);
        if ("en".equals(lang)) {
            return new TranslationResult(rawText, true);
        }
        String exact = translateTerm(rawText, lang);
        if (!exact.equals(rawText)) {
            return new TranslationResult(exact, true);
        }
        return new TranslationResult(rawText, false);
    }

    private static String pick(String lang, String te, String hi, String ta, String kn) {
        switch (lang) {
            case "te": return te;
            case "hi": return hi;
            case "ta": return ta;
            case "kn": return kn;
            default: return te;
        }
    }
}
