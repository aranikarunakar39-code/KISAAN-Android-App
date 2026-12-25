package com.example.data;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import androidx.core.content.ContextCompat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

/**
 * Pure distance math, optional real Android LocationManager lookup, and safe
 * leaf photograph compression for Firestore thumbnail sync.
 * Never fabricates coordinates, distances, or images.
 */
public final class AlertGeoHelper {
    private static final String TAG = "AlertGeoHelper";
    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final int MAX_PREVIEW_SIDE_PX = 1024;
    private static final int MAX_THUMB_SIDE_PX = 420;
    private static final int MAX_THUMB_BYTES = 55_000;

    public interface LocationResultCallback {
        void onLocation(Double latitude, Double longitude);
        void onUnavailable();
    }

    public static final class PhotoResult {
        public final String localPath;
        public final String thumbnailBase64;
        public final int thumbnailBytes;

        public PhotoResult(String localPath, String thumbnailBase64, int thumbnailBytes) {
            this.localPath = localPath;
            this.thumbnailBase64 = thumbnailBase64;
            this.thumbnailBytes = thumbnailBytes;
        }
    }

    private AlertGeoHelper() {
    }

    public static boolean hasLocationPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Haversine great-circle distance in kilometers. Returns null if any coordinate is missing/invalid. */
    public static Double distanceKm(Double lat1, Double lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) return null;
        if (Double.isNaN(lat1) || Double.isNaN(lon1) || Double.isNaN(lat2) || Double.isNaN(lon2)) {
            return null;
        }
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);
        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(rLat1) * Math.cos(rLat2)
                * Math.sin(dLon / 2.0) * Math.sin(dLon / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(Math.max(0.0, 1.0 - a)));
        return EARTH_RADIUS_KM * c;
    }

    public static String formatDistance(Double km) {
        if (km == null || Double.isNaN(km) || km < 0) return "";
        if (km < 1.0) return "< 1 km";
        if (km < 10.0) return String.format(Locale.US, "%.1f km", km);
        return String.format(Locale.US, "%.0f km", km);
    }

    @SuppressLint("MissingPermission")
    public static void fetchCurrentLocation(Context context, LocationResultCallback callback) {
        if (!hasLocationPermission(context)) {
            callback.onUnavailable();
            return;
        }
        try {
            LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) {
                callback.onUnavailable();
                return;
            }
            boolean gpsEnabled = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
            boolean netEnabled = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
            String provider = netEnabled ? LocationManager.NETWORK_PROVIDER
                    : (gpsEnabled ? LocationManager.GPS_PROVIDER : null);

            Location bestLast = pickBestLastKnown(lm);
            if (provider == null) {
                if (bestLast != null) {
                    callback.onLocation(bestLast.getLatitude(), bestLast.getLongitude());
                } else {
                    callback.onUnavailable();
                }
                return;
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                CancellationSignal signal = new CancellationSignal();
                lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context), loc -> {
                    if (loc != null) {
                        callback.onLocation(loc.getLatitude(), loc.getLongitude());
                    } else if (bestLast != null) {
                        callback.onLocation(bestLast.getLatitude(), bestLast.getLongitude());
                    } else {
                        callback.onUnavailable();
                    }
                });
            } else {
                if (bestLast != null) {
                    callback.onLocation(bestLast.getLatitude(), bestLast.getLongitude());
                    return;
                }
                lm.requestSingleUpdate(provider, new LocationListener() {
                    @Override
                    public void onLocationChanged(Location loc) {
                        callback.onLocation(loc.getLatitude(), loc.getLongitude());
                    }

                    @Override
                    public void onStatusChanged(String p, int status, Bundle extras) {}

                    @Override
                    public void onProviderEnabled(String p) {}

                    @Override
                    public void onProviderDisabled(String p) {
                        callback.onUnavailable();
                    }
                }, Looper.getMainLooper());
            }
        } catch (Exception e) {
            Log.w(TAG, "Unable to read real device location", e);
            callback.onUnavailable();
        }
    }

    @SuppressLint("MissingPermission")
    private static Location pickBestLastKnown(LocationManager lm) {
        Location best = null;
        String[] providers = {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER};
        for (String p : providers) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l == null) continue;
                if (best == null || l.getTime() > best.getTime()) {
                    best = l;
                }
            } catch (Exception ignored) {
            }
        }
        return best;
    }

    /**
     * Decodes a user-selected leaf photo URI, saves a resized local JPEG preview inside app files,
     * and generates a compact Base64 JPEG thumbnail (<= ~55 KB raw) safe for Firestore sync.
     */
    public static PhotoResult saveAndCompressLeafPhoto(Context context, Uri sourceUri) throws Exception {
        Bitmap decoded;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.Source source = ImageDecoder.createSource(context.getContentResolver(), sourceUri);
            decoded = ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int w = info.getSize().getWidth();
                int h = info.getSize().getHeight();
                int maxSide = Math.max(w, h);
                if (maxSide > MAX_PREVIEW_SIDE_PX) {
                    float scale = MAX_PREVIEW_SIDE_PX / (float) maxSide;
                    decoder.setTargetSize(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)));
                }
            });
        } else {
            try (InputStream is = context.getContentResolver().openInputStream(sourceUri)) {
                decoded = BitmapFactory.decodeStream(is);
            }
        }
        if (decoded == null) {
            throw new IllegalStateException("Could not decode leaf photo.");
        }

        Bitmap preview = scaleDown(decoded, MAX_PREVIEW_SIDE_PX);
        File dir = new File(context.getFilesDir(), "alert_photos");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        File outFile = new File(dir, "leaf_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            preview.compress(Bitmap.CompressFormat.JPEG, 82, fos);
            fos.flush();
        }

        Bitmap thumb = scaleDown(preview, MAX_THUMB_SIDE_PX);
        byte[] bytes = compressUnderLimit(thumb, MAX_THUMB_BYTES);
        String b64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
        return new PhotoResult(outFile.getAbsolutePath(), b64, bytes.length);
    }

    public static Bitmap decodePhoto(String localPath, String thumbnailBase64) {
        if (localPath != null && !localPath.trim().isEmpty()) {
            File f = new File(localPath);
            if (f.exists()) {
                Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (b != null) return b;
            }
        }
        if (thumbnailBase64 != null && !thumbnailBase64.trim().isEmpty()) {
            try {
                byte[] bytes = Base64.decode(thumbnailBase64, Base64.DEFAULT);
                return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            } catch (Exception e) {
                Log.w(TAG, "Failed to decode thumbnail base64", e);
            }
        }
        return null;
    }

    private static Bitmap scaleDown(Bitmap src, int maxSide) {
        int w = src.getWidth();
        int h = src.getHeight();
        int curMax = Math.max(w, h);
        if (curMax <= maxSide) return src;
        float scale = maxSide / (float) curMax;
        return Bitmap.createScaledBitmap(src,
                Math.max(1, Math.round(w * scale)),
                Math.max(1, Math.round(h * scale)),
                true);
    }

    private static byte[] compressUnderLimit(Bitmap bitmap, int maxBytes) {
        int quality = 70;
        byte[] result;
        do {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bos);
            result = bos.toByteArray();
            quality -= 12;
        } while (result.length > maxBytes && quality >= 22);
        return result;
    }
}
