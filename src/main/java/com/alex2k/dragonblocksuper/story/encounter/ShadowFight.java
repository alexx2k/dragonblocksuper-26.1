package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.form.FormTraining;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/**
 * The player against themselves. The shadow looks like them, takes as many blows as they would need for someone just as
 * strong, and steps behind them when they least like it.
 */
final class ShadowFight extends Encounter {
    private enum Act { APPROACH, COMBO, BACK_OFF, VANISH }

    private static final DustParticleOptions DARK = new DustParticleOptions(0x2A2440, 1.6F);
    private static final int EVEN_BLOWS = 14;
    private static final float LEAST_HEALTH = 40;
    private static final float LARGEST_HIT = 0.12F;
    private static final int COMBO_GAP = 11;
    private static final double REACH = 2.5;
    private static final double SPEED = 0.25;
    private static final int VANISH_WARNING = 16;
    private static final float BLOW = 2.2F;

    private final ServerBossEvent bar;
    private Mannequin shadow;
    private ServerPlayer self;
    private float health;
    private float maxHealth;
    private Act act = Act.APPROACH;
    private int since;
    private int vanishAt = 90;
    private int nextHit;
    private int side = 1;

    ShadowFight(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
        bar = new ServerBossEvent(Mth.createInsecureUUID(level.getRandom()),
                Component.translatable("challenge.dragonblocksuper.shadow"), BossEvent.BossBarColor.PURPLE,
                BossEvent.BossBarOverlay.PROGRESS);
    }

    void of(ServerPlayer player) {
        self = player;
        float blow = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        maxHealth = Math.max(LEAST_HEALTH, blow * EVEN_BLOWS) * hardness;
        health = maxHealth;
    }

