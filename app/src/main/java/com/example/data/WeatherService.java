package com.example.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.model.WeatherSnapshot;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class WeatherService {
    private static final String PREFS = "kisaan_weather_cache";
    private final SharedPreferences prefs;

    public WeatherService(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void clearCache() {
        prefs.edit().clear().apply();
    }

    public int getCachedLocationCount() {
        int count = 0;
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("w_") && !key.endsWith("_ts")) count++;
        }
        return count;
    }

    public WeatherSnapshot fetchWeatherBlocking(String district, String state) {
        String label = district + ", " + state;
        String cacheKey = "w_" + district.toLowerCase(Locale.ROOT) + "_" + state.toLowerCase(Locale.ROOT);
        try {
            double[] coords = geocode(district, state);
            if (coords == null) {
                coords = geocode(state, "India");
            }
            if (coords != null) {
                String apiUrl = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                                + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m"
                                + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max"
                                + "&timezone=Asia%%2FKolkata&forecast_days=7",
                        coords[0], coords[1]);
                String raw = httpGet(apiUrl);
                JSONObject root = new JSONObject(raw);
                WeatherSnapshot live = parseForecast(label, root, true, System.currentTimeMillis());
                prefs.edit()
                        .putString(cacheKey, raw)
                        .putLong(cacheKey + "_ts", live.fetchedAt)
                        .apply();
                return live;
            }
        } catch (Exception ignored) {
            // Fall through to cached snapshot if offline
        }

        String cached = prefs.getString(cacheKey, null);
        long ts = prefs.getLong(cacheKey + "_ts", 0L);
        if (cached != null) {
            try {
                return parseForecast(label, new JSONObject(cached), false, ts);
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private double[] geocode(String place, String region) throws Exception {
        String q = URLEncoder.encode(place + " " + region, StandardCharsets.UTF_8.name());
        String url = "https://geocoding-api.open-meteo.com/v1/search?name=" + q + "&count=5&language=en&format=json";
        String body = httpGet(url);
        JSONObject root = new JSONObject(body);
        JSONArray results = root.optJSONArray("results");
        if (results == null || results.length() == 0) {
            // Try just the place name
            String q2 = URLEncoder.encode(place, StandardCharsets.UTF_8.name());
            String url2 = "https://geocoding-api.open-meteo.com/v1/search?name=" + q2 + "&count=5&language=en&format=json";
            root = new JSONObject(httpGet(url2));
            results = root.optJSONArray("results");
            if (results == null || results.length() == 0) return null;
        }
        // Prefer India matches
        for (int i = 0; i < results.length(); i++) {
            JSONObject item = results.getJSONObject(i);
            if ("IN".equalsIgnoreCase(item.optString("country_code"))) {
                return new double[]{item.getDouble("latitude"), item.getDouble("longitude")};
            }
        }
        JSONObject first = results.getJSONObject(0);
        return new double[]{first.getDouble("latitude"), first.getDouble("longitude")};
    }

    private WeatherSnapshot parseForecast(String label, JSONObject root, boolean isLive, long ts) throws Exception {
        JSONObject current = root.getJSONObject("current");
        double temp = current.getDouble("temperature_2m");
        double apparent = current.optDouble("apparent_temperature", temp);
        int humidity = current.optInt("relative_humidity_2m", 0);
        double wind = current.optDouble("wind_speed_10m", 0.0);
        double rain = current.optDouble("precipitation", 0.0);
        int code = current.optInt("weather_code", 0);

        List<WeatherSnapshot.DailyForecast> days = new ArrayList<>();
        JSONObject daily = root.optJSONObject("daily");
        if (daily != null) {
            JSONArray dates = daily.getJSONArray("time");
            JSONArray tmax = daily.getJSONArray("temperature_2m_max");
            JSONArray tmin = daily.getJSONArray("temperature_2m_min");
            JSONArray rainMm = daily.getJSONArray("precipitation_sum");
            JSONArray rainProb = daily.getJSONArray("precipitation_probability_max");
            JSONArray wcodes = daily.getJSONArray("weather_code");
            for (int i = 0; i < dates.length(); i++) {
                days.add(new WeatherSnapshot.DailyForecast(
                        dates.getString(i),
                        tmax.getDouble(i),
                        tmin.getDouble(i),
                        rainProb.optInt(i, 0),
                        rainMm.optDouble(i, 0.0),
                        wcodes.optInt(i, 0)
                ));
            }
        }
        return new WeatherSnapshot(label, temp, apparent, humidity, wind, rain, code, isLive, ts, days);
    }

    private String httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("Accept", "application/json");
        try {
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code);
            }
            try (InputStream is = conn.getInputStream();
                 ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) != -1) {
                    bos.write(buf, 0, n);
                }
                return bos.toString(StandardCharsets.UTF_8.name());
            }
        } finally {
            conn.disconnect();
        }
    }

    public static String describeCode(int wmoCode) {
        return describeCode(wmoCode, "en");
    }

    public static String describeCode(int wmoCode, String langCode) {
        String lang = LocaleHelper.normalizeCode(langCode);
        if (wmoCode == 0) return w(lang, "Clear Sky", "నిర్మలమైన ఆకాశం", "साफ़ आसमान", "தெளிவான வானம்", "ಸ್ಪಷ್ಟ ಆಕಾಶ");
        if (wmoCode <= 2) return w(lang, "Partly Cloudy", "పాక్షికంగా మేఘావృతం", "आंशिक बादल", "பகுதி மேகமூட்டம்", "ಭಾಗಶಃ ಮೋಡ");
        if (wmoCode == 3) return w(lang, "Overcast", "మేఘావృతం", "घने बादल", "மேகமூட்டம்", "ಮೋಡ ಕವಿದಿದೆ");
        if (wmoCode == 45 || wmoCode == 48) return w(lang, "Fog / Mist", "పొగమంచు", "कोहरा / धुंध", "மூடுபனி", "ಮಂಜು");
        if (wmoCode >= 51 && wmoCode <= 57) return w(lang, "Light Drizzle", "చిరుజల్లు", "हल्की बूंदाबांदी", "லேசான தூறல்", "ತುಂತುರು ಮಳೆ");
        if (wmoCode >= 61 && wmoCode <= 65) return w(lang, "Rain", "వర్షం", "बारिश", "மழை", "ಮಳೆ");
        if (wmoCode >= 66 && wmoCode <= 67) return w(lang, "Freezing Rain", "మంచు వర్షం", "जमने वाली बारिश", "உறைபனி மழை", "ಶೀತ ಮಳೆ");
        if (wmoCode >= 71 && wmoCode <= 77) return w(lang, "Snow", "మంచు", "बर्फबारी", "பனி", "ಹಿಮ");
        if (wmoCode >= 80 && wmoCode <= 82) return w(lang, "Rain Showers", "వర్షపు జల్లులు", "तेज़ बौछारें", "மழைச் சாரல்", "ಮಳೆ ಹನಿಗಳು");
        if (wmoCode >= 95) return w(lang, "Thunderstorm", "ఉరుములతో వర్షం", "आंधी-तूफ़ान", "இடி மின்னல் மழை", "ಗುಡುಗು ಸಹಿತ ಮಳೆ");
        return w(lang, "Moderate Weather", "సాధారణ వాతావరణం", "सामान्य मौसम", "மிதமான வானிலை", "ಸಾಮಾನ್ಯ ಹವಾಮಾನ");
    }

    public static String buildFarmingAdvisory(WeatherSnapshot snap) {
        return buildFarmingAdvisory(snap, "en");
    }

    public static String buildFarmingAdvisory(WeatherSnapshot snap, String langCode) {
        String lang = LocaleHelper.normalizeCode(langCode);
        if (snap == null) {
            return w(lang,
                    "Connect to the internet to fetch live weather advisories for your district.",
                    "మీ జిల్లా లైవ్ వాతావరణ సూచనల కోసం ఇంటర్నెట్‌కు కనెక్ట్ చేయండి.",
                    "अपने जिले के लाइव मौसम सुझाव हेतु इंटरनेट से जुड़ें।",
                    "உங்கள் மாவட்ட நேரலை வானிலைக்கு இணையத்தில் இணைக்கவும்.",
                    "ನಿಮ್ಮ ಜಿಲ್ಲೆಯ ಲೈವ್ ಹವಾಮಾನ ಸಲಹೆಗಾಗಿ ಇಂಟರ್ನೆಟ್‌ಗೆ ಸಂಪರ್ಕಿಸಿ.");
        }
        StringBuilder sb = new StringBuilder();
        int todayRainProb = snap.daily.isEmpty() ? 0 : snap.daily.get(0).rainChance;
        if (todayRainProb >= 60 || snap.rainMm >= 2.0) {
            sb.append(w(lang,
                    "• Rain expected (" + todayRainProb + "%): Postpone foliar sprays and fertilizers. Check drainage.\n",
                    "• వర్షం అవకాశం (" + todayRainProb + "%): మందు పిచికారీ, ఎరువులు వాయిదా వేయండి. కాలువలు సరిచేయండి.\n",
                    "• बारिश की संभावना (" + todayRainProb + "%): छिड़काव व खाद टालें। जल निकासी जांचें।\n",
                    "• மழை வாய்ப்பு (" + todayRainProb + "%): தெளிப்பு, உரம் ஒத்திவைக்கவும். வடிகால் சரிபார்க்கவும்.\n",
                    "• ಮಳೆ ಸಾಧ್ಯತೆ (" + todayRainProb + "%): ಸಿಂಪಡಣೆ, ಗೊಬ್ಬರ ಮುಂದೂಡಿ. ಚರಂಡಿ ಪರಿಶೀಲಿಸಿ.\n"));
        } else if (snap.windKmh >= 18) {
            String windStr = String.format(Locale.US, "%.0f", snap.windKmh);
            sb.append(w(lang,
                    "• High wind (" + windStr + " km/h): Avoid pesticide spraying due to drift risk.\n",
                    "• అధిక గాలి (" + windStr + " km/h): గాలి తీవ్రత వల్ల పిచికారీ నివారించండి.\n",
                    "• तेज़ हवा (" + windStr + " km/h): बहाव जोखिम के कारण कीटनाशक छिड़काव न करें।\n",
                    "• பலத்த காற்று (" + windStr + " km/h): மருந்து தெளிப்பதைத் தவிர்க்கவும்.\n",
                    "• ಹೆಚ್ಚಿನ ಗಾಳಿ (" + windStr + " km/h): ಕೀಟನಾಶಕ ಸಿಂಪಡಣೆಯನ್ನು ತಪ್ಪಿಸಿ.\n"));
        } else {
            sb.append(w(lang,
                    "• Calm, low-rain window: Good for early-morning spraying, weeding, and top-dressing.\n",
                    "• ప్రశాంత వాతావరణం: ఉదయం పిచికారీ, కలుపు తీత, పైపాటు ఎరువుకు అనుకూలం.\n",
                    "• शांत मौसम: सुबह छिड़काव, निराई और टॉप-ड्रेसिंग के लिए अनुकूल।\n",
                    "• அமைதியான வானிலை: காலை தெளிப்பு, களையெடுப்பு மற்றும் மேல் உரத்திற்கு சிறந்தது.\n",
                    "• ಶಾಂತ ಹವಾಮಾನ: ಬೆಳಿಗ್ಗೆ ಸಿಂಪಡಣೆ, ಕಳೆ ತೆಗೆಯುವಿಕೆ ಮತ್ತು ಮೇಲುಗೊಬ್ಬರಕ್ಕೆ ಉತ್ತಮ.\n"));
        }
        if (snap.currentTemp >= 35) {
            sb.append(w(lang,
                    "• Heat stress alert: Irrigate early morning or late evening.\n",
                    "• వేడి హెచ్చరిక: ఉదయం లేదా సాయంత్రం మాత్రమే నీరు పెట్టండి.\n",
                    "• गर्मी चेतावनी: सुबह या शाम को ही सिंचाई करें।\n",
                    "• வெப்ப எச்சரிக்கை: காலை அல்லது மாலையில் மட்டும் நீர் பாய்ச்சவும்.\n",
                    "• ಶಾಖದ ಎಚ್ಚರಿಕೆ: ಬೆಳಿಗ್ಗೆ ಅಥವಾ ಸಂಜೆ ಮಾತ್ರ ನೀರು ಕೊಡಿ.\n"));
        }
        if (snap.humidity >= 80) {
            sb.append(w(lang,
                    "• High humidity (" + snap.humidity + "%): Watch leaves closely for fungal blights.",
                    "• అధిక తేమ (" + snap.humidity + "%): ఫంగల్ వ్యాధుల కోసం ఆకులను పరిశీలించండి.",
                    "• अधिक नमी (" + snap.humidity + "%): फफूंद रोग हेतु पत्तियों की जांच करें।",
                    "• அதிக ஈரப்பதம் (" + snap.humidity + "%): பூஞ்சை நோய்க்கு இலைகளை கண்காணிக்கவும்.",
                    "• ಹೆಚ್ಚಿನ ತೇವಾಂಶ (" + snap.humidity + "%): ಶಿಲೀಂಧ್ರ ರೋಗಗಳಿಗೆ ಎಲೆಗಳನ್ನು ಪರಿಶೀಲಿಸಿ."));
        } else {
            sb.append(w(lang,
                    "• Humidity balanced (" + snap.humidity + "%): Continue routine weekly leaf scouting.",
                    "• సమతుల్య తేమ (" + snap.humidity + "%): వారానికి ఒకసారి ఆకుల పరిశీలన కొనసాగించండి.",
                    "• संतुलित नमी (" + snap.humidity + "%): साप्ताहिक पत्ती जांच जारी रखें।",
                    "• சமச்சீர் ஈரப்பதம் (" + snap.humidity + "%): வாராந்திர இலை ஆய்வைத் தொடரவும்.",
                    "• ಸಮತೋಲಿತ ತೇವಾಂಶ (" + snap.humidity + "%): ವಾರದ ಎಲೆ ಪರಿಶೀಲನೆ ಮುಂದುವರಿಸಿ."));
        }
        return sb.toString();
    }

    private static String w(String lang, String en, String te, String hi, String ta, String kn) {
        switch (lang) {
            case "te": return te;
            case "hi": return hi;
            case "ta": return ta;
            case "kn": return kn;
            default: return en;
        }
    }
}
