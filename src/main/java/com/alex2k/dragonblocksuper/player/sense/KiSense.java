package com.alex2k.dragonblocksuper.player.sense;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.SensedPayload;
import com.alex2k.dragonblocksuper.party.Parties;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillLevels;
import com.alex2k.dragonblocksuper.player.ability.SkillSetting;
import com.alex2k.dragonblocksuper.player.ability.SkillUseEvent;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.stat.PowerLevel;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Feeling the Ki of others, through walls and in the dark. Each level reaches farther and tells more. The server works
 * out what someone can feel and sends nothing beyond it, so a changed client learns no more than the skill allows.
 */
public final class KiSense {
    /** Machines and things that only look alive. */
    public static final TagKey<EntityType<?>> NO_KI = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "no_ki"));

    /** From here on places are exact, numbers are felt, health is felt, and nobody can hide. */
    public static final int STEADY_LEVEL = 2;
    public static final int NUMBER_LEVEL = 3;
    public static final int HEALTH_LEVEL = 4;
    public static final int HIDDEN_LEVEL = 5;

    public static final SkillSetting RANGE = SkillSetting.register(Abilities.KI_SENSE, "range", 24, 4, 256);
    public static final SkillSetting RANGE_PER_LEVEL =
            SkillSetting.register(Abilities.KI_SENSE, "range_per_level", 26, 0, 256);

    private static final int EVERY = 10;
    private static final int MOST = 16;
    private static final int BLUR = 8;
    /** Anything weaker than this part of the player is background noise, unless it is an enemy or a person. */
    private static final double NOISE = 0.25;

    /** How someone feels compared with the one who senses them. Order is part of the protocol. */
    public enum Feeling {
        FAINT, WEAKER, EVEN, STRONGER, OVERWHELMING;

        public static Feeling of(int theirs, int own) {
            double ratio = theirs / (double) Math.max(1, own);
            return ratio < 0.25 ? FAINT : ratio < 0.7 ? WEAKER : ratio < 1.5 ? EVEN : ratio < 5 ? STRONGER : OVERWHELMING;
        }
    }

    /**
     * @param power  about how strong, or -1 if that is not felt
     * @param health in percent, or -1
     * @param friend a member of the same party
     */
    public record Presence(int entity, Vec3 position, Feeling feeling, int power, int health, boolean friend,
                           Optional<Component> name) {
    }

    private KiSense() {
    }

    public static int range(int level) {
        return level <= 0 ? 0 : Math.round(RANGE.value() + RANGE_PER_LEVEL.value() * (level - 1));
    }

    public static boolean isOn(Player player) {
        return player.getExistingData(ModAttachments.SENSING).orElse(false);
    }

    /** The player asked to start or stop. */
    public static void set(ServerPlayer player, boolean on) {
        if (on == isOn(player) || on && (!player.isAlive() || player.isSpectator()
                || !Abilities.has(player, Abilities.KI_SENSE)
                || NeoForge.EVENT_BUS.post(new SkillUseEvent(player, Abilities.KI_SENSE)).isCanceled())) {
            return;
        }
        player.setData(ModAttachments.SENSING, on);
        if (on) {
            feel(player);
        }
    }

    public static void tick(ServerPlayer player) {
        if (!isOn(player)) {
            return;
        }
        if (!player.isAlive() || player.isSpectator() || !Abilities.has(player, Abilities.KI_SENSE)) {
            player.setData(ModAttachments.SENSING, false);
        } else if (player.tickCount % EVERY == 0) {
            feel(player);
        }
    }

    private static void feel(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new SensedPayload(around(player)));
    }

    public static boolean hasKi(LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator() && !entity.is(NO_KI);
    }

    /** Someone holding their power down as far as it goes disappears among everything else. */
    public static boolean isHiding(LivingEntity entity) {
        return entity instanceof ServerPlayer player
                && PlayerStateHelper.get(player).releasePercent() <= PlayerStatCalculator.MIN_RELEASE_PERCENT;
    }

    /** Everyone this player feels right now, as exactly as they feel it. */
    public static List<Presence> around(ServerPlayer player) {
        int level = SkillLevels.of(player, Abilities.KI_SENSE);
        double range = range(level);
        int own = PowerLevel.of(player);
        record Found(LivingEntity entity, int power, double distance) {
        }
        var found = new ArrayList<Found>();
        for (var entity : player.level().getEntitiesOfClass(LivingEntity.class,
                AABB.ofSize(player.position(), range * 2, range * 2, range * 2))) {
            double distance = entity.distanceTo(player);
            if (entity == player || distance > range || !hasKi(entity) || level < HIDDEN_LEVEL && isHiding(entity)) {
                continue;
            }
            int power = PowerLevel.of(entity);
            if (entity instanceof Enemy || entity instanceof Player || power >= own * NOISE) {
                found.add(new Found(entity, power, distance));
            }
        }
        // The nearest matter most, and a great power is felt before a small one.
        found.sort(Comparator.comparingDouble(one -> one.distance() / (Feeling.of(one.power(), own).ordinal() + 1)));
        return found.stream().limit(MOST).map(one -> presence(player, one.entity(), one.power(), own, level)).toList();
    }

    private static Presence presence(ServerPlayer player, LivingEntity entity, int power, int own, int level) {
        boolean steady = level >= STEADY_LEVEL;
        Vec3 at = entity.getBoundingBox().getCenter();
        return new Presence(entity.getId(), steady ? at : blurred(at), Feeling.of(power, own),
                level < NUMBER_LEVEL ? -1 : rounded(power, level),
                level < HEALTH_LEVEL ? -1 : Math.round(100 * entity.getHealth() / Math.max(1, entity.getMaxHealth())),
                entity instanceof ServerPlayer other && Parties.mates(player).contains(other),
                level < NUMBER_LEVEL ? Optional.empty() : Optional.of(entity.getDisplayName()));
    }

    /** Only roughly where they are. */
    private static Vec3 blurred(Vec3 at) {
        return new Vec3((Math.floor(at.x / BLUR) + 0.5) * BLUR, (Math.floor(at.y / BLUR) + 0.5) * BLUR,
                (Math.floor(at.z / BLUR) + 0.5) * BLUR);
    }

    /** One digit, then two, then all of them. */
    static int rounded(int power, int level) {
        int digits = level - NUMBER_LEVEL + 1;
        if (level >= HIDDEN_LEVEL || power < Math.pow(10, digits)) {
            return power;
        }
        double unit = Math.pow(10, Math.floor(Math.log10(power)) - digits + 1);
        return (int) (Math.round(power / unit) * unit);
    }
}
