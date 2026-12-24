package com.ecocodelabs.hydrofixum.ai;

import java.util.Locale;

public enum LeakSeverity {
    NO_LEAK("NO_LEAK", "No Visible Leak", "NONE"),
    MINOR_DRIP("MINOR_DRIP", "Minor Drip", "LOW"),
    MODERATE_LEAK("MODERATE_LEAK", "Moderate Leak / Steady Trickle", "MEDIUM"),
    SEVERE_OR_BURST("SEVERE_OR_BURST", "Severe Leak / Burst Pipe", "URGENT"),
    BROKEN_DISPENSER("BROKEN_DISPENSER", "Broken Dispenser (No Active Leak)", "MEDIUM"),
    UNKNOWN("UNKNOWN", "Unclear / Needs Review", "LOW");

    private final String code;
    private final String displayName;
    private final String defaultPriority;

    LeakSeverity(String code, String displayName, String defaultPriority) {
        this.code = code;
        this.displayName = displayName;
        this.defaultPriority = defaultPriority;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDefaultPriority() {
        return defaultPriority;
    }

    public boolean isActionableIssue() {
        return this == MINOR_DRIP
                || this == MODERATE_LEAK
                || this == SEVERE_OR_BURST
                || this == BROKEN_DISPENSER;
    }

    public static LeakSeverity fromCode(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return UNKNOWN;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (LeakSeverity severity : values()) {
            if (severity.code.equals(normalized)) {
                return severity;
            }
        }
        if (normalized.contains("BURST") || normalized.contains("SEVERE")) {
            return SEVERE_OR_BURST;
        }
        if (normalized.contains("MODERATE")) {
            return MODERATE_LEAK;
        }
        if (normalized.contains("MINOR") || normalized.contains("DRIP")) {
            return MINOR_DRIP;
        }
        if (normalized.contains("BROKEN")) {
            return BROKEN_DISPENSER;
        }
        if (normalized.contains("NONE") || normalized.contains("NO_LEAK")) {
            return NO_LEAK;
        }
        return UNKNOWN;
    }
}
