package com.ecocodelabs.hydrofixum.ai;

/**
 * Rule-based engineering estimator converting (FacilityType, LeakSeverity)
 * into daily water waste (Liters/day).
 *
 * Baseline assumptions (documented for WIA2007 report transparency):
 * - 1 standard water drop ≈ 0.05 mL
 * - 1 day = 1,440 minutes
 * - Values represent continuous 24-hour unmitigated loss until repaired.
 */
public final class WaterLossEstimator {
    private static final double DROP_VOLUME_ML = 0.05;
    private static final double MINUTES_PER_DAY = 1440.0;

    private WaterLossEstimator() {
    }

    public static final class Estimate {
        private final double minDailyLiters;
        private final double nominalDailyLiters;
        private final double maxDailyLiters;
        private final String formulaBasis;

        public Estimate(
                double minDailyLiters,
                double nominalDailyLiters,
                double maxDailyLiters,
                String formulaBasis) {
            this.minDailyLiters = minDailyLiters;
            this.nominalDailyLiters = nominalDailyLiters;
            this.maxDailyLiters = maxDailyLiters;
            this.formulaBasis = formulaBasis;
        }

        public double getMinDailyLiters() {
            return minDailyLiters;
        }

        public double getNominalDailyLiters() {
            return nominalDailyLiters;
        }

        public double getMaxDailyLiters() {
            return maxDailyLiters;
        }

        public String getFormulaBasis() {
            return formulaBasis;
        }
    }

    public static Estimate estimate(FacilityType facilityType, LeakSeverity severity) {
        FacilityType safeFacility = facilityType != null ? facilityType : FacilityType.UNKNOWN;
        LeakSeverity safeSeverity = severity != null ? severity : LeakSeverity.UNKNOWN;

        if (safeSeverity == LeakSeverity.NO_LEAK
                || safeSeverity == LeakSeverity.UNKNOWN
                || safeSeverity == LeakSeverity.BROKEN_DISPENSER) {
            String reason = safeSeverity == LeakSeverity.BROKEN_DISPENSER
                    ? "Functional outage without active water leak (0 L/day waste assumed unless leaking)"
                    : "No confirmed active leak; 0.0 L/day until verified";
            return new Estimate(0.0, 0.0, 0.0, reason);
        }

        switch (safeFacility) {
            case TAP:
                return estimateTap(safeSeverity);
            case PIPE:
                return estimatePipe(safeSeverity);
            case TOILET:
                return estimateToilet(safeSeverity);
            case WATER_DISPENSER:
                return estimateDispenser(safeSeverity);
            case UNKNOWN:
            default:
                // Conservative fallback uses tap baseline when facility type is unclear.
                return estimateTap(safeSeverity);
        }
    }

    private static Estimate estimateTap(LeakSeverity severity) {
        switch (severity) {
            case MINOR_DRIP:
                return fromDropsPerMin(20.0, 60.0, "20-60 drops/min x 0.05 mL/drop x 1440 min/day");
            case MODERATE_LEAK:
                return fromLitersPerMin(0.02, 0.08, "Steady trickle 0.02-0.08 L/min x 1440 min/day");
            case SEVERE_OR_BURST:
                return fromLitersPerMin(0.20, 0.60, "Heavy continuous flow 0.20-0.60 L/min x 1440 min/day");
            default:
                return new Estimate(0.0, 0.0, 0.0, "No active leak flow");
        }
    }

    private static Estimate estimatePipe(LeakSeverity severity) {
        switch (severity) {
            case MINOR_DRIP:
                return fromDropsPerMin(15.0, 50.0, "Joint seepage 15-50 drops/min x 0.05 mL/drop x 1440 min/day");
            case MODERATE_LEAK:
                return fromLitersPerMin(0.05, 0.20, "Pressurized joint leak 0.05-0.20 L/min x 1440 min/day");
            case SEVERE_OR_BURST:
                return fromLitersPerMin(0.50, 2.00, "Ruptured pipe/valve 0.50-2.00 L/min x 1440 min/day");
            default:
                return new Estimate(0.0, 0.0, 0.0, "No active leak flow");
        }
    }

    private static Estimate estimateToilet(LeakSeverity severity) {
        switch (severity) {
            case MINOR_DRIP:
                return fromLitersPerMin(0.03, 0.10, "Slow cistern seepage 0.03-0.10 L/min x 1440 min/day");
            case MODERATE_LEAK:
                return fromLitersPerMin(0.15, 0.40, "Running cistern/flapper 0.15-0.40 L/min x 1440 min/day");
            case SEVERE_OR_BURST:
                return fromLitersPerMin(0.50, 1.20, "Stuck flush valve 0.50-1.20 L/min x 1440 min/day");
            default:
                return new Estimate(0.0, 0.0, 0.0, "No active leak flow");
        }
    }

    private static Estimate estimateDispenser(LeakSeverity severity) {
        switch (severity) {
            case MINOR_DRIP:
                return fromDropsPerMin(15.0, 45.0, "Nozzle drip 15-45 drops/min x 0.05 mL/drop x 1440 min/day");
            case MODERATE_LEAK:
                return fromLitersPerMin(0.02, 0.08, "Tank/housing leak 0.02-0.08 L/min x 1440 min/day");
            case SEVERE_OR_BURST:
                return fromLitersPerMin(0.15, 0.50, "Inlet/drain line failure 0.15-0.50 L/min x 1440 min/day");
            default:
                return new Estimate(0.0, 0.0, 0.0, "No active leak flow");
        }
    }

    /**
     * Helper for Module 5 (Analytics Dashboard) to compute cumulative water loss
     * or estimated savings over an open/resolved duration in hours.
     */
    public static double calculateTotalLiters(double dailyLiters, double durationHours) {
        if (dailyLiters <= 0.0 || durationHours <= 0.0) {
            return 0.0;
        }
        return roundOneDecimal(dailyLiters * (durationHours / 24.0));
    }

    private static Estimate fromDropsPerMin(double minDrops, double maxDrops, String basis) {
        double minDaily = (minDrops * DROP_VOLUME_ML * MINUTES_PER_DAY) / 1000.0;
        double maxDaily = (maxDrops * DROP_VOLUME_ML * MINUTES_PER_DAY) / 1000.0;
        double nominal = (minDaily + maxDaily) / 2.0;
        return new Estimate(roundOneDecimal(minDaily), roundOneDecimal(nominal), roundOneDecimal(maxDaily), basis);
    }

    private static Estimate fromLitersPerMin(double minLpm, double maxLpm, String basis) {
        double minDaily = minLpm * MINUTES_PER_DAY;
        double maxDaily = maxLpm * MINUTES_PER_DAY;
        double nominal = (minDaily + maxDaily) / 2.0;
        return new Estimate(roundOneDecimal(minDaily), roundOneDecimal(nominal), roundOneDecimal(maxDaily), basis);
    }

    static double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
