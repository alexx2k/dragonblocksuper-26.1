package com.alex2k.dragonblocksuper.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class SaibamanEntity extends Monster {
    /** How long the warning before its strong hit lasts. */
    public static final int WIND_UP_TICKS = 20;
    private static final EntityDataAccessor<Boolean> WINDING_UP =
            SynchedEntityData.defineId(SaibamanEntity.class, EntityDataSerializers.BOOLEAN);

    // Client only, for the glow.
    private int windUpTicks;

    public SaibamanEntity(EntityType<? extends SaibamanEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WINDING_UP, false);
    }

    void setWindingUp(boolean windingUp) {
        entityData.set(WINDING_UP, windingUp);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            windUpTicks = entityData.get(WINDING_UP) && isAlive() ? windUpTicks + 1 : 0;
            if (windUpTicks > 0) {
                // The body normally trails the head. Turn it with the aim, so the warning shows where the hit will go.
                yBodyRot = Mth.rotLerp(0.5F, yBodyRot, getYRot());
            }
        }
    }

    /** How far through the warning it is, from 0 to 1. For rendering. */
    public float windUpProgress(float partialTick) {
        return windUpTicks == 0 ? 0 : Math.min(1.0F, (windUpTicks + partialTick) / WIND_UP_TICKS);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SaibamanStrikeGoal(this));
        goalSelector.addGoal(2, new SaibamanKiBlastGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
}
