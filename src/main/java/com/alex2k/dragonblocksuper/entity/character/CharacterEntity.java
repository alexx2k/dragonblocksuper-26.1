package com.alex2k.dragonblocksuper.entity.character;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A story character. By itself it only stands and looks around: it has no quests, drops, attacks or wandering. */
public class CharacterEntity extends PathfinderMob implements AnimatedCharacter {
    private static final EntityDataAccessor<Integer> FORM =
            SynchedEntityData.defineId(CharacterEntity.class, EntityDataSerializers.INT);
    /** The action being played, or empty. The server clears it so that players arriving later do not see it again. */
    private static final EntityDataAccessor<String> ACTION =
            SynchedEntityData.defineId(CharacterEntity.class, EntityDataSerializers.STRING);
    /** When a change of form without its own animation swaps bodies in a puff of smoke. */
    public static final int PUFF_TICK = 7;

    private final CharacterKind kind;
    private final CharacterMotion motion = new CharacterMotion();
    private int actionTicksLeft;

    public CharacterEntity(EntityType<? extends CharacterEntity> type, Level level, CharacterKind kind) {
        super(type, level);
        this.kind = kind;
        refreshDimensions();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FORM, 0);
        builder.define(ACTION, "");
    }

    @Override
    public CharacterKind kind() {
        return kind;
    }

    @Override
    public CharacterMotion motion() {
        return motion;
    }

    public int formIndex() {
        return entityData.get(FORM);
    }

    public CharacterKind.Form form() {
        return kind.form(formIndex());
    }

    /** Server side. Returns false if this character has no such form. */
    public boolean setForm(String name) {
        int index = kind.find(name);
        if (index < 0) {
            return false;
        }
        entityData.set(ACTION, "");
        entityData.set(FORM, index);
        return true;
    }

    /** Server side: shows an action to everyone nearby. Returns false if the current form does not know it. */
    public boolean play(String action) {
        Integer ticks = form().actions().get(action);
        if (ticks == null) {
            return false;
        }
        // Clearing it first makes the same action start over.
        entityData.set(ACTION, "");
        entityData.set(ACTION, action);
        actionTicksLeft = ticks;
        return true;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (FORM.equals(accessor)) {
            refreshDimensions();
        } else if (ACTION.equals(accessor) && level().isClientSide() && tickCount > 0) {
            String action = entityData.get(ACTION);
            if (!action.isEmpty()) {
                motion.play(form(), action);
            }
        }
    }

    /** An attack made by the game's own rules shows as a punch, unless something bigger is going on. */
    @Override
    public void swing(InteractionHand hand, boolean sendToSwingingEntity) {
        super.swing(hand, sendToSwingingEntity);
        if (level().isClientSide() && (!motion.isBusy() || motion.isPlaying(CharacterKind.PUNCH))) {
            motion.play(form(), CharacterKind.PUNCH);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            motion.tick(this, formIndex());
            if (motion.formTicks(0) == PUFF_TICK && kind != CharacterKind.MASTER_ROSHI) {
                puff();
            }
        } else if (actionTicksLeft > 0 && --actionTicksLeft == 0) {
            entityData.set(ACTION, "");
        }
    }

    private void puff() {
        for (int i = 0; i < 12 + 10 * getBbWidth() * getBbHeight(); i++) {
            level().addParticle(ParticleTypes.POOF, getRandomX(0.7), getRandomY(), getRandomZ(0.7),
                    random.nextGaussian() * 0.03, random.nextGaussian() * 0.03, random.nextGaussian() * 0.03);
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        // The constructor of Entity asks before the kind is known.
        if (kind == null || form().width() == 0) {
            return super.getDefaultDimensions(pose);
        }
        return EntityDimensions.scalable(form().width(), form().height()).withEyeHeight(form().eyes());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("form", form().name());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        setForm(input.getStringOr("form", ""));
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }
}
