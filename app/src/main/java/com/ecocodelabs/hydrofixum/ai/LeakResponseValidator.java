package com.ecocodelabs.hydrofixum.ai;

public final class LeakResponseValidator {
    public static final double LOW_CONFIDENCE_THRESHOLD = 0.65;

    private LeakResponseValidator() {
    }

    public static String stripCodeFences(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline >= 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            } else if (trimmed.toLowerCase().startsWith("```json")) {
                trimmed = trimmed.substring(7);
            } else {
                trimmed = trimmed.substring(3);
            }
            int lastFence = trimmed.lastIndexOf("```");
            if (lastFence >= 0) {
                trimmed = trimmed.substring(0, lastFence);
            }
        }
        return trimmed.trim();
    }

    public static double clampConfidence(double rawConfidence) {
        if (Double.isNaN(rawConfidence) || Double.isInfinite(rawConfidence)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, rawConfidence));
    }

    public static LeakAnalysisResult buildValidatedResult(
            String rawFacility,
            String rawSeverity,
            double rawConfidence,
            String rawReasoning,
            boolean modelSaysValidLeak,
            FacilityType userHintFacility,
            long latencyMs,
            String modelUsed) {
        FacilityType parsedFacility = FacilityType.fromCode(rawFacility);
        if (parsedFacility == FacilityType.UNKNOWN && userHintFacility != null) {
            parsedFacility = userHintFacility;
        }

        LeakSeverity severity = LeakSeverity.fromCode(rawSeverity);
        double confidence = clampConfidence(rawConfidence);
        boolean validIssue = modelSaysValidLeak && severity.isActionableIssue();
        boolean needsReview = confidence < LOW_CONFIDENCE_THRESHOLD
                || severity == LeakSeverity.UNKNOWN
                || parsedFacility == FacilityType.UNKNOWN;

        WaterLossEstimator.Estimate estimate = WaterLossEstimator.estimate(parsedFacility, severity);
        String priority = resolvePriority(severity, needsReview);
        String reasoning = (rawReasoning == null || rawReasoning.trim().isEmpty())
                ? "Classification completed based on uploaded image."
                : rawReasoning.trim();

        return new LeakAnalysisResult(
                parsedFacility,
                severity,
                confidence,
                estimate.getNominalDailyLiters(),
                estimate.getMinDailyLiters(),
                estimate.getMaxDailyLiters(),
                estimate.getFormulaBasis(),
                priority,
                reasoning,
                validIssue,
                needsReview,
                false,
                null,
                latencyMs,
                modelUsed
        );
    }

    public static LeakAnalysisResult buildFallbackResult(
            FacilityType userHintFacility,
            String errorMessage,
            long latencyMs) {
        FacilityType safeFacility = userHintFacility != null ? userHintFacility : FacilityType.UNKNOWN;
        return new LeakAnalysisResult(
                safeFacility,
                LeakSeverity.UNKNOWN,
                0.0,
                0.0,
                0.0,
                0.0,
                "Offline/fallback mode: manual severity selection required for estimation",
                "LOW",
                "Automatic image analysis is temporarily unavailable. Please confirm the facility type and leak severity manually.",
                false,
                true,
                true,
                errorMessage,
                latencyMs,
                "local-fallback"
        );
    }

    private static String resolvePriority(LeakSeverity severity, boolean needsReview) {
        if (severity == LeakSeverity.SEVERE_OR_BURST) {
            return "URGENT";
        }
        if (needsReview && severity == LeakSeverity.UNKNOWN) {
            return "LOW";
        }
        return severity.getDefaultPriority();
    }
}
