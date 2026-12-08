package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class PlayerStatModifiers {
    private static final Identifier STRENGTH = id("strength");
    private static final Identifier VITALITY = id("vitality");
    private static final Identifier AGILITY = id("agility");

    private PlayerStatModifiers() {
    }

    public static void apply(ServerPlayer player) {
        var stats = PlayerDataHelper.get(player).getAttributes();
        var state = PlayerStateHelper.get(player);
        state.setReleasePercent(Math.min(state.releasePercent(), PlayerStatCalculator.getMaxReleasePercent(stats.getControl())));
        applyStrength(player);
        update(player, Attributes.MAX_HEALTH, VITALITY, PlayerStatCalculator.getMaxHealthBonus(stats.getVitality()),
                Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        update(player, Attributes.MOVEMENT_SPEED, AGILITY, PlayerStatCalculator.getMovementSpeedBonus(stats.getAgility()),
                Operation.ADD_MULTIPLIED_BASE);
        update(player, Attributes.ARMOR, AGILITY, PlayerStatCalculator.getArmorBonus(stats.getAgility()),
                Operation.ADD_VALUE);
    }

    public static void applyStrength(ServerPlayer player) {
        int strength = PlayerDataHelper.get(player).getAttributes().getStrength();
        float release = PlayerStateHelper.get(player).releasePercent() / 100.0F;
        update(player, Attributes.ATTACK_DAMAGE, STRENGTH,
                PlayerStatCalculator.getMeleeDamageBonus(strength) * release, Operation.ADD_VALUE);
    }

    private static void update(ServerPlayer player, Holder<Attribute> attribute, Identifier id,
                               double amount, Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }

        if (amount == 0) {
            instance.removeModifier(id);
        } else {
            var modifier = new AttributeModifier(id, amount, operation);
            if (!modifier.equals(instance.getModifier(id))) {
                // Save with vanilla attributes so the health cap is in place when saved health is read.
                instance.addOrReplacePermanentModifier(modifier);
            }
        }
    }

    private static Identifier id(String stat) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "progression/" + stat);
    }
}
