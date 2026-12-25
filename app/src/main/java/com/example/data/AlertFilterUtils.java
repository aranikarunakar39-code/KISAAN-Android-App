package com.example.data;

import com.example.model.DiseaseAlert;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure filtering, sorting, and distinct facet extraction for Nearby Disease Alerts.
 */
public final class AlertFilterUtils {
    public static final String FILTER_ALL = "ALL";
    public static final String DATE_24H = "24H";
    public static final String DATE_7D = "7D";
    public static final String DATE_30D = "30D";

    private static final long MS_DAY = 86_400_000L;

    private AlertFilterUtils() {
    }

    public static List<DiseaseAlert> filter(List<DiseaseAlert> source,
                                            String cropFilter,
                                            String diseaseFilter,
                                            String severityFilter,
                                            String dateFilter,
                                            long nowMillis) {
        if (source == null || source.isEmpty()) {
            return new ArrayList<>();
        }
        long cutoff = 0L;
        if (DATE_24H.equals(dateFilter)) {
            cutoff = nowMillis - MS_DAY;
        } else if (DATE_7D.equals(dateFilter)) {
            cutoff = nowMillis - (7L * MS_DAY);
        } else if (DATE_30D.equals(dateFilter)) {
            cutoff = nowMillis - (30L * MS_DAY);
        }

        List<DiseaseAlert> out = new ArrayList<>();
        for (DiseaseAlert a : source) {
            if (a == null) continue;
            if (!matches(cropFilter, a.cropName)) continue;
            if (!matches(diseaseFilter, a.diseaseName)) continue;
            if (!isAll(severityFilter) && !severityFilter.equalsIgnoreCase(a.severity)) continue;
            if (cutoff > 0L && a.reportedAt < cutoff) continue;
            out.add(a);
        }
        return out;
    }

    public static List<DiseaseAlert> sortByProximityIfAvailable(List<DiseaseAlert> source,
                                                                Double farmerLat,
                                                                Double farmerLon) {
        List<DiseaseAlert> copy = new ArrayList<>(source != null ? source : Collections.emptyList());
        if (farmerLat == null || farmerLon == null) {
            copy.sort((a, b) -> Long.compare(b.reportedAt, a.reportedAt));
            return copy;
        }
        copy.sort(Comparator.comparingDouble((DiseaseAlert a) -> {
            Double d = AlertGeoHelper.distanceKm(farmerLat, farmerLon, a.latitude, a.longitude);
            return d != null ? d : Double.MAX_VALUE;
        }).thenComparing((a, b) -> Long.compare(b.reportedAt, a.reportedAt)));
        return copy;
    }

    public static List<String> distinctCrops(List<DiseaseAlert> source) {
        Set<String> set = new LinkedHashSet<>();
        if (source != null) {
            for (DiseaseAlert a : source) {
                if (a != null && a.cropName != null && !a.cropName.trim().isEmpty()) {
                    set.add(a.cropName.trim());
                }
            }
        }
        return new ArrayList<>(set);
    }

    public static List<String> distinctDiseases(List<DiseaseAlert> source) {
        Set<String> set = new LinkedHashSet<>();
        if (source != null) {
            for (DiseaseAlert a : source) {
                if (a != null && a.diseaseName != null && !a.diseaseName.trim().isEmpty()) {
                    set.add(a.diseaseName.trim());
                }
            }
        }
        return new ArrayList<>(set);
    }

    private static boolean isAll(String value) {
        return value == null || value.trim().isEmpty() || FILTER_ALL.equalsIgnoreCase(value.trim());
    }

    private static boolean matches(String filter, String actual) {
        if (isAll(filter)) return true;
        if (actual == null) return false;
        return actual.toLowerCase(Locale.ROOT).contains(filter.trim().toLowerCase(Locale.ROOT));
    }
}
