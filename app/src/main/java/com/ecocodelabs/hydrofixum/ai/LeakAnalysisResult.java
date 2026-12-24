package com.ecocodelabs.hydrofixum.ai;

import java.util.Locale;

public class LeakAnalysisResult {
    private final FacilityType facilityType;
    private final LeakSeverity severity;
    private final double confidence;
    private final double estimatedDailyLiters;
    private final double estimatedDailyLitersMin;
    private final double estimatedDailyLitersMax;
    private final String estimationBasis;
    private final String recommendedPriority;
    private final String reasoning;
    private final boolean validLeakIssue;
    private final boolean needsManualReview;
    private final boolean fallback;
    private final String errorMessage;
    private final long latencyMs;
    private final String modelUsed;

    public LeakAnalysisResult(
            FacilityType facilityType,
            LeakSeverity severity,
            double confidence,
            double estimatedDailyLiters,
            double estimatedDailyLitersMin,
            double estimatedDailyLitersMax,
            String estimationBasis,
            String recommendedPriority,
            String reasoning,
            boolean validLeakIssue,
            boolean needsManualReview,
            boolean fallback,
            String errorMessage,
            long latencyMs,
            String modelUsed) {
        this.facilityType = facilityType != null ? facilityType : FacilityType.UNKNOWN;
        this.severity = severity != null ? severity : LeakSeverity.UNKNOWN;
        this.confidence = confidence;
        this.estimatedDailyLiters = estimatedDailyLiters;
        this.estimatedDailyLitersMin = estimatedDailyLitersMin;
        this.estimatedDailyLitersMax = estimatedDailyLitersMax;
        this.estimationBasis = estimationBasis != null ? estimationBasis : "";
        this.recommendedPriority = recommendedPriority != null ? recommendedPriority : "LOW";
        this.reasoning = reasoning != null ? reasoning : "";
        this.validLeakIssue = validLeakIssue;
        this.needsManualReview = needsManualReview;
        this.fallback = fallback;
        this.errorMessage = errorMessage;
        this.latencyMs = Math.max(0L, latencyMs);
        this.modelUsed = modelUsed != null ? modelUsed : "local-fallback";
    }

    public FacilityType getFacilityType() {
        return facilityType;
    }

    public LeakSeverity getSeverity() {
        return severity;
    }

    public double getConfidence() {
        return confidence;
    }

    public double getEstimatedDailyLiters() {
        return estimatedDailyLiters;
    }

    public double getEstimatedDailyLitersMin() {
        return estimatedDailyLitersMin;
    }

    public double getEstimatedDailyLitersMax() {
        return estimatedDailyLitersMax;
    }

    public String getEstimationBasis() {
        return estimationBasis;
    }

    public String getRecommendedPriority() {
        return recommendedPriority;
    }

    public String getReasoning() {
        return reasoning;
    }

    public boolean isValidLeakIssue() {
        return validLeakIssue;
    }

    public boolean isNeedsManualReview() {
        return needsManualReview;
    }

    public boolean isFallback() {
        return fallback;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public long getLatencyMs() {
        return latencyMs;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public String toJsonString() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"facilityType\":\"").append(escapeJson(facilityType.getCode())).append("\",");
        sb.append("\"severity\":\"").append(escapeJson(severity.getCode())).append("\",");
        sb.append("\"confidence\":").append(String.format(Locale.US, "%.2f", confidence)).append(",");
        sb.append("\"estimatedDailyLiters\":").append(String.format(Locale.US, "%.1f", estimatedDailyLiters)).append(",");
        sb.append("\"estimatedDailyLitersMin\":").append(String.format(Locale.US, "%.1f", estimatedDailyLitersMin)).append(",");
        sb.append("\"estimatedDailyLitersMax\":").append(String.format(Locale.US, "%.1f", estimatedDailyLitersMax)).append(",");
        sb.append("\"estimationBasis\":\"").append(escapeJson(estimationBasis)).append("\",");
        sb.append("\"recommendedPriority\":\"").append(escapeJson(recommendedPriority)).append("\",");
        sb.append("\"reasoning\":\"").append(escapeJson(reasoning)).append("\",");
        sb.append("\"isValidLeakIssue\":").append(validLeakIssue).append(",");
        sb.append("\"needsManualReview\":").append(needsManualReview).append(",");
        sb.append("\"isFallback\":").append(fallback).append(",");
        if (errorMessage == null) {
            sb.append("\"errorMessage\":null,");
        } else {
            sb.append("\"errorMessage\":\"").append(escapeJson(errorMessage)).append("\",");
        }
        sb.append("\"latencyMs\":").append(latencyMs).append(",");
        sb.append("\"modelUsed\":\"").append(escapeJson(modelUsed)).append("\"");
        sb.append("}");
        return sb.toString();
    }

    public String toDisplaySummary() {
        return String.format(
                Locale.US,
                "Facility: %s\nSeverity: %s\nPriority: %s\nConfidence: %.0f%%\nEst. Water Loss: %.1f L/day (range %.1f - %.1f L/day)\nBasis: %s\nValid Issue: %s | Needs Review: %s | Fallback: %s\nReason: %s\nModel: %s (%d ms)%s",
                facilityType.getDisplayName(),
                severity.getDisplayName(),
                recommendedPriority,
                confidence * 100.0,
                estimatedDailyLiters,
                estimatedDailyLitersMin,
                estimatedDailyLitersMax,
                estimationBasis,
                validLeakIssue,
                needsManualReview,
                fallback,
                reasoning,
                modelUsed,
                latencyMs,
                errorMessage != null ? "\nNote: " + errorMessage : ""
        );
    }

    private static String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '\\':
                    out.append("\\\\");
                    break;
                case '"':
                    out.append("\\\"");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    out.append(c);
                    break;
            }
        }
        return out.toString();
    }
}
