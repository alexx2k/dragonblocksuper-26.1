package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeights;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * One number for how dangerous someone is, as a scouter shows it. It follows health and damage, so it is a fair warning
 * before a fight. A new fighter reads about 8. For a player it counts trained strength, never weapons, and it falls when
 * they lower their power release or get hurt.
 */
public final class PowerLevel {
    /**
     * Story characters, whose fights keep their own health and damage. Early Dragon Ball: a farmer is about 5, and a
     * great ape is ten times the fighter it was.
     */
    private static final Map<String, Integer> CHARACTERS = Map.ofEntries(Map.entry("bulma", 2), Map.entry("puar", 3),
            Map.entry("mai", 4), Map.entry("pilaf", 4), Map.entry("shu", 5), Map.entry("oolong", 6),
            Map.entry("child_chi_chi", 12), Map.entry("yamcha", 25), Map.entry("child_goku", 30),
            Map.entry("pilaf_machine", 45), Map.entry("ox_king", 60), Map.entry("master_roshi", 139),
            Map.entry("great_ape", 300), Map.entry("goku", 416), Map.entry("shenron", 99_999));

    private PowerLevel() {
    }

    /** Server only: players' stats are not known to other clients. */
    public static int of(LivingEntity entity) {
        double damage;
        if (entity instanceof ServerPlayer player) {
            var stats = PlayerDataHelper.get(player).getAttributes();
            float release = PlayerStateHelper.get(player).releasePercent() / 100.0F;
            damage = PlayerStatCalculator.getMeleeReleaseFactor(release)
                    + PlayerStatCalculator.getMeleeDamageBonus(stats.getStrength(), release)
                    + PlayerStatCalculator.getKiDamage(4, stats.getWillpower(), release);
            var form = PlayerForms.power(player);
            damage *= form.damage() * form.toughness() * TrainingWeights.damage(player);
        } else {
            var type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            var known = type.getNamespace().equals(DragonBlockSuper.MODID) ? CHARACTERS.get(type.getPath()) : null;
            if (known != null) {
                return known;
            }
            damage = entity.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
                    ? entity.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0.25;
        }
        double hurt = 0.5 + 0.5 * Math.clamp(entity.getHealth() / entity.getMaxHealth(), 0.0F, 1.0F);
        double power = Math.pow(entity.getMaxHealth() * hurt * Math.max(0.25, damage), 1.5) / 93;
        return (int) Math.clamp(Math.round(power), 1, 999_999_999);
    }
}
