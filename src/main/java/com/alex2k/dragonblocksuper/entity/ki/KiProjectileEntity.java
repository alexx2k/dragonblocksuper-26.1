package com.alex2k.dragonblocksuper.entity.ki;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.move.MoveRelease;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiImpactType;
import com.alex2k.dragonblocksuper.world.BrokenGround;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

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

    /** The trim, with {@link #DISC_FLAG} for a disc. */
    private static final EntityDataAccessor<Integer> DATA_LOOK =
            SynchedEntityData.defineId(KiProjectileEntity.class, EntityDataSerializers.INT);
    private static final int DISC_FLAG = 1 << 16;
    /** Degrees per tick a disc can curve. */
    private static final double DISC_TURN = 6;

    private float damage = 1.0F;
    private int lifetime = DEFAULT_LIFETIME;
    private float knockback;
    private KiImpactType impactType = KiImpactType.DISSIPATE;
    private float blastRadius;
    private boolean spent;
    /** One of a stream, so each may hurt where vanilla would ignore hits this close together. */
    private boolean rapid;
    private @Nullable LivingEntity quarry;
    private final Set<UUID> cut = new HashSet<>();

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
        this.entityData.set(DATA_COLOUR, release.color());
        this.entityData.set(DATA_CORE, release.core());
        this.entityData.set(DATA_LOOK, release.trim().packed());
        this.entityData.set(DATA_SIZE, release.size());
        this.refreshDimensions();
    }

    public static KiProjectileEntity blast(MoveRelease release) {
        return new KiProjectileEntity(release, KiImpactType.DISSIPATE, 0.35F, 0);
    }

    public static KiProjectileEntity bomb(MoveRelease release, float blastRadius) {
        return new KiProjectileEntity(release, KiImpactType.EXPLODE, 0, blastRadius);
    }

    public static KiProjectileEntity rapid(MoveRelease release, float damage) {
        var bolt = new KiProjectileEntity(release, KiImpactType.DISSIPATE, 0.08F, 0);
        bolt.damage = damage;
        bolt.rapid = true;
        return bolt;
    }

    /** @param quarry who it curves after, or null to fly straight */
    public static KiProjectileEntity disc(MoveRelease release, @Nullable LivingEntity quarry) {
        var disc = new KiProjectileEntity(release, KiImpactType.DISSIPATE, 0.25F, 0);
        disc.entityData.set(DATA_LOOK, release.trim().packed() | DISC_FLAG);
        disc.refreshDimensions();
        disc.quarry = quarry;
        return disc;
    }

    /** A harmless one from a teacher, to be watched: a blast, a bomb or a disc. */
    public static KiProjectileEntity shown(ServerLevel level, LivingEntity owner, MoveStyle style, float size, int color) {
        var shown = new KiProjectileEntity(ModEntities.KI_PROJECTILE.get(), level);
        shown.setOwner(owner);
        shown.damage = 0;
        if (style == MoveStyle.BOMB) {
            shown.impactType = KiImpactType.EXPLODE;
            shown.blastRadius = size * 3;
        }
        shown.entityData.set(DATA_COLOUR, color);
        shown.entityData.set(DATA_LOOK, MoveTrim.CLASSIC.packed() | (style == MoveStyle.DISC ? DISC_FLAG : 0));
        shown.entityData.set(DATA_SIZE, size);
        shown.refreshDimensions();
        return shown;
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
        builder.define(DATA_LOOK, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_SIZE.equals(accessor) || DATA_LOOK.equals(accessor)) {
            refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float width = getSize() * 2;
        return EntityDimensions.scalable(width, isDisc() ? 0.3F : width);
    }

    @Override
    public void tick() {
        if (quarry != null && !level().isClientSide()) {
            follow();
        }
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

    /** Curves toward its quarry, until it has cut them or lost them. */
    private void follow() {
        if (!quarry.isAlive() || quarry.level() != level() || cut.contains(quarry.getUUID())) {
            quarry = null;
            return;
        }
        Vec3 motion = getDeltaMovement();
        double speed = motion.length();
        Vec3 way = quarry.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter()).normalize();
        double angle = Math.toDegrees(Math.acos(Math.clamp(motion.scale(1 / speed).dot(way), -1, 1)));
        if (angle > 100) {
            // It has gone past. No turning round.
            quarry = null;
        } else if (angle > 0.5) {
            double share = Math.min(1, DISC_TURN / angle);
            setDeltaMovement(motion.scale(1 / speed).lerp(way, share).normalize().scale(speed));
            needsSync = true;
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !cut.contains(entity.getUUID()) && (!(entity instanceof LivingEntity) || KiAttacks.canHit(getOwner(), entity));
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
            if (rapid) {
                target.invulnerableTime = 0;
            }
            KiAttacks.hit(level, this, getOwner(), target, damage, push);
            if (isDisc()) {
                cut.add(target.getUUID());
                level.addFreshEntity(KiBurstEntity.flare(level, target.getBoundingBox().getCenter(), 0.6F, getColour(),
                        getCore(), trim()));
                sound(level, position(), ModSounds.KI_IMPACT.get(), 0.6F);
                return;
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
                    getCore(), false, trim()));
            sound(level, middle, ModSounds.KI_EXPLOSION.get(), 1);
            if (getOwner() instanceof ServerPlayer player) {
                BrokenGround.crater(level, middle, blastRadius * 0.65F, player);
            }
        } else {
            level.addFreshEntity(KiBurstEntity.flare(level, middle, getSize() * 4, getColour(), getCore(),
                    trim()));
            sound(level, middle, ModSounds.KI_IMPACT.get(), rapid ? 0.45F : 0.7F);
        }
        discard();
    }

    private void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume,
                trim().voice().pitch() * (0.94F + 0.12F * random.nextFloat()));
    }

    public MoveTrim trim() {
        return MoveTrim.unpack(entityData.get(DATA_LOOK));
    }

    /** One of many in quick succession, each of which counts. */
    public boolean isRapid() {
        return rapid;
    }

    public boolean isDisc() {
        return (entityData.get(DATA_LOOK) & DISC_FLAG) != 0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("damage", damage);
        output.putInt("lifetime", lifetime);
        output.putInt("colour", getColour());
        output.putInt("core", getCore());
        output.putFloat("size", getSize());
        output.putInt("look", entityData.get(DATA_LOOK));
        output.putBoolean("rapid", rapid);
        output.putFloat("knockback", knockback);
        output.putString("impact_type", impactType.name());
        output.putFloat("blast_radius", blastRadius);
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
        entityData.set(DATA_COLOUR, input.getIntOr("colour", WHITE));
        entityData.set(DATA_CORE, input.getIntOr("core", WHITE));
        entityData.set(DATA_LOOK, input.getIntOr("look", 0));
        rapid = input.getBooleanOr("rapid", false);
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
