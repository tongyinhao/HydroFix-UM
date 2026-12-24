package com.ecocodelabs.hydrofixum.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WaterLossModuleTest {

    @Test
    public void tapMinorDrip_matchesDropFormula() {
        WaterLossEstimator.Estimate est =
                WaterLossEstimator.estimate(FacilityType.TAP, LeakSeverity.MINOR_DRIP);
        assertEquals(1.4, est.getMinDailyLiters(), 0.01);
        assertEquals(2.9, est.getNominalDailyLiters(), 0.01);
        assertEquals(4.3, est.getMaxDailyLiters(), 0.01);
    }

    @Test
    public void burstPipe_estimatesHighDailyLoss() {
        WaterLossEstimator.Estimate est =
                WaterLossEstimator.estimate(FacilityType.PIPE, LeakSeverity.SEVERE_OR_BURST);
        assertEquals(720.0, est.getMinDailyLiters(), 0.01);
        assertEquals(1800.0, est.getNominalDailyLiters(), 0.01);
        assertEquals(2880.0, est.getMaxDailyLiters(), 0.01);
    }

    @Test
    public void brokenDispenserWithoutLeak_returnsZeroWaste() {
        WaterLossEstimator.Estimate est =
                WaterLossEstimator.estimate(FacilityType.WATER_DISPENSER, LeakSeverity.BROKEN_DISPENSER);
        assertEquals(0.0, est.getNominalDailyLiters(), 0.01);
    }

    @Test
    public void calculateTotalLiters_handlesPositiveAndNegativeHours() {
        assertEquals(900.0, WaterLossEstimator.calculateTotalLiters(1800.0, 12.0), 0.01);
        assertEquals(0.0, WaterLossEstimator.calculateTotalLiters(100.0, -5.0), 0.01);
    }

    @Test
    public void stripCodeFences_cleansMarkdownWrapper() {
        String wrapped = "```json\n{\"facilityType\":\"TAP\",\"severity\":\"MINOR_DRIP\"}\n```";
        assertEquals("{\"facilityType\":\"TAP\",\"severity\":\"MINOR_DRIP\"}",
                LeakResponseValidator.stripCodeFences(wrapped));

        String singleLine = "```json {\"facilityType\":\"PIPE\"} ```";
        assertEquals("{\"facilityType\":\"PIPE\"}",
                LeakResponseValidator.stripCodeFences(singleLine));
    }

    @Test
    public void lowConfidence_flagsManualReview() {
        LeakAnalysisResult result = LeakResponseValidator.buildValidatedResult(
                "TAP",
                "MODERATE_LEAK",
                0.42,
                "Image is blurry",
                true,
                FacilityType.UNKNOWN,
                320L,
                "test-model"
        );
        assertTrue(result.isNeedsManualReview());
        assertFalse(result.isFallback());
        assertEquals(72.0, result.getEstimatedDailyLiters(), 0.01);
    }

    @Test
    public void fallbackResult_setsSafeDefaults() {
        LeakAnalysisResult fallback = LeakResponseValidator.buildFallbackResult(
                FacilityType.TOILET, "Simulated timeout", 8010L);
        assertTrue(fallback.isFallback());
        assertTrue(fallback.isNeedsManualReview());
        assertFalse(fallback.isValidLeakIssue());
        assertEquals(FacilityType.TOILET, fallback.getFacilityType());
        assertEquals(LeakSeverity.UNKNOWN, fallback.getSeverity());
        assertEquals(0.0, fallback.getEstimatedDailyLiters(), 0.01);
    }

    @Test
    public void jsonSerialization_escapesQuotesAndNewlines() {
        LeakAnalysisResult result = LeakResponseValidator.buildValidatedResult(
                "PIPE",
                "SEVERE_OR_BURST",
                0.92,
                "Pipe \"joint\" burst\nnear floor",
                true,
                FacilityType.PIPE,
                1100L,
                "test-model"
        );
        String json = result.toJsonString();
        assertTrue(json.contains("\\\"joint\\\""));
        assertTrue(json.contains("\\nnear floor"));
        assertTrue(json.contains("\"recommendedPriority\":\"URGENT\""));
    }
}
