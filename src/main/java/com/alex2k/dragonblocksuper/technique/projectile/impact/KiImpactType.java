package com.alex2k.dragonblocksuper.technique.projectile.impact;

public enum KiImpactType {
    /** Hits one target and fades. */
    DISSIPATE,
    /** Bursts and hurts everyone near. */
    EXPLODE;

    public static KiImpactType fromName(String name) {
        for (KiImpactType impactType : values()) {
            if (impactType.name().equalsIgnoreCase(name)) {
                return impactType;
            }
        }

        return DISSIPATE;
    }
}