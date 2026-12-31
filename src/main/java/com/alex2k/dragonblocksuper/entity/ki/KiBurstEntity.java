package com.alex2k.dragonblocksuper.entity.ki;

import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.player.progression.TrainingRewards;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A shell of energy growing from one point: a fighter's burst, a bomb's explosion, or the flare where a blast ends. */
public class KiBurstEntity extends Entity {
    /** Ticks to reach full size. A flare is quicker. */
    public static final int GROW_TICKS = 9;
    public static final int FLARE_TICKS = 4;
    public static final int FADE_TICKS = 7;
    /** Damage left at the very edge. */
    private static final float EDGE = 0.5F;

    private static final EntityDataAccessor<Integer> DATA_COLOUR =
            SynchedEntityData.defineId(KiBurstEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CORE =
            SynchedEntityData.defineId(KiBurstEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(KiBurstEntity.class, EntityDataSerializers.FLOAT);
    /** Whether flames also run along the ground around it. */
    private static final EntityDataAccessor<Boolean> DATA_GROUND =
            SynchedEntityData.defineId(KiBurstEntity.class, EntityDataSerializers.BOOLEAN);

    private final Set<UUID> hit = new HashSet<>();
    private Entity owner;
    private float damage;
    private float training;

    public KiBurstEntity(EntityType<? extends KiBurstEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static KiBurstEntity of(ServerLevel level, Entity owner, Vec3 middle, float radius, float damage, int color,
                                   int core, boolean ground, float training) {
        var burst = new KiBurstEntity(ModEntities.KI_BURST.get(), level);
        burst.owner = owner;
        burst.damage = damage;
        burst.training = training;
        burst.entityData.set(DATA_COLOUR, color);
        burst.entityData.set(DATA_CORE, core);
        burst.entityData.set(DATA_RADIUS, radius);
        burst.entityData.set(DATA_GROUND, ground);
        burst.setPos(middle);
        return burst;
    }

    /** Only for show. */
    public static KiBurstEntity flare(ServerLevel level, Vec3 middle, float radius, int color, int core) {
        return of(level, null, middle, radius, 0, color, core, false, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_COLOUR, 0xFFFFFF);
        builder.define(DATA_CORE, 0xFFFFFF);
        builder.define(DATA_RADIUS, 1.0F);
        builder.define(DATA_GROUND, false);
    }

    public int growTicks() {
        return getRadius() < 2 ? FLARE_TICKS : GROW_TICKS;
    }

    /** How much of its full radius it has at an age in ticks. Fast at first, then slowing. */
    public float growth(float age) {
        float left = 1 - Math.clamp(age / growTicks(), 0.0F, 1.0F);
        return 1 - left * left;
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount > growTicks() + FADE_TICKS) {
            // Clients wait for the server, or a late packet would bring it back.
            if (!level().isClientSide()) {
                discard();
            }
            return;
        }
        if (damage > 0 && tickCount <= growTicks() + 1 && level() instanceof ServerLevel level) {
            sweep(level, getRadius() * growth(tickCount));
        }
    }

    /** Everyone is hit once, as the shell reaches them, unless a wall stands in between. */
    private void sweep(ServerLevel level, float radius) {
        Vec3 middle = position();
        for (Entity target : level.getEntities(this, AABB.ofSize(middle, radius * 2, radius * 2, radius * 2),
                entity -> KiAttacks.canHit(owner, entity))) {
            double distance = Math.sqrt(target.getBoundingBox().distanceToSqr(middle));
            if (distance > radius || hit.contains(target.getUUID()) || !reaches(level, middle, target)) {
                continue;
            }
            hit.add(target.getUUID());
            Vec3 away = target.getBoundingBox().getCenter().subtract(middle).multiply(1, 0, 1);
            Vec3 push = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 0.4, 0) : away.normalize().scale(0.9).add(0, 0.35, 0);
            float share = 1 - (1 - EDGE) * (float) (distance / Math.max(0.1F, getRadius()));
            if (KiAttacks.hit(level, this, owner, target, damage * share, push) && training > 0
                    && target instanceof Enemy && owner instanceof ServerPlayer player) {
                TrainingRewards.awardMoveHit(player, training);
                // Once for each use, however many were caught.
                training = 0;
            }
        }
    }

    private boolean reaches(ServerLevel level, Vec3 middle, Entity target) {
        return clear(level, middle, target.getBoundingBox().getCenter()) || clear(level, middle, target.getEyePosition());
    }

    private boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }

    public int getColour() {
        return entityData.get(DATA_COLOUR);
    }

    public int getCore() {
        return entityData.get(DATA_CORE);
    }

    public float getRadius() {
        return entityData.get(DATA_RADIUS);
    }

    public boolean alongGround() {
        return entityData.get(DATA_GROUND);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    // Gone in under a second, so never saved.
    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
