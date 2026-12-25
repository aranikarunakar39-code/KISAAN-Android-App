package com.example.data;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;

import com.example.model.DiseasePrediction;

import org.json.JSONObject;
import org.tensorflow.lite.Interpreter;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * Real on-device LiteRT / TensorFlow Lite plant disease classifier
 * backed by EfficientNetV2S trained on PlantVillage (38 classes, MIT license).
 * Input tensor: [1, 384, 384, 3] float32 RGB in [0, 255] range (internal rescaling).
 */
public class DiseaseClassifier implements AutoCloseable {
    private static final String MODEL_FILE = "plant_disease_model.tflite";
    private static final String LABELS_FILE = "plant_disease_labels.json";
    private static final int INPUT_SIZE = 384;

    private final Interpreter interpreter;
    private final String[] labels;

    public DiseaseClassifier(Context context) throws Exception {
        Context appCtx = context.getApplicationContext();
        MappedByteBuffer modelBuffer = loadModelFile(appCtx, MODEL_FILE);
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors())));
        this.interpreter = new Interpreter(modelBuffer, options);
        this.labels = loadLabels(appCtx, LABELS_FILE);
    }

    private MappedByteBuffer loadModelFile(Context context, String assetPath) throws Exception {
        try (AssetFileDescriptor fd = context.getAssets().openFd(assetPath);
             FileInputStream is = new FileInputStream(fd.getFileDescriptor())) {
            FileChannel channel = is.getChannel();
            return channel.map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getDeclaredLength());
        }
    }

    private String[] loadLabels(Context context, String assetPath) throws Exception {
        try (InputStream is = context.getAssets().open(assetPath);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[2048];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            JSONObject obj = new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
            String[] result = new String[obj.length()];
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                int idx = Integer.parseInt(k);
                if (idx >= 0 && idx < result.length) {
                    result[idx] = obj.getString(k);
                }
            }
            return result;
        }
    }

    public List<DiseasePrediction> classify(Bitmap bitmap, int topK) {
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true);
        ByteBuffer inputBuffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3);
        inputBuffer.order(ByteOrder.nativeOrder());

        int[] pixels = new int[INPUT_SIZE * INPUT_SIZE];
        resized.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE);
        for (int pixel : pixels) {
            // Raw [0..255] float32 RGB required by EfficientNetV2S with internal rescaling layer
            inputBuffer.putFloat((pixel >> 16) & 0xFF);
            inputBuffer.putFloat((pixel >> 8) & 0xFF);
            inputBuffer.putFloat(pixel & 0xFF);
        }
        inputBuffer.rewind();

        float[][] output = new float[1][labels.length];
        interpreter.run(inputBuffer, output);

        List<DiseasePrediction> predictions = new ArrayList<>(labels.length);
        for (int i = 0; i < labels.length; i++) {
            String raw = labels[i] != null ? labels[i] : ("Class_" + i);
            String[] parts = parseRawLabel(raw);
            boolean healthy = raw.toLowerCase().contains("healthy");
            predictions.add(new DiseasePrediction(raw, parts[0], parts[1], output[0][i], healthy));
        }
        predictions.sort(Comparator.comparingDouble((DiseasePrediction p) -> p.confidence).reversed());
        return predictions.subList(0, Math.min(topK, predictions.size()));
    }

    public static String[] parseRawLabel(String raw) {
        if (raw == null) return new String[]{"Unknown", "Unknown"};
        String[] split = raw.split("___", 2);
        String crop = split[0].replace("_", " ").replace(",", "").trim();
        String cond = split.length > 1 ? split[1].replace("_", " ").trim() : "General";
        if (cond.equalsIgnoreCase("healthy")) {
            cond = "Healthy Leaf";
        }
        return new String[]{crop, cond};
    }

    public static List<String> readAllLabels(Context context) {
        List<String> list = new ArrayList<>();
        try (InputStream is = context.getAssets().open(LABELS_FILE);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[2048];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            JSONObject obj = new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
            String[] ordered = new String[obj.length()];
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                int idx = Integer.parseInt(k);
                if (idx >= 0 && idx < ordered.length) ordered[idx] = obj.getString(k);
            }
            for (String s : ordered) {
                if (s != null) list.add(s);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static long[] inspectModelAsset(Context context) {
        // Returns [sizeBytes, validMagicFlag (1 or 0), inputSize]
        long size = 0L;
        long validMagic = 0L;
        try (InputStream is = context.getAssets().open(MODEL_FILE)) {
            byte[] header = new byte[8];
            int read = is.read(header);
            if (read >= 8 && header[4] == 'T' && header[5] == 'F' && header[6] == 'L' && header[7] == '3') {
                validMagic = 1L;
            }
        } catch (Exception ignored) {
        }
        try (AssetFileDescriptor fd = context.getAssets().openFd(MODEL_FILE)) {
            size = fd.getDeclaredLength();
        } catch (Exception ignored) {
            try (InputStream is = context.getAssets().open(MODEL_FILE)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) != -1) size += n;
            } catch (Exception ignored2) {
            }
        }
        return new long[]{size, validMagic, INPUT_SIZE};
    }

    @Override
    public void close() {
        interpreter.close();
    }
}
