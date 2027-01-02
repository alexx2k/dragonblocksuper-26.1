package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A scene or task with actors of its own, who walk and leap along set paths. Places are in blocks from the middle. */
abstract class Staged extends Encounter {
    private static final DustParticleOptions MARK = new DustParticleOptions(0xFFFFFF, 1.6F);
    private static final float LEAST_HEALTH = 2;
    private static final List<Identifier> HOMES = List.of(StorySites.CAMP, StorySites.TURTLE_ROAD,
            StorySites.HOUSE, StorySites.TRAINING_ISLAND,
            StorySites.ISLAND_BOULDER, StorySites.ISLAND_BEACH, StorySites.PAPAYA_ISLAND, StorySites.ARENA_HALL);

    /** Someone on their way. A height above 0 makes it a leap. */
    private record Motion(StoryNpc npc, Vec3 from, Vec3 to, double height, int start, int length) {
    }

    protected final String name;
    protected final Identifier id;
    protected final Subtitles subtitles;
    private final List<StoryNpc> actors = new ArrayList<>();
    private final List<Motion> motions = new ArrayList<>();
    private final Set<Identifier> called = new HashSet<>();
    protected int ticks;
    private ServerBossEvent night;

    Staged(ServerLevel level, Identifier site, BlockPos middle, String name) {
        super(level, site, middle);
        this.name = name;
        id = StorySites.id(name);
        subtitles = new Subtitles(name);
    }

    protected Vec3 spot(double x, double y, double z) {
        return middle.getBottomCenter().add(x, y, z);
    }

    /** On the ground there, wherever that is. */
    protected final Vec3 ground(double x, double z) {
        Vec3 wanted = spot(x, 0, z);
        return new Vec3(wanted.x, StorySites.standingSpot(level, BlockPos.containing(wanted)).y, wanted.z);
    }

    /** @param look a form of the character, or null for its first */
    protected final StoryNpc actor(CharacterKind kind, String look, Vec3 at, Vec3 facing) {
        var npc = new StoryNpc(ArenaFight.type(kind), level, kind) {
            @Override
            public boolean hurtServer(ServerLevel world, DamageSource source, float damage) {
                if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                    discard();
                    return true;
                }
                return running && !succeeded && source.getEntity() instanceof ServerPlayer player
                        && Encounters.takesPart(player, Staged.this) && hit(this, player, source);
            }

            @Override
            protected InteractionResult mobInteract(Player player, InteractionHand hand) {
                return InteractionResult.PASS;
            }
        };
        if (look != null) {
            npc.setForm(look);
        }
        npc.snapTo(at, 0, 0);
        npc.settle(site, at);
        npc.setBusy(true);
        npc.setNoAi(true);
        face(npc, facing);
        // The same person is not also standing about somewhere near.
        Identifier who = kind == CharacterKind.CHILD_GOKU ? StoryNpc.GOKU : npc.npcId();
        if (called.add(who)) {
            HOMES.forEach(home -> StorySites.setOnStage(this, home, who, true));
        }
        level.addFreshEntity(npc);
        actors.add(npc);
        return npc;
    }

    /** A participant hit one of the actors. */
    protected boolean hit(StoryNpc npc, ServerPlayer player, DamageSource source) {
        return false;
    }

    protected static void face(StoryNpc npc, Vec3 at) {
        Vec3 way = at.subtract(npc.position());
        if (way.horizontalDistanceSqr() > 1.0E-4) {
            turn(npc, (float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        }
    }

    protected static void turn(StoryNpc npc, float yaw) {
        npc.setYRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setYHeadRot(yaw);
    }

    protected final void walk(StoryNpc npc, Vec3 to, int length) {
        face(npc, to);
        send(npc, to, 0, length);
    }

    /** Without turning, as when stepping aside, leaping at someone or being thrown. */
    protected final void send(StoryNpc npc, Vec3 to, double height, int length) {
        motions.removeIf(motion -> motion.npc() == npc);
        motions.add(new Motion(npc, npc.position(), to, height, ticks, Math.max(1, length)));
    }

    protected final void remove(StoryNpc npc) {
        poof(npc);
        actors.remove(npc);
        motions.removeIf(motion -> motion.npc() == npc);
        npc.discard();
    }

    protected final void poof(StoryNpc npc) {
        level.sendParticles(ParticleTypes.POOF, npc.getX(), npc.getY(0.5), npc.getZ(), 12, 0.25, 0.5, 0.25, 0.02);
    }

    protected final boolean lostAnActor() {
        return actors.stream().anyMatch(StoryNpc::isRemoved);
    }

    protected final List<StoryNpc> actors() {
        return actors;
    }

    /** Call once a tick. */
    protected final void advance() {
        ticks++;
        for (var motion : List.copyOf(motions)) {
            double share = Math.min(1, (ticks - motion.start()) / (double) motion.length());
            Vec3 at = motion.from().lerp(motion.to(), share).add(0, motion.height() * 4 * share * (1 - share), 0);
            motion.npc().setPos(at);
            if (share >= 1) {
                motions.remove(motion);
            }
        }
    }

    /** Darkens the sky for the participants alone. The world's clock stays as it is. */
    protected final void nightfall() {
        night = new ServerBossEvent(Mth.createInsecureUUID(level.getRandom()),
                Component.translatable("scene.dragonblocksuper.night"),
                BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        night.setDarkenScreen(true);
    }

    /** Call once a tick after {@link #nightfall}. */
    protected final void darken(List<ServerPlayer> players) {
        if (night != null) {
            players.forEach(night::addPlayer);
            List.copyOf(night.getPlayers()).stream().filter(player -> !players.contains(player)).forEach(night::removePlayer);
        }
    }

    @Override
    protected void pause() {
        if (night != null) {
            night.removeAllPlayers();
        }
    }

    /** Hurts a little, and never beats anybody. */
    protected final boolean sting(ServerPlayer player, DamageSource source, float damage) {
        return !player.isCreative() && player.getHealth() > LEAST_HEALTH
                && player.hurtServer(level, source, Math.min(damage, player.getHealth() - LEAST_HEALTH));
    }

    protected static boolean onFoot(ServerPlayer player) {
        return !player.isPassenger() && !player.getAbilities().flying && FlightMode.of(player) == FlightMode.NONE;
    }

    protected final void tell(List<ServerPlayer> players, String message, Object... values) {
        players.forEach(player -> player.sendOverlayMessage(
                Component.translatable("message.dragonblocksuper." + message, values)));
    }

    /** A column of light at the place to go to. */
    protected final void mark(ServerPlayer player, Vec3 place) {
        for (double up = 0.2; up < 5; up += 0.4) {
            level.sendParticles(player, MARK, true, true, place.x, place.y + up, place.z, 1, 0.05, 0, 0.05, 0);
        }
    }

    protected final void circle(Vec3 at, double radius, DustParticleOptions colour) {
        for (int i = 0; i < 20; i++) {
            double angle = Math.PI * i / 10;
            level.sendParticles(colour, at.x + radius * Math.cos(angle), at.y + 0.14, at.z + radius * Math.sin(angle), 1,
                    0.04, 0.04, 0.04, 0);
        }
    }

    @Override
    protected void end(boolean won) {
        pause();
        night = null;
        actors.forEach(StoryNpc::discard);
        actors.clear();
        motions.clear();
        called.forEach(who -> HOMES.forEach(home -> StorySites.setOnStage(this, home, who, false)));
        called.clear();
    }
}
