package com.alex2k.dragonblocksuper.entity.ki;

import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.move.MoveRelease;
import com.alex2k.dragonblocksuper.player.progression.TrainingRewards;
import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiImpactType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** A ball of energy in flight: a blast that hits one target, or a bomb that explodes. */
public class KiProjectileEntity extends AbstractHurtingProjectile {
    private static final int DEFAULT_LIFETIME = 60;
    private static final int WHITE = 0xFFFFFF;
    private static final float DEFAULT_SIZE = 0.2F;

    private static final EntityDataAccessor<Integer> DATA_COLOUR =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CORE =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.INT);
    /** Radius in blocks. */
    private static final EntityDataAccessor<Float> DATA_SIZE =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.FLOAT);

    private float damage = 1.0F;
    private int lifetime = DEFAULT_LIFETIME;
    private float knockback;
    private KiImpactType impactType = KiImpactType.DISSIPATE;
    private float blastRadius;
    private float training;
    private boolean spent;

    public KiProjectileEntity(EntityType<? extends KiProjectileEntity> entityType, Level level) {
        super(entityType, level);
        this.accelerationPower = 0;
    }

    /** For anything that is not a player. */
    public KiProjectileEntity(Level level, LivingEntity owner, Vec3 direction, KiProjectileTechnique technique) {
        super(ModEntities.KI_PROJECTILE.get(), owner, direction, level);
        this.accelerationPower = 0;
        this.damage = technique.damage();
        this.lifetime = technique.lifetime();
        this.knockback = technique.knockback();
        this.impactType = technique.impactType();
        this.entityData.set(DATA_COLOUR, technique.colour());
        this.setDeltaMovement(direction.normalize().scale(technique.speed()));
    }

    private KiProjectileEntity(MoveRelease release, KiImpactType impactType, float knockback, float blastRadius) {
        this(ModEntities.KI_PROJECTILE.get(), release.player().level());
        this.setOwner(release.player());
        this.damage = release.damage();
        this.knockback = knockback;
        this.impactType = impactType;
        this.blastRadius = blastRadius;
        this.training = release.trainingWeight();
        this.entityData.set(DATA_COLOUR, release.color());
        this.entityData.set(DATA_CORE, release.core());
        this.entityData.set(DATA_SIZE, release.size());
        this.refreshDimensions();
    }

    public static KiProjectileEntity blast(MoveRelease release) {
        return new KiProjectileEntity(release, KiImpactType.DISSIPATE, 0.35F, 0);
    }

    public static KiProjectileEntity bomb(MoveRelease release, float blastRadius) {
        return new KiProjectileEntity(release, KiImpactType.EXPLODE, 0, blastRadius);
    }

    /** Sends it off with its middle at the given point. */
    public void launch(Vec3 from, Vec3 direction, double speed, int lifetime) {
        this.lifetime = lifetime;
        snapTo(from.x, from.y - getBbHeight() / 2, from.z, 0, 0);
        setDeltaMovement(direction.scale(speed));
        needsSync = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_COLOUR, WHITE);
        builder.define(DATA_CORE, WHITE);
        builder.define(DATA_SIZE, DEFAULT_SIZE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_SIZE.equals(accessor)) {
            refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float width = getSize() * 2;
        return EntityDimensions.scalable(width, width);
    }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved() || !(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount >= lifetime) {
            impact(level);
        } else if (impactType == KiImpactType.EXPLODE
                && !level.getEntities(this, getBoundingBox(), this::canHitEntity).isEmpty()) {
            // Vanilla only looks along the path of the middle. A big ball should not slip past someone's shoulder.
            impact(level);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && (!(entity instanceof LivingEntity) || KiAttacks.canHit(getOwner(), entity));
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        super.onHitEntity(hitResult);
        if (!(level() instanceof ServerLevel level) || spent || isRemoved()) {
            return;
        }
        if (impactType == KiImpactType.DISSIPATE) {
            Vec3 flat = getDeltaMovement().multiply(1, 0, 1);
            Vec3 push = flat.lengthSqr() < 1.0E-4 ? Vec3.ZERO
                    : flat.normalize().scale(knockback).add(0, knockback * 0.25, 0);
            Entity target = hitResult.getEntity();
            if (KiAttacks.hit(level, this, getOwner(), target, damage, push) && training > 0
                    && target instanceof Enemy && getOwner() instanceof ServerPlayer player) {
                TrainingRewards.awardMoveHit(player, training);
            }
        }
        impact(level);
    }

    @Override
    protected void onHitBlock(BlockHitResult hitResult) {
        super.onHitBlock(hitResult);
        if (level() instanceof ServerLevel level) {
            impact(level);
        }
    }

    /** Ends in a flare of the same flames, or in an explosion that does the damage. */
    private void impact(ServerLevel level) {
        if (spent || isRemoved()) {
            return;
        }
        spent = true;
        Vec3 middle = getBoundingBox().getCenter();
        if (impactType == KiImpactType.EXPLODE) {
            level.addFreshEntity(KiBurstEntity.of(level, getOwner(), middle, blastRadius, damage, getColour(),
                    getCore(), false, training));
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GENERIC_EXPLODE.value(),
                    SoundSource.PLAYERS, 1.6F, 0.8F);
        } else {
            level.addFreshEntity(KiBurstEntity.flare(level, middle, getSize() * 4, getColour(), getCore()));
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.PLAYERS, 0.6F, 1.4F);
        }
        discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("damage", damage);
        output.putInt("lifetime", lifetime);
        output.putInt("colour", getColour());
        output.putInt("core", getCore());
        output.putFloat("size", getSize());
        output.putFloat("knockback", knockback);
        output.putString("impact_type", impactType.name());
        output.putFloat("blast_radius", blastRadius);
        output.putFloat("training", training);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        damage = input.getFloatOr("damage", 1.0F);
        lifetime = input.getIntOr("lifetime", DEFAULT_LIFETIME);
        knockback = input.getFloatOr("knockback", 0);
        impactType = KiImpactType.fromName(input.getStringOr("impact_type", KiImpactType.DISSIPATE.name()));
        blastRadius = input.getFloatOr("blast_radius", 0);
        // Older saves only had a flag for the player's own blast.
        training = input.getFloatOr("training", input.getBooleanOr("basic_ki_blast", false) ? 1 : 0);
        entityData.set(DATA_COLOUR, input.getIntOr("colour", WHITE));
        entityData.set(DATA_CORE, input.getIntOr("core", WHITE));
        entityData.set(DATA_SIZE, Math.clamp(input.getFloatOr("size", DEFAULT_SIZE), 0.05F, 8.0F));
    }

    public int getColour() {
        return entityData.get(DATA_COLOUR);
    }

    public int getCore() {
        return entityData.get(DATA_CORE);
    }

    public float getSize() {
        return entityData.get(DATA_SIZE);
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return null;
    }

    @Override
    protected float getInertia() {
        return 1.0F;
    }

    @Override
    protected float getLiquidInertia() {
        return 1.0F;
    }
}
