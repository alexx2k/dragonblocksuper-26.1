package com.alex2k.dragonblocksuper.entity.wild;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Lives in the world between quests. The grazer leaves people alone until hurt. {@link WildEnemy} does not. */
public class WildCreature extends CharacterEntity {
    /** Blows get stronger only through the game's own difficulty. */
    public enum Species {
        TYRANNOSAUR(CharacterKind.TYRANNOSAUR, 130, 0.27, 6, 0.9, 1.3, 40, 1.4,
                new Strike("bite", 24, 0, 7.5, 0.34, 0, 6, 8, 26, 130, 1.5),
                ModSounds.CREATURE_TYRANNOSAUR_IDLE, ModSounds.CREATURE_TYRANNOSAUR_HURT, ModSounds.CREATURE_TYRANNOSAUR_DEATH),
        RAPTOR(CharacterKind.RAPTOR, 18, 0.33, 3, 0, 1.0, 8, 0.4,
                new Strike("pounce", 16, 3, 8, 0.8, 0.36, 9, 2, 18, 110, 0.3),
                ModSounds.CREATURE_RAPTOR_IDLE, ModSounds.CREATURE_RAPTOR_HURT, ModSounds.CREATURE_RAPTOR_DEATH),
        GRAZER(CharacterKind.GRAZER, 50, 0.2, 4, 0.7, 1.1, 5, 0.8,
                new Strike("charge", 26, 3, 12, 0.6, 0, 14, 4, 24, 160, 0.6),
                ModSounds.CREATURE_GRAZER_IDLE, ModSounds.CREATURE_GRAZER_HURT, ModSounds.CREATURE_GRAZER_DEATH),
        BANDIT(CharacterKind.BANDIT, 24, 0.29, 3, 0, 0.6, 7, 0,
                new Strike("smash", 19, 0, 3.2, 0.42, 0, 4, 4, 22, 120, 0.3),
                null, () -> SoundEvents.PLAYER_HURT, () -> SoundEvents.PLAYER_DEATH),
        PATROL_ROBOT(CharacterKind.PATROL_ROBOT, 22, 0.24, 3, 0.3, 0.6, 8, 0, null,
                ModSounds.CREATURE_ROBOT_IDLE, ModSounds.CREATURE_ROBOT_HURT, ModSounds.CREATURE_ROBOT_DEATH);

        public final CharacterKind kind;
        private final double health;
        private final double speed;
        private final double damage;
        private final double steadiness;
        private final double step;
        private final int experience;
        /** How far its head reaches past its hitbox. */
        private final double reach;
        final Strike strike;
        private final Supplier<SoundEvent> idle;
        private final Supplier<SoundEvent> hurt;
        private final Supplier<SoundEvent> death;

        Species(CharacterKind kind, double health, double speed, double damage, double steadiness, double step,
                int experience, double reach, Strike strike, Supplier<SoundEvent> idle, Supplier<SoundEvent> hurt,
                Supplier<SoundEvent> death) {
            this.kind = kind;
            this.health = health;
            this.speed = speed;
            this.damage = damage;
            this.steadiness = steadiness;
            this.step = step;
            this.experience = experience;
            this.reach = reach;
            this.strike = strike;
            this.idle = idle;
            this.hurt = hurt;
            this.death = death;
        }

        public boolean hostile() {
            return this != GRAZER;
        }

        public AttributeSupplier attributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
                    .add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.KNOCKBACK_RESISTANCE, steadiness)
                    .add(Attributes.STEP_HEIGHT, step).add(Attributes.FOLLOW_RANGE, this == TYRANNOSAUR ? 30 : 22).build();
        }
    }

    /**
     * A strong attack with a warning.
     *
     * @param warning ticks to get out of the way. The aim is locked for the last few
     * @param dash    blocks a tick while striking
     * @param leap    upward speed at the start
     * @param bonus   damage on top of a normal blow
     * @param rest    ticks it stands open afterwards
     * @param width   how far past its hitbox it hits
     */
    record Strike(String action, int warning, double nearest, double farthest, double dash, double leap, int length,
                  float bonus, int rest, int cooldown, double width) {
    }

    private final Species species;

    public WildCreature(EntityType<? extends WildCreature> type, Level level, Species species) {
        super(type, level, species.kind);
        this.species = species;
        xpReward = species.experience;
        if (!level.isClientSide()) {
            addGoals();
        }
    }

    public Species species() {
        return species;
    }

    @Override
    protected void registerGoals() {
        // Entity's constructor asks before the species is known, so the goals are added after it.
    }

    private void addGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (species == Species.TYRANNOSAUR) {
            goalSelector.addGoal(1, new RoarGoal(this));
        }
        goalSelector.addGoal(2, species.strike == null ? new RobotBlastGoal(this) : new StrikeGoal(this, species.strike));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, species.hostile() ? 1.15 : 1.4, false));
        if (species == Species.GRAZER) {
            goalSelector.addGoal(4, new IdleActionGoal(this, "graze", 200));
        } else if (species == Species.PATROL_ROBOT) {
            goalSelector.addGoal(4, new IdleActionGoal(this, "scan", 160));
        } else if (species == Species.RAPTOR) {
            goalSelector.addGoal(4, new IdleActionGoal(this, "call", 400));
        }
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        if (species.hostile()) {
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }
    }

    @Override
    protected AABB getAttackBoundingBox(double horizontalExpansion) {
        AABB box = super.getAttackBoundingBox(horizontalExpansion + species.reach);
        return species == Species.TYRANNOSAUR ? box.expandTowards(0, -1, 0) : box;
    }

    /** One missed by {@link CharacterEntity}, whose people stay for good. */
    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return species.hostile();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (species == Species.TYRANNOSAUR && source.getEntity() instanceof ServerPlayer player) {
            Feats.grant(player, "tyrannosaur");
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return species.idle == null ? null : species.idle.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return species.hurt.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return species.death.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        switch (species) {
            case TYRANNOSAUR -> playSound(SoundEvents.RAVAGER_STEP, 0.9F, 0.6F);
            case GRAZER -> playSound(SoundEvents.RAVAGER_STEP, 0.4F, 1.0F);
            case PATROL_ROBOT -> playSound(SoundEvents.IRON_GOLEM_STEP, 0.35F, 1.7F);
            default -> super.playStepSound(pos, state);
        }
    }
}
