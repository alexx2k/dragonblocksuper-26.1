package com.alex2k.dragonblocksuper.story.entity;

import com.alex2k.dragonblocksuper.entity.character.AnimatedCharacter;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.character.CharacterMotion;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Quest 2's bandit: slow, with one strong overhead chop that a player can simply walk away from. */
public final class BearThief extends StoryBoss implements AnimatedCharacter {
    /** How long the warning before the chop lasts. */
    public static final int WIND_UP_TICKS = 30;
    private static final int FLEE_TICKS = 60;
    private static final EntityDataAccessor<Boolean> WINDING_UP =
            SynchedEntityData.defineId(BearThief.class, EntityDataSerializers.BOOLEAN);

    // Client only, for the glow.
    private int windUpTicks;
    private final CharacterMotion motion = new CharacterMotion();
    /** How long the last warning lasted. One cut short has no chop. */
    private int windUpEndedAt;
    private int fleeTicks;

    public BearThief(EntityType<? extends BearThief> type, Level level) {
        super(type, level);
        // For show: without its own damage, his attributes alone decide how hard he hits.
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        setItemInHand(InteractionHand.MAIN_HAND, sword);
    }

    public static AttributeSupplier.Builder createAttributes() {
        // Placeholders until balancing..
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new BearChopGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16.0F));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WINDING_UP, false);
    }

    @Override
    public CharacterKind kind() {
        return CharacterKind.BEAR_THIEF;
    }

    @Override
    public CharacterMotion motion() {
        return motion;
    }

    @Override
    public boolean isArmed() {
        return !getMainHandItem().isEmpty();
    }

    @Override
    public void swing(InteractionHand hand, boolean sendToSwingingEntity) {
        super.swing(hand, sendToSwingingEntity);
        // The chop has its own movement, which began with the warning.
        if (level().isClientSide() && !motion.isPlaying("chop")) {
            motion.play(kind().form(0), CharacterKind.PUNCH);
        }
    }

    private void animate() {
        if (windUpTicks == 1) {
            motion.play(kind().form(0), "chop");
        } else if (motion.isPlaying("chop") && (!isArmed() || windUpEndedAt > 0 && windUpEndedAt < WIND_UP_TICKS - 5)) {
            motion.stop();
        }
        motion.tick(this, 0);
    }

    void setWindingUp(boolean windingUp) {
        entityData.set(WINDING_UP, windingUp);
    }

    /** How far through the warning it is, from 0 to 1. For rendering. */
    public float windUpProgress(float partialTick) {
        return windUpTicks == 0 ? 0 : Math.min(1.0F, (windUpTicks + partialTick) / WIND_UP_TICKS);
    }

    /** In Peaceful the fight still happens. The player just takes no damage there, as from any mob. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return target.canBeSeenAsEnemy();
    }

    /** Drops the sword, runs, and is gone. */
    public void flee() {
        if (fleeTicks > 0 || !(level() instanceof ServerLevel level)) {
            return;
        }
        fleeTicks = FLEE_TICKS;
        setFighting(false);
        setWindingUp(false);
        removeAllGoals(goal -> !(goal instanceof FloatGoal));
        var sword = new ItemEntity(level, getX(), getY(0.6), getZ(), getMainHandItem().copy());
        // Part of the scene only. Nobody can take it.
        sword.setNeverPickUp();
        sword.lifespan = 100;
        level.addFreshEntity(sword);
        setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        playSound(SoundEvents.VILLAGER_HURT, 1.0F, 0.6F);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            boolean windingUp = entityData.get(WINDING_UP);
            windUpEndedAt = windingUp ? 0 : windUpTicks > 0 ? windUpTicks : windUpEndedAt;
            windUpTicks = windingUp ? windUpTicks + 1 : 0;
            animate();
            if (windUpTicks > 0) {
                // The body normally trails the head. Turn it with the aim, so the warning shows where the hit goes.
                yBodyRot = Mth.rotLerp(0.5F, yBodyRot, getYRot());
            }
        } else if (fleeTicks > 0 && level() instanceof ServerLevel level) {
            run(level);
        }
    }

    private void run(ServerLevel level) {
        var player = level.getNearestPlayer(this, 32);
        if (player != null && fleeTicks % 10 == 0) {
            Vec3 away = position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(10);
            getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.7);
        }
        if (--fleeTicks == 0) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            discard();
        }
    }
}
