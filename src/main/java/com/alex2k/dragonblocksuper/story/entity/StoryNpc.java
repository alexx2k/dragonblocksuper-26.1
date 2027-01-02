package com.alex2k.dragonblocksuper.story.entity;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import java.util.List;
import java.util.Map;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A friendly character. It cannot be hurt, stays at its site, and leaves talking to {@link Story}. */
public class StoryNpc extends CharacterEntity {
    public static final Identifier BULMA = id("bulma");
    public static final Identifier GOKU = id("goku");
    public static final Identifier TURTLE = id("turtle");

    /** The site this copy lives at, or nothing for an actor. Each player only sees those meant for them. */
    private static final EntityDataAccessor<String> PLACE =
            SynchedEntityData.defineId(StoryNpc.class, EntityDataSerializers.STRING);
    /** Whether an actor wears the turtle shell of its model. */
    private static final EntityDataAccessor<Boolean> SHELL =
            SynchedEntityData.defineId(StoryNpc.class, EntityDataSerializers.BOOLEAN);
    private static final double WANDER_SQUARED = 1.5 * 1.5;
    private static final double LOST_SQUARED = 20 * 20;
    private static final int PATIENCE_SECONDS = 10;

    private static final CharacterKind TURTLE_KIND = new CharacterKind("turtle",
            List.of(new CharacterKind.Form("turtle", 0, 0, 0, Map.of())));
    private static final Map<Identifier, CharacterKind> KINDS =
            Map.of(BULMA, CharacterKind.BULMA, GOKU, CharacterKind.CHILD_GOKU);

    private final Identifier npcId;
    private Identifier site;
    private Vec3 home;
    private int secondsAway;
    private boolean busy;

    /** @param npcId who this is in quest files and text keys. Several entity types may be the same character. */
    public StoryNpc(EntityType<? extends StoryNpc> type, Level level, Identifier npcId) {
        super(type, level, KINDS.getOrDefault(npcId, TURTLE_KIND));
        this.npcId = npcId;
    }

    public StoryNpc(EntityType<? extends CharacterEntity> type, Level level, CharacterKind kind) {
        super(type, level, kind);
        this.npcId = id(kind.id());
    }

    @Override
    public boolean shouldBeSaved() {
        // Placed copies come back from StorySites. Preserve existing, manually spawned characters.
        return site == null && super.shouldBeSaved();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F, 1.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    public Identifier npcId() {
        return npcId;
    }

    /** The site it belongs to, or null if it was summoned by hand. */
    public Identifier site() {
        return site;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PLACE, "");
        builder.define(SHELL, false);
    }

    /** The site it lives at. Known to clients, and null for the actors of a scene or fight. */
    public Identifier livesAt() {
        String place = entityData.get(PLACE);
        return place.isEmpty() ? null : Identifier.tryParse(place);
    }

    public boolean wearsShell() {
        return entityData.get(SHELL);
    }

    public void setShell(boolean shell) {
        entityData.set(SHELL, shell);
    }

    /** As {@link #settle}, for someone who lives there and is not just part of a scene. */
    public void moveIn(Identifier site, Vec3 home) {
        settle(site, home);
        entityData.set(PLACE, site.toString());
    }

    public void settle(Identifier site, Vec3 home) {
        this.site = site;
        this.home = home;
    }

    /** While busy, an encounter moves it around instead of it staying home. */
    public void setBusy(boolean busy) {
        this.busy = busy;
        secondsAway = 0;
        if (!busy) {
            getNavigation().stop();
        }
    }

    /** Walks back if pushed or led away, and appears there if that does not work. */
    public void keepHome() {
        double away = home == null ? 0 : distanceToSqr(home);
        if (away > LOST_SQUARED || !busy && secondsAway > PATIENCE_SECONDS) {
            teleportTo(home.x, home.y, home.z);
            secondsAway = 0;
        } else if (!busy && away > WANDER_SQUARED) {
            secondsAway++;
            getNavigation().moveTo(home.x, home.y, home.z, 0, 1.0);
        } else {
            secondsAway = 0;
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Story.interact(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // The void or /kill. It returns to its site on its own.
            discard();
            return true;
        }
        return source.getEntity() instanceof ServerPlayer player && Encounters.struck(this, player);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    /** People walk through each other, but not through a boulder. */
    @Override
    public boolean canBeCollidedWith(Entity other) {
        return kind() == CharacterKind.BOULDER;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }
}
