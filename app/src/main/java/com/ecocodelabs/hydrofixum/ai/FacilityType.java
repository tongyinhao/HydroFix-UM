package com.ecocodelabs.hydrofixum.ai;

import java.util.Locale;

public enum FacilityType {
    TAP("TAP", "Tap / Faucet"),
    PIPE("PIPE", "Pipe / Valve"),
    TOILET("TOILET", "Toilet / Cistern"),
    WATER_DISPENSER("WATER_DISPENSER", "Water Dispenser / Cooler"),
    UNKNOWN("UNKNOWN", "Unknown Facility");

    private final String code;
    private final String displayName;

    FacilityType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static FacilityType fromCode(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return UNKNOWN;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (FacilityType type : values()) {
            if (type.code.equals(normalized)) {
                return type;
            }
        }
        if (normalized.contains("FAUCET") || normalized.contains("SINK")) {
            return TAP;
        }
        if (normalized.contains("DISPENSER") || normalized.contains("COOLER")) {
            return WATER_DISPENSER;
        }
        if (normalized.contains("FLUSH") || normalized.contains("CISTERN") || normalized.contains("RESTROOM")) {
            return TOILET;
        }
        if (normalized.contains("VALVE")) {
            return PIPE;
        }
        return UNKNOWN;
    }
}
