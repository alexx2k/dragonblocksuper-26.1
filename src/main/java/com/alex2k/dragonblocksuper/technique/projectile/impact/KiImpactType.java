package com.alex2k.dragonblocksuper.technique.projectile.impact;

public enum KiImpactType {
    DISSIPATE;

    public static KiImpactType fromName(String name) {
        for (KiImpactType impactType : values()) {
            if (impactType.name().equalsIgnoreCase(name)) {
                return impactType;
            }
        }

        return DISSIPATE;
    }
}