    @Override
    protected void stage() {
        if (self == null || shadow != null && !shadow.isRemoved() || !level.isPositionEntityTicking(middle)) {
            return;
        }
        shadow = new Mannequin(EntityType.MANNEQUIN, level) {
            @Override
            public boolean hurtServer(ServerLevel world, DamageSource source, float damage) {
                if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                    discard();
                    return true;
                }
                if (source.getEntity() == self && hit(damage,
                        source.getDirectEntity() instanceof KiProjectileEntity bolt && bolt.isRapid())) {
                    world.broadcastDamageEvent(this, source);
                    return true;
                }
                return false;
            }

            @Override
            public boolean shouldBeSaved() {
                return false;
            }
        };
        shadow.setMainArm(self.getMainArm());
        for (var slot : EquipmentSlot.values()) {
            shadow.setItemSlot(slot, self.getItemBySlot(slot).copy());
        }
        shadow.setData(ModAttachments.SHADOW, new ShadowLook(
                self.getExistingData(ModAttachments.CHARACTER_APPEARANCE).orElse(CharacterAppearance.DEFAULT),
                PlayerForms.active(self).map(form -> form.id()), true));
        shadow.snapTo(middle.getBottomCenter(), 180, 0);
        level.addFreshEntity(shadow);
        cloud();
    }

    private void cloud() {
        level.sendParticles(DARK, shadow.getX(), shadow.getY(0.5), shadow.getZ(), 30, 0.35, 0.6, 0.35, 0);
    }

    private boolean hit(float damage, boolean rapid) {
        if (!running || succeeded || health <= 0 || !rapid && runningTicks < nextHit || !(damage > 0)
                || !Float.isFinite(damage)) {
            return false;
        }
        float before = health;
        health = Math.max(0, health - Math.min(damage, maxHealth * LARGEST_HIT));
        FormTraining.dealt(self, before - health);
        if (!rapid) {
            nextHit = runningTicks + 10;
            shadow.knockback(0.35, self.getX() - shadow.getX(), self.getZ() - shadow.getZ());
        }
        shadow.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 0.7F, 0.8F);
        level.sendParticles(ParticleTypes.CRIT, shadow.getX(), shadow.getY(0.6), shadow.getZ(), 8, 0.3, 0.3, 0.3, 0.12);
        return true;
    }

    private void next(Act what) {
        act = what;
        since = 0;
        shadow.setGlowingTag(false);
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        stage();
        if (shadow == null || shadow.isRemoved()) {
            return;
        }
        bar.setProgress(Math.clamp(health / maxHealth, 0.0F, 1.0F));
        bar.addPlayer(self);
        if (health <= 0) {
            cloud();
            shadow.playSound(SoundEvents.PLAYER_LEVELUP, 0.5F, 0.8F);
            shadow.discard();
            succeed();
            return;
        }
        if (shadow.distanceToSqr(middle.getCenter()) > 30 * 30) {
            shadow.teleportTo(self.getX() + 3, middle.getY(), self.getZ());
        }
        since++;
        Vec3 line = self.position().subtract(shadow.position()).multiply(1, 0, 1);
        double distance = line.length();
        Vec3 toward = distance < 0.01 ? new Vec3(0, 0, 1) : line.scale(1 / distance);
        face(toward);
        switch (act) {
            case APPROACH -> {
                if (since % 40 == 1) {
                    side = level.getRandom().nextBoolean() ? 1 : -1;
                }
                // Not in a straight line, like someone who knows what is coming.
                Vec3 across = new Vec3(-toward.z * side, 0, toward.x * side);
                move(distance < 6 ? toward.add(across.scale(0.6)).normalize() : toward, SPEED);
                if (runningTicks > vanishAt && distance < 9) {
                    next(Act.VANISH);
                } else if (distance < REACH - 0.3) {
                    next(Act.COMBO);
                }
            }
            case COMBO -> {
                if (distance > REACH - 0.6) {
                    move(toward, SPEED);
                }
                if (since % COMBO_GAP == 5) {
                    shadow.swing(InteractionHand.MAIN_HAND);
                }
                if (since % COMBO_GAP == 8 && distance < REACH) {
                    strike(BLOW, toward, 0.2);
                }
                if (since >= 3 * COMBO_GAP) {
                    next(Act.BACK_OFF);
                }
            }
            case BACK_OFF -> {
                move(toward.scale(-1), SPEED * 0.9);
                if (since > 22) {
                    next(Act.APPROACH);
                }
            }
            case VANISH -> vanish(toward, distance);
        }
    }

    /** Gone, and behind the player. They hear it and have a moment to turn, block or dodge. */
    private void vanish(Vec3 toward, double distance) {
        if (since == 1) {
            cloud();
            Vec3 behind = self.position().subtract(Vec3.directionFromRotation(0, self.getYRot()).scale(2));
            shadow.teleportTo(behind.x, middle.getY(), behind.z);
            cloud();
            shadow.playSound(ModSounds.DODGE_STEP.get(), 1, 0.7F);
            shadow.setGlowingTag(true);
        }
        if (since == VANISH_WARNING - 3) {
            shadow.swing(InteractionHand.MAIN_HAND);
        }
        if (since == VANISH_WARNING && distance < REACH + 0.4) {
            strike(BLOW * 1.8F, toward, 0.6);
        }
        if (since >= VANISH_WARNING + 8) {
            vanishAt = runningTicks + 110 + level.getRandom().nextInt(60);
            next(Act.BACK_OFF);
        }
    }

    private void move(Vec3 way, double speed) {
        if (shadow.onGround()) {
            shadow.setDeltaMovement(way.x * speed, shadow.getDeltaMovement().y, way.z * speed);
        }
    }

    private void face(Vec3 toward) {
        float yaw = (float) Math.toDegrees(Math.atan2(-toward.x, toward.z));
        shadow.setYRot(yaw);
        shadow.setYBodyRot(yaw);
        shadow.setYHeadRot(yaw);
    }

    /** Like a spar, blows grow with the health of whoever takes them. */
    private void strike(float damage, Vec3 toward, double push) {
        if (self.isCreative()) {
            return;
        }
        float blow = damage * Math.max(1, self.getMaxHealth() / 20) * hardness;
        if (self.hurtServer(level, level.damageSources().mobAttack(shadow), blow)) {
            self.knockback(push, -toward.x, -toward.z);
        }
    }

    @Override
    protected void pause() {
        bar.removeAllPlayers();
    }

    @Override
    protected void end(boolean won) {
        bar.removeAllPlayers();
        if (shadow != null) {
            shadow.discard();
        }
    }
}
