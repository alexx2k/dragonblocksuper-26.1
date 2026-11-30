package com.alex2k.dragonblocksuper.entity;

import net.minecraft.SharedConstants;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class GokuEntity extends Mob {
    private static final int FORM_DURATION_TICKS = 30 * SharedConstants.TICKS_PER_SECOND;
    private static final EntityDataAccessor<Boolean> SUPER_SAIYAN =
            SynchedEntityData.defineId(GokuEntity.class, EntityDataSerializers.BOOLEAN);
    private long superSaiyanUntil;

    public GokuEntity(EntityType<? extends GokuEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SUPER_SAIYAN, false);
    }

    public boolean isSuperSaiyan() {
        return entityData.get(SUPER_SAIYAN);
    }

    private void setSuperSaiyanUntil(long deadline) {
        superSaiyanUntil = deadline;
        entityData.set(SUPER_SAIYAN, deadline > level().getGameTime());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hit = super.hurtServer(level, source, amount);
        if (hit && amount > 0 && source.getEntity() instanceof LivingEntity) {
            setSuperSaiyanUntil(level.getGameTime() + FORM_DURATION_TICKS);
        }
        return hit;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && isSuperSaiyan() && level().getGameTime() >= superSaiyanUntil) {
            setSuperSaiyanUntil(0L);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (isSuperSaiyan()) {
            output.putLong("super_saiyan_until", superSaiyanUntil);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setSuperSaiyanUntil(input.getLongOr("super_saiyan_until", 0L));
    }

    @Override
    public boolean isNoAi() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }
}
