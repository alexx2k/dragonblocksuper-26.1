package com.alex2k.dragonblocksuper.player.weight;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ServerConfig;
import com.alex2k.dragonblocksuper.compat.Accessories;
import com.alex2k.dragonblocksuper.item.ModDataComponents;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What training weights do to whoever wears them. Only the one that trains most counts, so they never add up. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class TrainingWeights {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "training_weight");

    /** For putting one on the first time. */
    public static final String FEAT = "turtle_shell";

    private TrainingWeights() {
    }

    /** The weight someone wears, or {@link TrainingWeight#NONE}. Works on both sides. */
    public static TrainingWeight of(LivingEntity entity) {
        var heaviest = TrainingWeight.NONE;
        for (var slot : EquipmentSlot.values()) {
            if (slot.isArmor()) {
                heaviest = heavier(heaviest, entity.getItemBySlot(slot));
            }
        }
        for (var stack : Accessories.worn(entity)) {
            heaviest = heavier(heaviest, stack);
        }
        return heaviest;
    }

    private static TrainingWeight heavier(TrainingWeight known, ItemStack stack) {
        var weight = stack.get(ModDataComponents.TRAINING_WEIGHT);
        return weight == null || weight.trainingPoints() <= known.trainingPoints() ? known : weight;
    }

    /** What Training Points from a fight are multiplied by. */
    public static float training(ServerPlayer player) {
        return 1 + of(player).trainingPoints() * ServerConfig.WEIGHT_TRAINING.get() / 100.0F;
    }

    /** What damage is multiplied by. Blows already have it, through the attack damage attribute. */
    public static float damage(LivingEntity entity) {
        return 1 - of(entity).damage();
    }

    /** What flying speed is multiplied by. Walking already has it, through the movement speed attribute. */
    public static float speed(LivingEntity entity) {
        return 1 - of(entity).speed();
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var weight = of(player);
            hold(player, Attributes.MOVEMENT_SPEED, weight.speed());
            hold(player, Attributes.ATTACK_DAMAGE, weight.damage());
            if (weight != TrainingWeight.NONE && player.tickCount % 20 == 0) {
                Feats.grant(player, FEAT);
            }
        }
    }

    private static void hold(ServerPlayer player, Holder<Attribute> attribute, float lost) {
        var instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        var now = instance.getModifier(ID);
        if (lost == 0) {
            if (now != null) {
                instance.removeModifier(ID);
            }
        } else if (now == null || now.amount() != -lost) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(ID, -lost, Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
