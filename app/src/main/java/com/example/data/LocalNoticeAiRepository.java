package com.example.data;

import java.util.Locale;

/**
 * Sample implementation used because Firebase setup was declined by the user.
 * Provides localized sample responses in English, Telugu, Hindi, Tamil, and Kannada
 * without hardcoded API keys or external REST calls.
 */
public class LocalNoticeAiRepository implements AiRepository {

    @Override
    public void askFarmingAssistant(String question, String cropContext, String locationContext,
                                    String languageCode, Callback callback) {
        String lang = LocaleHelper.normalizeCode(languageCode);
        String q = question != null ? question.toLowerCase(Locale.ROOT) : "";
        String loc = (locationContext != null && !locationContext.isEmpty())
                ? locationContext : defaultLoc(lang);
        String crop = (cropContext != null && !cropContext.isEmpty())
                ? cropContext : defaultCrop(lang);

        String topic = detectTopic(q);
        String reply = buildHeader(lang) + "\n" + buildBody(lang, topic, crop, loc);
        callback.onReply(reply, true);
    }

    private static String detectTopic(String q) {
        if (q.contains("fertilizer") || q.contains("urea") || q.contains("dap") || q.contains("npk")
                || q.contains("ఎరువు") || q.contains("यूरिया") || q.contains("उर्वरक")
                || q.contains("உர") || q.contains("ಗೊಬ್ಬರ")) {
            return "fert";
        }
        if (q.contains("water") || q.contains("irrigat") || q.contains("నీరు") || q.contains("నీటి")
                || q.contains("सिंचाई") || q.contains("पानी") || q.contains("நீர்")
                || q.contains("பாசனம்") || q.contains("ನೀರು")) {
            return "water";
        }
        if (q.contains("blight") || q.contains("spot") || q.contains("disease") || q.contains("pest")
                || q.contains("yellow") || q.contains("leaf") || q.contains("వ్యాధి") || q.contains("మచ్చ")
                || q.contains("रोग") || q.contains("पत्ती") || q.contains("நோய்")
                || q.contains("இலை") || q.contains("ರೋಗ") || q.contains("ಎಲೆ")) {
            return "disease";
        }
        if (q.contains("weather") || q.contains("rain") || q.contains("spray")
                || q.contains("వాతావరణ") || q.contains("పిచికారీ") || q.contains("मौसम")
                || q.contains("छिड़काव") || q.contains("வானிலை") || q.contains("தெளி")
                || q.contains("ಹವಾಮಾನ") || q.contains("ಸಿಂಪಡ")) {
            return "weather";
        }
        return "general";
    }

    private static String buildHeader(String lang) {
        switch (lang) {
            case "te":
                return "[నమూనా సమాధానం — లైవ్ AI ప్రారంభించబడలేదు]";
            case "hi":
                return "[नमूना उत्तर — लाइव AI सक्षम नहीं है]";
            case "ta":
                return "[மாதிரி பதில் — நேரடி AI இயக்கப்படவில்லை]";
            case "kn":
                return "[ಮಾದರಿ ಉತ್ತರ — ಲೈವ್ AI ಸಕ್ರಿಯವಾಗಿಲ್ಲ]";
            default:
                return "[Sample Response — Live AI not enabled]";
        }
    }

    private static String defaultLoc(String lang) {
        switch (lang) {
            case "te": return "మీ జిల్లా";
            case "hi": return "आपका जिला";
            case "ta": return "உங்கள் மாவட்டம்";
            case "kn": return "ನಿಮ್ಮ ಜಿಲ್ಲೆ";
            default: return "your district";
        }
    }

    private static String defaultCrop(String lang) {
        switch (lang) {
            case "te": return "మీ పంటలు";
            case "hi": return "आपकी फसलें";
            case "ta": return "உங்கள் பயிர்கள்";
            case "kn": return "ನಿಮ್ಮ ಬೆಳೆಗಳು";
            default: return "your crops";
        }
    }

