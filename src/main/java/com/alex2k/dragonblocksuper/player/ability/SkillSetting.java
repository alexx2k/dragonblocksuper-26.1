package com.alex2k.dragonblocksuper.player.ability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/**
 * One number of a skill that edit files can change, such as how long a dodge takes to recover. Read it with
 * {@link #value()} each time it is needed, on either side, and never keep a copy.
 */
public final class SkillSetting {
    private static final Map<Identifier, Map<String, SkillSetting>> ALL = new LinkedHashMap<>();

    private final Identifier skill;
    private final String name;
    private final float normal;
    private final float least;
    private final float most;
    private volatile float value;

    private SkillSetting(Identifier skill, String name, float normal, float least, float most) {
        this.skill = skill;
        this.name = name;
        this.normal = normal;
        this.least = least;
        this.most = most;
        this.value = normal;
    }

    /**
     * Register the same setting on both sides while the game loads.
     *
     * @param name   its name under {@code settings} in a skill edit file
     * @param normal the value without any edits
     * @param least  edits cannot go below this
     * @param most   or above this
     */
    public static synchronized SkillSetting register(Ability skill, String name, float normal, float least, float most) {
        if (!(least <= normal && normal <= most)) {
            throw new IllegalArgumentException("Invalid limits for " + name + " of " + skill.id());
        }
        var setting = new SkillSetting(skill.id(), name, normal, least, most);
        if (ALL.computeIfAbsent(skill.id(), id -> new LinkedHashMap<>()).putIfAbsent(name, setting) != null) {
            throw new IllegalArgumentException("Duplicate setting " + name + " of " + skill.id());
        }
        return setting;
    }

    public float value() {
        return value;
    }

    /** For settings that count ticks. */
    public int ticks() {
        return Math.round(value);
    }

    public Identifier skill() {
        return skill;
    }

    public String name() {
        return name;
    }

    float normal() {
        return normal;
    }

    boolean isEdited() {
        return value != normal;
    }

    void set(double wanted) {
        value = Math.clamp((float) wanted, least, most);
    }

    static synchronized Optional<SkillSetting> find(Identifier skill, String name) {
        return Optional.ofNullable(ALL.getOrDefault(skill, Map.of()).get(name));
    }

    static synchronized List<SkillSetting> all() {
        return ALL.values().stream().flatMap(settings -> settings.values().stream()).toList();
    }
}
