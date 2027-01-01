package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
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
    private static final Identifier RELEASE = id("release");
    private static final Identifier VITALITY = id("vitality");
    private static final Identifier AGILITY = id("agility");

    private static final Identifier HEIGHT = id("height");
    private static final Identifier FORM = id("form");
    private static final Identifier MARTIAL_ARTS = id("martial_arts");
    /** A fighter's bare fists start out near a stone sword, and Strength counts for both alike. */
    private static final double MARTIAL_ARTS_DAMAGE = 2;

    private PlayerStatModifiers() {
    }

    public static void apply(ServerPlayer player) {
        var stats = PlayerDataHelper.get(player).getAttributes();
        var state = PlayerStateHelper.get(player);
        state.limitRelease(PlayerStatCalculator.getMaxReleasePercent(stats.getControl()));
        applyHeight(player);
        applyStrength(player);
        applyForm(player);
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

    /** From the character creator. */
    public static void applyHeight(ServerPlayer player) {
        update(player, Attributes.SCALE, HEIGHT,
                player.getData(ModAttachments.CHARACTER_APPEARANCE).look().body().scale() - 1, Operation.ADD_MULTIPLIED_BASE);
    }

    public static void applyStrength(ServerPlayer player) {
        int strength = PlayerDataHelper.get(player).getAttributes().getStrength();
        float release = PlayerStateHelper.get(player).releasePercent() / 100.0F;
        update(player, Attributes.ATTACK_DAMAGE, STRENGTH,
                PlayerStatCalculator.getMeleeDamageBonus(strength) * release, Operation.ADD_VALUE);
        boolean trained = player.getMainHandItem().isEmpty()
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created();
        update(player, Attributes.ATTACK_DAMAGE, MARTIAL_ARTS, trained ? MARTIAL_ARTS_DAMAGE : 0, Operation.ADD_VALUE);
        update(player, Attributes.ATTACK_DAMAGE, RELEASE, PlayerStatCalculator.getMeleeReleaseFactor(release) - 1,
                Operation.ADD_MULTIPLIED_BASE);
    }

    /** Multiplies everything a blow or step is made of. Not saved, like the form itself. */
    public static void applyForm(ServerPlayer player) {
        var power = PlayerForms.power(player);
        multiply(player, Attributes.ATTACK_DAMAGE, power.damage() - 1);
        multiply(player, Attributes.MOVEMENT_SPEED, power.speedBonus());
    }

    private static void multiply(ServerPlayer player, Holder<Attribute> attribute, float share) {
        var instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (share == 0) {
            instance.removeModifier(FORM);
        } else {
            instance.addOrUpdateTransientModifier(new AttributeModifier(FORM, share, Operation.ADD_MULTIPLIED_TOTAL));
        }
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