    private static String buildBody(String lang, String topic, String crop, String loc) {
        switch (lang) {
            case "te":
                if ("fert".equals(topic)) {
                    return loc + " కోసం ఎరువుల సూచన:\n"
                            + "• నాటేటప్పుడు DAP మరియు సగం MOP బేసల్ డోస్‌గా వేయండి.\n"
                            + "• యూరియాను 3 సమాన విడతలుగా వేయండి.\n"
                            + "• ఖచ్చితమైన బస్తాల సంఖ్య కోసం ఎరువుల క్యాలిక్యులేటర్ వాడండి.";
                }
                if ("water".equals(topic)) {
                    return loc + " కోసం నీటిపారుదల సూచన:\n"
                            + "• ఆవిరి నష్టం తగ్గించడానికి ఉదయం 6–9 గంటలకు నీరు పెట్టండి.\n"
                            + "• కూరగాయలకు డ్రిప్ నీటిపారుదల 40% నీటిని ఆదా చేస్తుంది.\n"
                            + "• నీటిపారుదల ప్లానర్‌లో ఖచ్చితమైన లీటర్లు చూడండి.";
                }
                if ("disease".equals(topic)) {
                    return "పంట ఆరోగ్య సూచన:\n"
                            + "• ఆఫ్‌లైన్ LiteRT AI స్కానర్‌తో వ్యాధి సోకిన ఆకు ఫోటో తీయండి.\n"
                            + "• తీవ్ర మచ్చల ఆకులను తొలగించి పైనుండి నీరు పోయకండి.\n"
                            + "• " + loc + " సమీప వ్యాధి హెచ్చరికలను పరిశీలించండి.";
                }
                if ("weather".equals(topic)) {
                    return "పిచికారీ వాతావరణ సూచన:\n"
                            + "• గాలి వేగం 15 km/h కంటే తక్కువగా ఉండి, 4–6 గంటలు వర్షం లేనప్పుడు మాత్రమే పిచికారీ చేయండి.\n"
                            + "• 7-రోజుల వాతావరణ సూచనను వాతావరణ స్క్రీన్‌లో చూడండి.";
                }
                return loc + " లో " + crop + " కోసం:\n"
                        + "• ఆకు వ్యాధులకు ఆఫ్‌లైన్ LiteRT స్కానర్ వాడండి.\n"
                        + "• ఎరువులు మరియు నీటిపారుదల కోసం స్మార్ట్ ఫామ్ టూల్స్ ఉపయోగించండి.\n"
                        + "• ఆదాయం మరియు ఖర్చులను ఫామ్ ఫైనాన్స్‌లో నమోదు చేయండి.";

            case "hi":
                if ("fert".equals(topic)) {
                    return loc + " हेतु उर्वरक सुझाव:\n"
                            + "• बुवाई/रोपाई के समय DAP और आधा MOP आधार खुराक में दें।\n"
                            + "• यूरिया को 3 बराबर किस्तों में बांटकर दें।\n"
                            + "• सटीक बोरी संख्या हेतु उर्वरक कैलकुलेटर का उपयोग करें।";
                }
                if ("water".equals(topic)) {
                    return loc + " हेतु सिंचाई सुझाव:\n"
                            + "• वाष्पीकरण घटाने के लिए सुबह 6–9 बजे सिंचाई करें।\n"
                            + "• सब्जियों में ड्रिप सिंचाई से 40% तक पानी बचता है।\n"
                            + "• सटीक लीटर और अंतराल हेतु सिंचाई प्लानर देखें।";
                }
                if ("disease".equals(topic)) {
                    return "फसल स्वास्थ्य सलाह:\n"
                            + "• ऑफ़लाइन LiteRT AI स्कैनर से पत्ती की साफ़ फ़ोटो जांचें।\n"
                            + "• अत्यधिक धब्बेदार पत्तियां हटाएं और ऊपर से सिंचाई से बचें।\n"
                            + "• " + loc + " में आस-पास के रोग अलर्ट देखें।";
                }
                if ("weather".equals(topic)) {
                    return "छिड़काव और मौसम सलाह:\n"
                            + "• शांत सुबह जब हवा 15 km/h से कम हो और 4–6 घंटे बारिश न हो, तभी स्प्रे करें।\n"
                            + "• 7-दिन का पूर्वानुमान मौसम स्क्रीन पर देखें।";
                }
                return loc + " में " + crop + " हेतु:\n"
                        + "• पत्ती रोग पहचान के लिए ऑफ़लाइन LiteRT स्कैनर उपयोग करें।\n"
                        + "• उर्वरक और सिंचाई हेतु स्मार्ट फ़ार्म टूल खोलें।\n"
                        + "• सभी खर्च और आय फ़ार्म फ़ाइनेंस में लिखें।";

            case "ta":
                if ("fert".equals(topic)) {
                    return loc + " உர வழிகாட்டுதல்:\n"
                            + "• நடவு நேரத்தில் DAP மற்றும் பாதி MOP அடியுரமாக இடவும்.\n"
                            + "• யூரியாவை 3 சம பிரிவுகளாக இடவும்.\n"
                            + "• துல்லிய மூட்டை எண்ணிக்கைக்கு உரக் கணக்கிப்பானைப் பயன்படுத்தவும்.";
                }
                if ("water".equals(topic)) {
                    return loc + " பாசன வழிகாட்டுதல்:\n"
                            + "• ஆவியாதல் குறைய காலை 6–9 மணிக்குள் நீர் பாய்ச்சவும்.\n"
                            + "• காய்கறிகளுக்கு சொட்டு நீர் பாசனம் 40% நீரை சேமிக்கும்.\n"
                            + "• பாசனத் திட்டமிடலில் துல்லிய அளவைக் கணக்கிடவும்.";
                }
                if ("disease".equals(topic)) {
                    return "பயிர் நல ஆலோசனை:\n"
                            + "• ஆஃப்லைன் LiteRT AI ஸ்கேனரில் இலையைப் படம் எடுத்துப் பார்க்கவும்.\n"
                            + "• பாதிக்கப்பட்ட கீழ் இலைகளை நீக்கி மேலிருந்து நீர் தெளிப்பதைத் தவிர்க்கவும்.\n"
                            + "• " + loc + " அருகிலுள்ள நோய் எச்சரிக்கைகளைப் பார்க்கவும்.";
                }
                if ("weather".equals(topic)) {
                    return "வானிலை தெளிப்பு குறிப்பு:\n"
                            + "• காற்று 15 km/h குறைவாகவும் 4–6 மணி நேரம் மழையில்லாமலும் இருக்கும்போது தெளிக்கவும்.\n"
                            + "• 7-நாள் வானிலையை வானிலை திரையில் பார்க்கவும்.";
                }
                return loc + " இல் " + crop + " பயிருக்கு:\n"
                        + "• இலை நோய்களுக்கு ஆஃப்லைன் LiteRT ஸ்கேனர் பயன்படுத்தவும்.\n"
                        + "• உரம், பாசனத்திற்கு ஸ்மார்ட் விவசாயக் கருவிகளைப் பயன்படுத்தவும்.\n"
                        + "• வரவு செலவுகளைப் பண்ணை நிதியில் பதிவு செய்யவும்.";

            case "kn":
                if ("fert".equals(topic)) {
                    return loc + " ಗೊಬ್ಬರ ಮಾರ್ಗದರ್ಶನ:\n"
                            + "• ಬಿತ್ತನೆ/ನಾಟಿ ಸಮಯದಲ್ಲಿ DAP ಮತ್ತು ಅರ್ಧ MOP ಮೂಲ ಗೊಬ್ಬರವಾಗಿ ಹಾಕಿ.\n"
                            + "• ಯೂರಿಯಾವನ್ನು 3 ಸಮ ಕಂತುಗಳಲ್ಲಿ ನೀಡಿ.\n"
                            + "• ನಿಖರ ಚೀಲ ಸಂಖ್ಯೆಗೆ ಗೊಬ್ಬರ ಕ್ಯಾಲ್ಕುಲೇಟರ್ ಬಳಸಿ.";
                }
                if ("water".equals(topic)) {
                    return loc + " ನೀರಾವರಿ ಮಾರ್ಗದರ್ಶನ:\n"
                            + "• ಆವಿಯಾಗುವಿಕೆ ತಡೆಯಲು ಬೆಳಿಗ್ಗೆ 6–9 ಗಂಟೆಗೆ ನೀರು ಕೊಡಿ.\n"
                            + "• ತರಕಾರಿಗಳಿಗೆ ಹನಿ ನೀರಾವರಿ 40% ನೀರು ಉಳಿಸುತ್ತದೆ.\n"
                            + "• ನೀರಾವರಿ ಯೋಜಕದಲ್ಲಿ ನಿಖರ ಲೀಟರ್ ಮತ್ತು ದಿನಗಳನ್ನು ನೋಡಿ.";
                }
                if ("disease".equals(topic)) {
                    return "ಬೆಳೆ ಆರೋಗ್ಯ ಸಲಹೆ:\n"
                            + "• ಆಫ್‌ಲೈನ್ LiteRT AI ಸ್ಕ್ಯಾನರ್‌ನಿಂದ ಎಲೆ ಫೋಟೋ ಪರೀಕ್ಷಿಸಿ.\n"
                            + "• ತೀವ್ರ ಚುಕ್ಕೆ ಎಲೆಗಳನ್ನು ತೆಗೆದು ಮೇಲಿಂದ ನೀರು ಸಿಂಪಡಿಸಬೇಡಿ.\n"
                            + "• " + loc + " ಸಮೀಪದ ರೋಗ ಎಚ್ಚರಿಕೆಗಳನ್ನು ಪರಿಶೀಲಿಸಿ.";
                }
                if ("weather".equals(topic)) {
                    return "ಸಿಂಪಡಣೆ ಹವಾಮಾನ ಸಲಹೆ:\n"
                            + "• ಗಾಳಿ 15 km/h ಕಡಿಮೆಯಿದ್ದು 4–6 ಗಂಟೆ ಮಳೆ ಇಲ್ಲದಾಗ ಮಾತ್ರ ಸಿಂಪಡಿಸಿ.\n"
                            + "• 7-ದಿನದ ಮುನ್ಸೂಚನೆಗಾಗಿ ಹವಾಮಾನ ಪರದೆ ತೆರೆಯಿರಿ.";
                }
                return loc + " ನಲ್ಲಿ " + crop + " ಬೆಳೆಗೆ:\n"
                        + "• ಎಲೆ ರೋಗಗಳಿಗೆ ಆಫ್‌ಲೈನ್ LiteRT ಸ್ಕ್ಯಾನರ್ ಬಳಸಿ.\n"
                        + "• ಗೊಬ್ಬರ ಮತ್ತು ನೀರಾವರಿಗೆ ಸ್ಮಾರ್ಟ್ ಫಾರ್ಮ್ ಟೂಲ್ಸ್ ತೆರೆಯಿರಿ.\n"
                        + "• ಎಲ್ಲಾ ಖರ್ಚು ಮತ್ತು ಆದಾಯವನ್ನು ಫಾರ್ಮ್ ಫೈನಾನ್ಸ್‌ನಲ್ಲಿ ದಾಖಲಿಸಿ.";

            default:
                if ("fert".equals(topic)) {
                    return "Sample guidance for " + loc + ":\n"
                            + "• Apply DAP and half of MOP as basal dose during sowing/transplanting.\n"
                            + "• Split Urea into 3 equal doses to reduce leaching losses.\n"
                            + "• Open Fertilizer Calculator for exact per-acre bag counts.";
                }
                if ("water".equals(topic)) {
                    return "Sample irrigation guidance for " + loc + ":\n"
                            + "• Water early morning (6–9 AM) to cut evaporation by 25–30%.\n"
                            + "• Drip irrigation with mulching saves up to 40% water for vegetables.\n"
                            + "• Open Irrigation Planner for exact liters and intervals by soil type.";
                }
                if ("disease".equals(topic)) {
                    return "Sample crop health advice:\n"
                            + "• Take a clear close-up leaf photo in the offline LiteRT AI Disease Scanner.\n"
                            + "• Remove heavily spotted lower leaves and avoid overhead watering.\n"
                            + "• Check Nearby Disease Alerts for recent reports in " + loc + ".";
                }
                if ("weather".equals(topic)) {
                    return "Sample weather spraying tip:\n"
                            + "• Spray only on calm mornings (<15 km/h wind) with no rain expected for 4–6 hours.\n"
                            + "• Open Weather for the live 7-day forecast for " + loc + ".";
                }
                return "Sample response for " + crop + " in " + loc + ":\n"
                        + "• Use the offline LiteRT Leaf Scanner for plant diseases.\n"
                        + "• Use Smart Farm Tools for fertilizer bags and irrigation schedules.\n"
                        + "• Track income and expenses in Farm Finance.";
        }
    }
}
