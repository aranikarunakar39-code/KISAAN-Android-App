package com.example.data;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class IndianLocations {
    private static volatile IndianLocations instance;

    private final List<String> allRegions;
    private final Map<String, List<String>> districtsByRegion;
    private final Map<String, String> regionTypes;

    private IndianLocations(Context context) {
        List<String> regions = new ArrayList<>();
        Map<String, List<String>> distMap = new LinkedHashMap<>();
        Map<String, String> typeMap = new LinkedHashMap<>();

        try (InputStream is = context.getApplicationContext().getAssets().open("indian_locations.json");
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            String jsonStr = bos.toString(StandardCharsets.UTF_8.name());
            JSONObject root = new JSONObject(jsonStr);
            JSONArray states = root.getJSONArray("states");
            for (int i = 0; i < states.length(); i++) {
                JSONObject obj = states.getJSONObject(i);
                String name = obj.getString("name");
                String type = obj.optString("type", "State");
                JSONArray distArr = obj.getJSONArray("districts");
                List<String> districts = new ArrayList<>(distArr.length());
                for (int j = 0; j < distArr.length(); j++) {
                    districts.add(distArr.getString(j));
                }
                regions.add(name);
                distMap.put(name, Collections.unmodifiableList(districts));
                typeMap.put(name, type);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load indian_locations.json", e);
        }

        this.allRegions = Collections.unmodifiableList(regions);
        this.districtsByRegion = Collections.unmodifiableMap(distMap);
        this.regionTypes = Collections.unmodifiableMap(typeMap);
    }

    public static IndianLocations getInstance(Context context) {
        if (instance == null) {
            synchronized (IndianLocations.class) {
                if (instance == null) {
                    instance = new IndianLocations(context);
                }
            }
        }
        return instance;
    }

    public List<String> getStatesAndUts() {
        return allRegions;
    }

    public List<String> getDistrictsFor(String stateOrUt) {
        if (stateOrUt == null) {
            return Collections.emptyList();
        }
        List<String> list = districtsByRegion.get(stateOrUt);
        return list != null ? list : Collections.emptyList();
    }

    public String getTypeFor(String stateOrUt) {
        return regionTypes.getOrDefault(stateOrUt, "State");
    }

    public int countByType(String type) {
        int count = 0;
        for (String t : regionTypes.values()) {
            if (type.equals(t)) {
                count++;
            }
        }
        return count;
    }
}
