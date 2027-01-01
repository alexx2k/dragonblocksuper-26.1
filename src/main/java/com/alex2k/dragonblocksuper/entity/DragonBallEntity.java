package com.alex2k.dragonblocksuper.entity;

import com.alex2k.dragonblocksuper.story.DragonHunt;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A Dragon Ball lying in the world. {@link DragonHunt} puts it there while someone who still needs it is near, and
 * knows who has found it, so it is never saved and can never be lost, burned or copied.
 */
public final class DragonBallEntity extends Entity {
    private static final EntityDataAccessor<Integer> STARS =
            SynchedEntityData.defineId(DragonBallEntity.class, EntityDataSerializers.INT);

    private int round = -1;

    public DragonBallEntity(EntityType<? extends DragonBallEntity> type, Level level) {
        super(type, level);
    }

    /** @param round whose hunt it is for, or -1 for one that only lies there to be seen */
    public static DragonBallEntity of(ServerLevel level, int stars, int round, Vec3 at) {
        var ball = new DragonBallEntity(ModEntities.DRAGON_BALL.get(), level);
        ball.entityData.set(STARS, stars);
        ball.round = round;
        ball.snapTo(at, level.getRandom().nextFloat() * 360, 0);
        return ball;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STARS, 4);
    }

    public int stars() {
        return entityData.get(STARS);
    }

    public int round() {
        return round;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) {
            applyGravity();
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().multiply(0.6, 0.98, 0.6));
        }
    }

    @Override
    protected double getDefaultGravity() {
        return isInWater() ? 0.01 : 0.05;
    }

    @Override
    public void playerTouch(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            DragonHunt.touch(serverPlayer, this);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (player instanceof ServerPlayer serverPlayer) {
            DragonHunt.touch(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
