package com.ecocodelabs.hydrofixum.ai;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GeminiLeakClassifierService {
    private static final String ENDPOINT_TEMPLATE =
            "[https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent](https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent)";
    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final int MAX_IMAGE_DIM_PX = 1024;
    private static final int JPEG_QUALITY = 80;

    private static final String SYSTEM_PROMPT =
            "You are HydroFix-UM, a campus water facility triage assistant at Universiti Malaya (UM). "
                    + "Inspect the uploaded photo and classify the water issue. "
                    + "Return ONLY a single valid JSON object with these exact keys:\n"
                    + "- \"facilityType\": one of \"TAP\", \"PIPE\", \"TOILET\", \"WATER_DISPENSER\", \"UNKNOWN\"\n"
                    + "- \"severity\": one of \"NO_LEAK\", \"MINOR_DRIP\", \"MODERATE_LEAK\", \"SEVERE_OR_BURST\", \"BROKEN_DISPENSER\", \"UNKNOWN\"\n"
                    + "- \"confidence\": number between 0.0 and 1.0\n"
                    + "- \"isValidLeakIssue\": boolean (true only if a water leak or broken water dispenser is clearly shown)\n"
                    + "- \"reasoning\": short factual sentence (max 25 words) explaining what is visible.\n"
                    + "If the image is blurry, dark, unrelated to water facilities, or not a campus fixture, "
                    + "set \"severity\" to \"UNKNOWN\", \"isValidLeakIssue\" to false, and \"confidence\" below 0.5.";

    public interface Callback {
        void onResult(LeakAnalysisResult result);
    }

    private final String apiKey;
    private final String modelId;
    private final ExecutorService executor;
    private final Handler mainHandler;

    public GeminiLeakClassifierService(String apiKey, String modelId) {
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.modelId = modelId != null ? modelId.trim() : "";
        this.executor = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public void classifyAsync(
            final Bitmap bitmap,
            final FacilityType userHintFacility,
            final Callback callback) {
        final long startMs = System.currentTimeMillis();

        if (bitmap == null) {
            deliver(callback, LeakResponseValidator.buildFallbackResult(
                    userHintFacility, "Image is null", System.currentTimeMillis() - startMs));
            return;
        }
        if (apiKey.isEmpty() || modelId.isEmpty()) {
            deliver(callback, LeakResponseValidator.buildFallbackResult(
                    userHintFacility, "API key or model ID not configured", System.currentTimeMillis() - startMs));
            return;
        }

        executor.execute(() -> {
            LeakAnalysisResult result;
            try {
                String base64Jpeg = encodeBitmapToJpegBase64(bitmap, MAX_IMAGE_DIM_PX, JPEG_QUALITY);
                String payload = buildRequestPayload(base64Jpeg, userHintFacility);
                String rawResponse = postToGemini(payload);
                long elapsed = System.currentTimeMillis() - startMs;
                result = parseResponse(rawResponse, userHintFacility, elapsed);
            } catch (Exception ex) {
                long elapsed = System.currentTimeMillis() - startMs;
                result = LeakResponseValidator.buildFallbackResult(
                        userHintFacility,
                        ex.getClass().getSimpleName() + ": " + ex.getMessage(),
                        elapsed
                );
            }
            deliver(callback, result);
        });
    }

    public void shutdown() {
        executor.shutdownNow();
    }

    private void deliver(Callback callback, LeakAnalysisResult result) {
        if (callback == null) {
            return;
        }
        mainHandler.post(() -> callback.onResult(result));
    }

    private String encodeBitmapToJpegBase64(Bitmap source, int maxDim, int quality) {
        int width = source.getWidth();
        int height = source.getHeight();
        Bitmap target = source;
        boolean createdScaled = false;

        if (width > maxDim || height > maxDim) {
            float scale = Math.min((float) maxDim / width, (float) maxDim / height);
            int targetW = Math.max(1, Math.round(width * scale));
            int targetH = Math.max(1, Math.round(height * scale));
            target = Bitmap.createScaledBitmap(source, targetW, targetH, true);
            createdScaled = (target != source);
        }

        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            target.compress(Bitmap.CompressFormat.JPEG, quality, output);
            return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
        } finally {
            if (createdScaled && !target.isRecycled()) {
                target.recycle();
            }
        }
    }

    private String buildRequestPayload(String base64Jpeg, FacilityType userHintFacility) throws JSONException {
        String hintText = (userHintFacility != null && userHintFacility != FacilityType.UNKNOWN)
                ? "\nUser-selected facility hint: " + userHintFacility.getCode() + "."
                : "";

        JSONObject textPart = new JSONObject();
        textPart.put("text", SYSTEM_PROMPT + hintText);

        JSONObject inlineData = new JSONObject();
        inlineData.put("mimeType", "image/jpeg");
        inlineData.put("data", base64Jpeg);

        JSONObject imagePart = new JSONObject();
        imagePart.put("inlineData", inlineData);

        JSONArray parts = new JSONArray();
        parts.put(textPart);
        parts.put(imagePart);

        JSONObject content = new JSONObject();
        content.put("parts", parts);

        JSONArray contents = new JSONArray();
        contents.put(content);

        JSONObject generationConfig = new JSONObject();
        generationConfig.put("temperature", 0.1);
        generationConfig.put("responseMimeType", "application/json");

        JSONObject root = new JSONObject();
        root.put("contents", contents);
        root.put("generationConfig", generationConfig);
        return root.toString();
    }

    private String postToGemini(String jsonBody) throws IOException {
        String urlStr = String.format(ENDPOINT_TEMPLATE, modelId);
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("x-goog-api-key", apiKey);

            byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
                os.flush();
            }

            int status = conn.getResponseCode();
            InputStream stream = (status >= 200 && status < 300)
                    ? conn.getInputStream()
                    : conn.getErrorStream();
            String body = readStream(stream);

            if (status < 200 || status >= 300) {
                throw new IOException("HTTP " + status + " from Gemini API: " + truncate(body, 180));
            }
            return body;
        } finally {
            conn.disconnect();
        }
    }

    private LeakAnalysisResult parseResponse(
            String rawResponse,
            FacilityType userHintFacility,
            long latencyMs) throws JSONException {
        JSONObject root = new JSONObject(rawResponse);
        JSONArray candidates = root.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) {
            return LeakResponseValidator.buildFallbackResult(
                    userHintFacility, "Empty candidates in API response", latencyMs);
        }

        JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
        JSONArray parts = content != null ? content.optJSONArray("parts") : null;
        if (parts == null || parts.length() == 0) {
            return LeakResponseValidator.buildFallbackResult(
                    userHintFacility, "Empty content parts in API response", latencyMs);
        }

        String modelText = "";
        for (int i = 0; i < parts.length(); i++) {
            JSONObject part = parts.optJSONObject(i);
            if (part != null && !part.optBoolean("thought", false) && part.has("text")) {
                String candidateText = part.optString("text", "").trim();
                if (!candidateText.isEmpty()) {
                    modelText = candidateText;
                    break;
                }
            }
        }

        String cleanedJson = LeakResponseValidator.stripCodeFences(modelText);
        if (cleanedJson.isEmpty()) {
            return LeakResponseValidator.buildFallbackResult(
                    userHintFacility, "Empty JSON text from model", latencyMs);
        }

        JSONObject parsed = new JSONObject(cleanedJson);
        String facilityRaw = parsed.optString("facilityType", "UNKNOWN");
        String severityRaw = parsed.optString("severity", "UNKNOWN");
        double confidence = parsed.optDouble("confidence", 0.0);
        boolean isValidLeak = parsed.optBoolean("isValidLeakIssue", false);
        String reasoning = parsed.optString("reasoning", "");

        return LeakResponseValidator.buildValidatedResult(
                facilityRaw,
                severityRaw,
                confidence,
                reasoning,
                isValidLeak,
                userHintFacility,
                latencyMs,
                modelId
        );
    }

    private static String readStream(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString().trim();
    }

    private static String truncate(String text, int maxLen) {
        if (text == null || text.length() <= maxLen) {
            return text != null ? text : "";
        }
        return text.substring(0, maxLen) + "...";
    }
}
