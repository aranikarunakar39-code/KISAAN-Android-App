package com.example.model;

import java.util.List;

public class WeatherSnapshot {
    public static class DailyForecast {
        public final String date;
        public final double tempMax;
        public final double tempMin;
        public final int rainChance;
        public final double rainMm;
        public final int weatherCode;

        public DailyForecast(String date, double tempMax, double tempMin,
                             int rainChance, double rainMm, int weatherCode) {
            this.date = date;
            this.tempMax = tempMax;
            this.tempMin = tempMin;
            this.rainChance = rainChance;
            this.rainMm = rainMm;
            this.weatherCode = weatherCode;
        }
    }

    public final String locationLabel;
    public final double currentTemp;
    public final double apparentTemp;
    public final int humidity;
    public final double windKmh;
    public final double rainMm;
    public final int weatherCode;
    public final boolean isLive;
    public final long fetchedAt;
    public final List<DailyForecast> daily;

    public WeatherSnapshot(String locationLabel, double currentTemp, double apparentTemp,
                           int humidity, double windKmh, double rainMm, int weatherCode,
                           boolean isLive, long fetchedAt, List<DailyForecast> daily) {
        this.locationLabel = locationLabel;
        this.currentTemp = currentTemp;
        this.apparentTemp = apparentTemp;
        this.humidity = humidity;
        this.windKmh = windKmh;
        this.rainMm = rainMm;
        this.weatherCode = weatherCode;
        this.isLive = isLive;
        this.fetchedAt = fetchedAt;
        this.daily = daily;
    }
}
