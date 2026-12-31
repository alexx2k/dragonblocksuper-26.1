package com.alex2k.dragonblocksuper.story.encounter;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A one-block vanilla interaction box with a visible, glowing marker. Neither half saves or drops an item. */
final class WeakPoint {
    private final Interaction target;
    private final Display.ItemDisplay marker;

    WeakPoint(ServerLevel level, Vec3 center, Item icon, ArenaFight fight) {
        target = new Interaction(EntityType.INTERACTION, level) {
            @Override
            public boolean shouldBeSaved() {
                return false;
            }

            @Override
            public boolean skipAttackInteraction(Entity attacker) {
                if (!isRemoved() && attacker instanceof ServerPlayer player && player.distanceToSqr(this) <= 5 * 5
                        && player.hasLineOfSight(this) && fight.weakPoint == WeakPoint.this) {
                    float strength = player.getAttackStrengthScale(0.5F);
                    float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    if (fight.hit(player, base * (0.2F + 0.8F * strength * strength), true)) {
                        // Returning true skips Player.attack's normal cooldown reset.
                        player.onAttack();
                    }
                }
                return true;
            }
        };
        marker = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level) {
            @Override
            public boolean shouldBeSaved() {
                return false;
            }
        };
        target.snapTo(center.add(0, -0.5, 0));
        marker.snapTo(center);
        marker.getSlot(0).set(new ItemStack(icon));
        marker.setGlowingTag(true);
        level.addFreshEntity(marker);
        level.addFreshEntity(target);
    }

    void sparkle(ServerLevel level) {
        level.sendParticles(ParticleTypes.END_ROD, marker.getX(), marker.getY(), marker.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
    }

    void remove() {
        target.discard();
        marker.discard();
    }
}
