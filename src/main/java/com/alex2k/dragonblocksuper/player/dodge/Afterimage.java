package com.alex2k.dragonblocksuper.player.dodge;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillSetting;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.story.encounter.ShadowLook;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A dodge at the last moment: the attack goes through an image, and the player stands behind whoever made it. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Afterimage {
    private static final SkillSetting LASTS = SkillSetting.register(Abilities.AFTERIMAGE, "image_ticks", 16, 1, 200);
    private static final SkillSetting RANGE = SkillSetting.register(Abilities.AFTERIMAGE, "range", 6, 0, 64);
    private static final double BEHIND = 1.7;

    private record Image(Entity entity, long until) {
    }

    private static final List<Image> IMAGES = new ArrayList<>();

    private Afterimage() {
    }

    /** An attack just missed this player, for the first time in this dodge. */
    static void evaded(ServerPlayer player, Entity attacker) {
        if (!Abilities.has(player, Abilities.AFTERIMAGE) || !(attacker instanceof LivingEntity enemy)) {
            return;
        }
        var level = player.level();
        leaveImage(level, player);
        if (enemy.distanceTo(player) > RANGE.value() || player.isPassenger()) {
            return;
        }
        Vec3 way = enemy.position().subtract(player.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1.0E-4) {
            return;
        }
        Vec3 spot = enemy.position().add(way.normalize().scale(BEHIND + enemy.getBbWidth() / 2));
        // Only to where they could have run themselves: past no wall, and onto something to stand on.
        boolean open = level.clip(new ClipContext(player.getEyePosition(), spot.add(0, 1, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS
                && level.noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())))
                && !level.noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())).expandTowards(0, -1.2, 0));
        if (!open) {
            return;
        }
        Vec3 look = enemy.getEyePosition().subtract(spot.add(0, player.getEyeHeight(), 0));
        player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), (float) Math.toDegrees(Math.atan2(-look.x, look.z)),
                (float) Math.toDegrees(-Math.atan2(look.y, look.horizontalDistance())), false);
        player.resetFallDistance();
        level.sendParticles(ParticleTypes.POOF, spot.x, spot.y + 0.5, spot.z, 6, 0.2, 0.4, 0.2, 0.02);
    }

    private static void leaveImage(ServerLevel level, ServerPlayer player) {
        var image = new Mannequin(EntityType.MANNEQUIN, level) {
            @Override
            public boolean hurtServer(ServerLevel world, DamageSource source, float damage) {
                return false;
            }

            @Override
            public boolean isPickable() {
                return false;
            }

            @Override
            public boolean isPushable() {
                return false;
            }

            @Override
            public boolean shouldBeSaved() {
                return false;
            }
        };
        image.setNoGravity(true);
        image.setMainArm(player.getMainArm());
        for (var slot : EquipmentSlot.values()) {
            image.setItemSlot(slot, player.getItemBySlot(slot).copy());
        }
        image.setData(ModAttachments.SHADOW, new ShadowLook(
                player.getExistingData(ModAttachments.CHARACTER_APPEARANCE).orElse(CharacterAppearance.DEFAULT),
                PlayerForms.active(player).map(form -> form.id()), false));
        image.snapTo(player.position(), player.getYRot(), player.getXRot());
        image.setYBodyRot(player.yBodyRot);
        image.setYHeadRot(player.getYHeadRot());
        if (level.addFreshEntity(image)) {
            IMAGES.add(new Image(image, level.getGameTime() + LASTS.ticks()));
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        IMAGES.removeIf(image -> {
            var entity = image.entity();
            if (entity.isRemoved()) {
                return true;
            }
            if (entity.level().getGameTime() < image.until()) {
                return false;
            }
            ((ServerLevel) entity.level()).sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY(0.5), entity.getZ(), 8,
                    0.2, 0.5, 0.2, 0.01);
            entity.discard();
            return true;
        });
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        IMAGES.clear();
    }
}
