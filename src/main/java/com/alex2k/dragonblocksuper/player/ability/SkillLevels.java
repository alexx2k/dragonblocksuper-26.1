package com.alex2k.dragonblocksuper.player.ability;

import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Skills that get better for more Training Points. Learning one gives level 1. */
public final class SkillLevels {
    private record Upgrades(List<Integer> costs, SkillSetting price) {
    }

    private static final Map<Identifier, Upgrades> ALL = new LinkedHashMap<>();

    private SkillLevels() {
    }

    /**
     * Gives a skill more levels. Register the same on both sides while the game loads. Edit files can change all prices
     * at once with the setting {@code upgrade_price}, where 1 is normal.
     *
     * @param costs Training Points for level 2, level 3 and so on
     */
    public static synchronized void register(Ability skill, int... costs) {
        if (costs.length == 0 || IntStream.of(costs).anyMatch(cost -> cost < 0)) {
            throw new IllegalArgumentException("Invalid upgrade costs for " + skill.id());
        }
        if (ALL.containsKey(skill.id())) {
            throw new IllegalArgumentException("Duplicate levels for " + skill.id());
        }
        ALL.put(skill.id(), new Upgrades(IntStream.of(costs).boxed().toList(),
                SkillSetting.register(skill, "upgrade_price", 1, 0, 1000)));
    }

    /** The highest level a skill can reach. 1 for skills without upgrades. */
    public static synchronized int most(Ability skill) {
        var upgrades = ALL.get(skill.id());
        return upgrades == null ? 1 : upgrades.costs().size() + 1;
    }

    /** From 1 once it is learned. 0 for someone who cannot use it. Other players' levels are not known to clients. */
    public static int of(Player player, Ability skill) {
        if (!Abilities.has(player, skill)) {
            return 0;
        }
        int level = player.getExistingData(ModAttachments.SKILL_LEVELS).orElse(Map.of()).getOrDefault(skill.id(), 1);
        return Math.clamp(level, 1, most(skill));
    }

    /** Training Points to reach a level from the one before it. */
    public static synchronized int cost(Ability skill, int level) {
        var upgrades = ALL.get(skill.id());
        if (upgrades == null || level < 2 || level > upgrades.costs().size() + 1) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.round((double) upgrades.costs().get(level - 2) * upgrades.price().value()));
    }

    /**
     * Buys the next level.
     *
     * @param wanted the level the player asked for, so that asking twice never pays twice
     */
    public static boolean raise(ServerPlayer player, Ability skill, int wanted) {
        var data = PlayerDataHelper.get(player);
        int level = of(player, skill);
        int cost = cost(skill, wanted);
        if (!player.isAlive() || player.isSpectator() || level == 0 || wanted != level + 1 || wanted > most(skill)
                || data.getTrainingPoints() < cost) {
            return false;
        }
        data.setTrainingPoints(data.getTrainingPoints() - cost);
        set(player, skill, wanted);
        PlayerDataSync.sync(player);
        return true;
    }

    public static void set(ServerPlayer player, Ability skill, int level) {
        var levels = new HashMap<>(player.getData(ModAttachments.SKILL_LEVELS));
        if (level <= 1) {
            levels.remove(skill.id());
        } else {
            levels.put(skill.id(), Math.min(level, most(skill)));
        }
        player.setData(ModAttachments.SKILL_LEVELS, Map.copyOf(levels));
    }
}
