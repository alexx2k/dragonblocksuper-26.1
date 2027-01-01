package com.alex2k.dragonblocksuper.entity.ki;

import com.alex2k.dragonblocksuper.ServerConfig;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.move.BeamStruggle;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.move.MoveCast;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.move.MoveRelease;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A beam. It leaves the hands of whoever fired it, turns slowly after their aim, and passes through living things but
 * not walls. Its position is where it starts.
 */
public class KiWaveEntity extends Entity {
    public static final int FADE_TICKS = 6;
    /** Blocks per tick at the tip. */
    private static final float SPEED = 2.4F;
    /** Degrees per tick it can follow the aim. */
    private static final float TURN = 3.5F;
    private static final int HITS = 3;
    /** Vanilla ignores hits closer together than this. */
    private static final int HIT_GAP = 10;

    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLOUR =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CORE =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_WIDTH =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_LENGTH =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_FADING =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Integer> DATA_TRIM =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.INT);

    /** The wave this one is pushing against, or -1. */
    private static final EntityDataAccessor<Integer> DATA_MET =
            SynchedEntityData.defineId(KiWaveEntity.class, EntityDataSerializers.INT);

    private record Struck(int hits, int next) {
    }

    private final Map<UUID, Struck> struck = new HashMap<>();
    private ServerPlayer caster;
    private BeamStruggle.Rival rival;
    private float damage;
    private float reach;
    private int duration;
    private int fadeStart = -1;
    private float previousLength;
    private float shownLength;

    public KiWaveEntity(EntityType<? extends KiWaveEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    private static KiWaveEntity of(ServerLevel level, float width, float reach, int color, int core, int duration) {
        var wave = new KiWaveEntity(ModEntities.KI_WAVE.get(), level);
        wave.reach = reach;
        wave.duration = duration;
        wave.entityData.set(DATA_COLOUR, color);
        wave.entityData.set(DATA_CORE, core);
        wave.entityData.set(DATA_WIDTH, width);
        return wave;
    }

    public static KiWaveEntity of(MoveRelease release) {
        ServerPlayer player = release.player();
        // A half charged beam is thinner too.
        var wave = of(player.level(), release.size() * (0.6F + 0.4F * release.charge()), release.reach(),
                release.color(), release.core(), MoveStyle.WAVE.releaseTicks() - FADE_TICKS);
        wave.caster = player;
        wave.damage = release.damage();
        wave.entityData.set(DATA_OWNER, player.getId());
        wave.entityData.set(DATA_TRIM, release.trim().packed());
        wave.setRot(player.getYRot(), player.getXRot());
        wave.setPos(hands(player.getEyePosition(), player.getLookAngle()));
        wave.setOldPosAndRot();
        return wave;
    }

    /** A harmless one between two points, for scenes. */
    public static KiWaveEntity scene(ServerLevel level, Vec3 from, Vec3 to, float width, int color, int core,
                                     int duration) {
        Vec3 way = to.subtract(from);
        var wave = of(level, width, (float) way.length(), color, core, duration);
        wave.setPos(from);
        wave.setRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)),
                (float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())));
        wave.setOldPosAndRot();
        return wave;
    }

    /** One of a story fighter, which other waves can push against. */
    public KiWaveEntity of(BeamStruggle.Rival fighter) {
        rival = fighter;
        return this;
    }

    /** Where outstretched hands are for someone looking along a direction. */
    public static Vec3 hands(Vec3 eye, Vec3 look) {
        return eye.add(look.scale(0.85)).add(0, -0.3, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER, -1);
        builder.define(DATA_COLOUR, 0xFFFFFF);
        builder.define(DATA_CORE, 0xFFFFFF);
        builder.define(DATA_WIDTH, 0.4F);
        builder.define(DATA_LENGTH, 0.0F);
        builder.define(DATA_FADING, false);
        builder.define(DATA_TRIM, 0);
        builder.define(DATA_MET, -1);
    }

    @Override
    public void tick() {
        setOldPosAndRot();
        super.tick();
        if (level().isClientSide()) {
            previousLength = shownLength;
            shownLength = entityData.get(DATA_LENGTH);
            if (isFading() && fadeStart < 0) {
                fadeStart = tickCount;
            }
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (isFading()) {
            if (tickCount - fadeStart > FADE_TICKS) {
                discard();
            }
            return;
        }
        if (isStruggling()) {
            // The struggle moves it, and ends it.
            return;
        }
        MoveCast cast = caster == null ? null : MoveCasting.cast(caster);
        if (caster != null && (caster.isRemoved() || !caster.isAlive() || caster.level() != level
                || cast.phase() != MoveCast.Phase.RELEASED || cast.style() != MoveStyle.WAVE)) {
            fade();
            return;
        }
        if (tickCount >= duration) {
            fade();
            return;
        }
        if (caster != null) {
            setRot(Mth.approachDegrees(getYRot(), caster.getYRot(), TURN),
                    Mth.approach(getXRot(), caster.getXRot(), TURN));
            setPos(hands(caster.getEyePosition(), getLookAngle()));
        }
        Vec3 look = getLookAngle();
        // Measured from the eye, so hands reaching into a wall do not fire through it.
        Vec3 from = caster == null ? position() : caster.getEyePosition();
        float length = Math.min(reach, getLength() + SPEED);
        if (caster != null) {
            var wall = level.clip(new ClipContext(from, position().add(look.scale(length)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, caster));
            length = (float) Math.max(0, wall.getLocation().subtract(position()).dot(look));
        }
        entityData.set(DATA_LENGTH, length);
        if (ServerConfig.BEAM_STRUGGLES.get() && BeamStruggle.tryStart(level, this)) {
            return;
        }
        if (damage > 0) {
            strike(level, look, length);
        }
    }

    private void fade() {
        fadeStart = tickCount;
        entityData.set(DATA_FADING, true);
        if (caster != null) {
            MoveCasting.beamEnded(caster);
        }
    }

    // For the struggle of two waves

    public boolean isStruggling() {
        return entityData.get(DATA_MET) >= 0;
    }

    /** The wave it pushes against, on either side, or null. */
    public @Nullable KiWaveEntity met() {
        int id = entityData.get(DATA_MET);
        return id >= 0 && level().getEntity(id) instanceof KiWaveEntity wave ? wave : null;
    }

    public void meet(KiWaveEntity other) {
        entityData.set(DATA_MET, other.getId());
    }

    public void aim(Vec3 from, Vec3 way) {
        setPos(from);
        setRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)),
                (float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())));
    }

    public void stretch(float length) {
        entityData.set(DATA_LENGTH, length);
    }

    /** Fades out after a struggle, won or lost. */
    public void finish() {
        entityData.set(DATA_MET, -1);
        fade();
    }

    /** Whoever fired it, on the server. Null for one that is only for show. */
    public @Nullable LivingEntity fighter() {
        return caster != null ? caster : rival != null ? rival.fighter() : null;
    }

    public @Nullable ServerPlayer caster() {
        return caster;
    }

    public BeamStruggle.@Nullable Rival rival() {
        return rival;
    }

    public float damage() {
        return damage;
    }

    private void strike(ServerLevel level, Vec3 look, float length) {
        // From the fighter's chest, so someone standing right in front is not missed.
        Vec3 from = position().subtract(look.scale(0.6));
        Vec3 to = position().add(look.scale(length));
        for (Entity target : level.getEntities(this, new AABB(from, to).inflate(getWidth() + 0.3),
                entity -> KiAttacks.canHit(caster, entity))) {
            Struck before = struck.getOrDefault(target.getUUID(), new Struck(0, 0));
            AABB box = target.getBoundingBox().inflate(getWidth());
            if (before.hits() >= HITS || tickCount < before.next()
                    || !box.contains(from) && box.clip(from, to).isEmpty()) {
                continue;
            }
            struck.put(target.getUUID(), new Struck(before.hits() + 1, tickCount + HIT_GAP));
            // A shove that keeps them in the beam rather than throwing them out of it.
            Vec3 push = look.multiply(0.45, 0.2, 0.45).add(0, 0.06, 0);
            KiAttacks.hit(level, this, caster, target, damage / HITS, push);
        }
    }

    /** Who fired it, on either side, or null in a scene. */
    public Entity shooter() {
        int id = entityData.get(DATA_OWNER);
        return id < 0 ? null : level().getEntity(id);
    }

    public boolean isFading() {
        return entityData.get(DATA_FADING);
    }

    /** From 1 down to 0 while it ends. */
    public float strength(float partialTick) {
        return fadeStart < 0 ? 1 : Math.clamp(1 - (tickCount - fadeStart + partialTick) / FADE_TICKS, 0.0F, 1.0F);
    }

    public float getLength() {
        return entityData.get(DATA_LENGTH);
    }

    public float getLength(float partialTick) {
        return Mth.lerp(partialTick, previousLength, shownLength);
    }

    public float getWidth() {
        return entityData.get(DATA_WIDTH);
    }

    public MoveTrim trim() {
        return MoveTrim.unpack(entityData.get(DATA_TRIM));
    }

    public int getColour() {
        return entityData.get(DATA_COLOUR);
    }

    public int getCore() {
        return entityData.get(DATA_CORE);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    // Over in two seconds, so never saved.
    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
