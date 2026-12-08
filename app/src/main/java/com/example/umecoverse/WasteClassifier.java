package com.example.umecoverse;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

public class WasteClassifier {

    public static class Result {
        public final String label;
        public final float confidence; // 0.0 - 1.0

        Result(String label, float confidence) {
            this.label = label;
            this.confidence = confidence;
        }
    }

    private static final int SIZE = 224;
    private final Interpreter interpreter;
    private final List<String> labels = new ArrayList<>();

    public WasteClassifier(Context context) throws IOException {
        AssetFileDescriptor fd = context.getAssets().openFd("model_unquant.tflite");
        FileInputStream stream = new FileInputStream(fd.getFileDescriptor());
        MappedByteBuffer model = stream.getChannel().map(
                FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getDeclaredLength());
        interpreter = new Interpreter(model);

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getAssets().open("labels.txt")));
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.trim().isEmpty()) continue;
            // "0 Plastic" -> "Plastic"
            labels.add(line.substring(line.indexOf(' ') + 1).trim());
        }
        reader.close();
    }

    // Below this Laplacian variance the image is considered too blurry (FR2.2)
    private static final double BLUR_THRESHOLD = 100.0;

    // Laplacian variance blur detection on a downscaled grayscale version
    public static boolean isBlurry(Bitmap bitmap) {
        int size = 256;
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, size, size, true);

        int[] pixels = new int[size * size];
        scaled.getPixels(pixels, 0, size, 0, 0, size, size);

        double[] gray = new double[size * size];
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int r = (p >> 16) & 0xFF;
            int g = (p >> 8) & 0xFF;
            int b = p & 0xFF;
            gray[i] = 0.299 * r + 0.587 * g + 0.114 * b;
        }

        double sum = 0, sumSq = 0;
        int count = 0;

        for (int y = 1; y < size - 1; y++) {
            for (int x = 1; x < size - 1; x++) {
                int i = y * size + x;
                double lap = 4 * gray[i]
                        - gray[i - 1]
                        - gray[i + 1]
                        - gray[i - size]
                        - gray[i + size];
                sum += lap;
                sumSq += lap * lap;
                count++;
            }
        }

        double mean = sum / count;
        return (sumSq / count) - (mean * mean) < BLUR_THRESHOLD;
    }

    public Result classify(Bitmap bitmap) {
        Bitmap scaled = Bitmap.createScaledBitmap(bitmap, SIZE, SIZE, true);
        ByteBuffer input = ByteBuffer.allocateDirect(4 * SIZE * SIZE * 3)
                .order(ByteOrder.nativeOrder());

        int[] pixels = new int[SIZE * SIZE];
        scaled.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE);
        for (int p : pixels) {
            input.putFloat((((p >> 16) & 0xFF) / 127.5f) - 1f);
            input.putFloat((((p >> 8) & 0xFF) / 127.5f) - 1f);
            input.putFloat(((p & 0xFF) / 127.5f) - 1f);
        }

        float[][] output = new float[1][labels.size()];
        interpreter.run(input, output);

        int best = 0;
        for (int i = 1; i < output[0].length; i++) {
            if (output[0][i] > output[0][best]) best = i;
        }
        return new Result(labels.get(best), output[0][best]);
    }

    public void close() {
        interpreter.close();
    }
}