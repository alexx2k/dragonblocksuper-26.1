package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.ServerConfig;
import com.alex2k.dragonblocksuper.entity.DragonBallEntity;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.network.WishPayload;
import com.alex2k.dragonblocksuper.party.Parties;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The search for the seven Dragon Balls after the first chapter, and the wish at its end.
 *
 * <p>Balls are not items. Each round has seven places in the world, the same for everyone in that round, and every player
 * remembers which they have found. So nobody can take another's ball, and none can be lost. A wish moves only the one who
 * made it to the next round.
 *
 * <p>A party searches as one. Everyone looks in the same places, and a ball that one member finds counts for all of them,
 * wherever they are. Shenron then comes once and grants a wish to each.
 */
public final class DragonHunt {
    /** Balls lie between these distances from the middle of the hunt. */
    private static final int NEAREST = 180;
    private static final int FARTHEST = 850;
    private static final int APART = 220;
    private static final int TRIES = 60;
    private static final double APPEAR_RANGE = 72;
    private static final int LONGEST_WISH = 20 * 90;
    /** Members of a party this close to whoever calls Shenron get their wish as well. */
    private static final double PARTY_RANGE = 48;
    private static final int SPEECH = 50;
    private static final int FAREWELL = 70;

    private record Place(int round, int stars, BlockPos at) {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("round").forGetter(Place::round),
                Codec.intRange(1, Journey.BALLS).fieldOf("stars").forGetter(Place::stars),
                BlockPos.CODEC.fieldOf("at").forGetter(Place::at)).apply(instance, Place::new));
    }

    private static final class Saved extends SavedData {
        static final Codec<Saved> CODEC = Place.CODEC.listOf().fieldOf("places").codec()
                .xmap(Saved::new, saved -> List.copyOf(saved.places));
        static final SavedDataType<Saved> TYPE =
                new SavedDataType<>(StorySites.id("dragon_hunt"), () -> new Saved(List.of()), CODEC);
        final List<Place> places;

        Saved(List<Place> places) {
            this.places = new ArrayList<>(places);
        }
    }

    /** Shenron, called by one player for everyone of their party who is there. */
    private static final class Calling {
        /** Who still has a wish. */
        final Set<UUID> waiting = new LinkedHashSet<>();
        final List<Entity> actors = new ArrayList<>();
        final ServerLevel level;
        final StoryNpc dragon;
        final ServerBossEvent sky;
        int ticks;
        /** Counts down once a wish was made or given up. */
        int leaving = -1;

        Calling(ServerLevel level, StoryNpc dragon, ServerBossEvent sky) {
            this.level = level;
            this.dragon = dragon;
            this.sky = sky;
        }
    }

    // Forgotten when the server stops.
    private static final List<Calling> CALLINGS = new ArrayList<>();
    private static final Map<Place, DragonBallEntity> LYING = new HashMap<>();

    private DragonHunt() {
    }

    /** Whether the hunt has begun for a player. */
    public static boolean isOpen(Player player) {
        return Story.progress(player).completed().contains(Story.FINALE);
    }

    private static Saved saved(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Saved.TYPE);
    }

    /** Members of the party who search as well. */
    private static List<ServerPlayer> partners(ServerPlayer player) {
        return !ServerConfig.SHARE_DRAGON_BALLS.get() ? List.of()
                : Parties.mates(player).stream().filter(mate -> isOpen(mate) && !asleep(mate)).toList();
    }

    private static boolean asleep(ServerPlayer player) {
        return player.level().getServer().overworld().getGameTime() < Journey.of(player).ballsReturn();
    }

    private static long wakeUp(ServerPlayer player) {
        return player.level().getServer().overworld().getGameTime() + ServerConfig.BALL_SLEEP_MINUTES.get() * 60L * 20;
    }

    /** Which seven places a player looks in: those of whoever in the party made the most wishes. */
    private static int round(ServerPlayer player) {
        return partners(player).stream().mapToInt(mate -> Journey.of(mate).round())
                .reduce(Journey.of(player).round(), Math::max);
    }

    /** About once a second for each player. */
    static void tick(ServerPlayer player) {
        if (Journey.of(player).ballsReturn() > wakeUp(player)) {
            // From when they slept longer.
            player.setData(ModAttachments.JOURNEY, Journey.of(player).withBallsReturn(wakeUp(player)));
        }
        var journey = Journey.of(player);
        var level = player.level().getServer().overworld();
        if (!isOpen(player) || asleep(player)) {
            if (!player.getData(ModAttachments.BALL_PLACES).isEmpty()) {
                player.setData(ModAttachments.BALL_PLACES, Map.of());
            }
            return;
        }
        var places = places(level, round(player));
        var known = new HashMap<Integer, BlockPos>();
        places.forEach(place -> known.put(place.stars(), place.at()));
        if (!known.equals(player.getData(ModAttachments.BALL_PLACES))) {
            player.setData(ModAttachments.BALL_PLACES, Map.copyOf(known));
        }
        if (player.level() != level) {
            return;
        }
        for (var place : places) {
            if (!journey.hasBall(place.stars()) && near(player, place)) {
                lay(level, place);
            }
        }
    }

    private static boolean near(ServerPlayer player, Place place) {
        double x = player.getX() - place.at().getX();
        double z = player.getZ() - place.at().getZ();
        return x * x + z * z < APPEAR_RANGE * APPEAR_RANGE;
    }

    private static void lay(ServerLevel level, Place place) {
        var ball = LYING.get(place);
        if (ball != null && !ball.isRemoved() || !level.isPositionEntityTicking(place.at())) {
            return;
        }
        // The height is only known once the land is there. It may also have changed since last time.
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place.at().getX(), place.at().getZ());
        ball = DragonBallEntity.of(level, place.stars(), place.round(),
                new Vec3(place.at().getX() + 0.5, y + 0.1, place.at().getZ() + 0.5));
        if (level.addFreshEntity(ball)) {
            LYING.put(place, ball);
        }
    }

    /** The seven places of a round, chosen the first time anyone gets to it. */
    private static List<Place> places(ServerLevel level, int round) {
        var saved = saved(level.getServer());
        var found = saved.places.stream().filter(place -> place.round() == round).toList();
        if (found.size() == Journey.BALLS) {
            return found;
        }
        saved.places.removeIf(place -> place.round() == round);
        var middle = StorySites.position(level.getServer(), StorySites.CAMP).orElse(level.getRespawnData().pos());
        var places = new ArrayList<Place>();
        for (int stars = 1; stars <= Journey.BALLS; stars++) {
            places.add(new Place(round, stars, somewhere(level, middle, places)));
        }
        saved.places.addAll(places);
        saved.setDirty();
        DragonBlockSuper.LOGGER.debug("Dragon Balls of round {}: {}", round, places);
        return List.copyOf(places);
    }

    /** Dry land by the biome's noise, which loads no chunks. */
    private static BlockPos somewhere(ServerLevel level, BlockPos middle, List<Place> others) {
        var generator = level.getChunkSource().getGenerator();
        var sampler = level.getChunkSource().randomState().sampler();
        BlockPos spot = middle;
        for (int i = 0; i < TRIES; i++) {
            float angle = level.getRandom().nextFloat() * Mth.TWO_PI;
            float distance = Mth.lerp(Mth.sqrt(level.getRandom().nextFloat()), NEAREST, FARTHEST);
            var at = new BlockPos(middle.getX() + Math.round(Mth.cos(angle) * distance), level.getSeaLevel(),
                    middle.getZ() + Math.round(Mth.sin(angle) * distance));
            if (!level.getWorldBorder().isWithinBounds(at)) {
                continue;
            }
            spot = at;
            var biome = generator.getBiomeSource().getNoiseBiome(at.getX() >> 2, at.getY() >> 2, at.getZ() >> 2, sampler);
            boolean dry = !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER);
            // Late in the search, too close together or in the sea is better than nowhere.
            if ((dry || i > TRIES * 2 / 3)
                    && (others.stream().noneMatch(other -> other.at().closerThan(at, APART)) || i > TRIES / 2)) {
                break;
            }
        }
        return spot;
    }

    /** A player reached a ball. It counts if it belongs to their round and they still need it. */
    public static void touch(ServerPlayer player, DragonBallEntity ball) {
        var journey = Journey.of(player);
        if (ball.isRemoved() || ball.round() != round(player) || journey.hasBall(ball.stars()) || !isOpen(player)
                || !player.isAlive() || player.isSpectator() || player.distanceTo(ball) > 6
                || asleep(player)) {
            return;
        }
        var level = player.level();
        level.playSound(null, ball.blockPosition(), ModSounds.DRAGON_BALL.get(), SoundSource.PLAYERS, 1, 1);
        level.sendParticles(ParticleTypes.END_ROD, ball.getX(), ball.getY() + 0.3, ball.getZ(), 16, 0.2, 0.2, 0.2, 0.06);
        ball.discard();
        found(player, ball.stars(), player);
        partners(player).stream().filter(mate -> !Journey.of(mate).hasBall(ball.stars())).forEach(mate -> {
            found(mate, ball.stars(), player);
            mate.level().playSound(null, mate.blockPosition(), ModSounds.DRAGON_BALL.get(), SoundSource.PLAYERS, 0.6F, 1);
        });
    }

    private static void found(ServerPlayer player, int stars, ServerPlayer finder) {
        var journey = Journey.of(player);
        journey = journey.withBalls(journey.balls() | 1 << stars - 1);
        player.setData(ModAttachments.JOURNEY, journey);
        Feats.grant(player, "dragon_ball");
        int count = Integer.bitCount(journey.balls());
        player.sendOverlayMessage(player == finder
                ? Component.translatable("message.dragonblocksuper.dragon_ball.found", stars, count, Journey.BALLS)
                : Component.translatable("message.dragonblocksuper.dragon_ball.found_by", finder.getDisplayName(), stars,
                        count, Journey.BALLS));
        if (journey.hasAllBalls()) {
            Feats.grant(player, "seven_balls");
            player.sendSystemMessage(Component.translatable("message.dragonblocksuper.dragon_ball.all"));
        }
    }

    // The wish

    /** The player used the radar with all seven. Needs open sky and room. */
    public static boolean call(ServerPlayer player) {
        if (!isOpen(player) || !Journey.of(player).hasAllBalls() || calling(player).isPresent()) {
            return false;
        }
        if (asleep(player)) {
            long left = Journey.of(player).ballsReturn() - player.level().getServer().overworld().getGameTime();
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.dragon_ball.asleep", Journey.minutes(left)));
            return false;
        }
        var level = player.level();
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 middle = player.position().add(ahead.scale(4));
        Vec3 place = player.position().add(ahead.scale(17));
        if (level.dimension() != Level.OVERWORLD || !level.canSeeSky(player.blockPosition().above())
                || !level.canSeeSky(BlockPos.containing(place).above(6))) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.dragon_ball.no_sky"));
            return false;
        }
        if (CALLINGS.stream().anyMatch(other -> other.level == level && player.distanceTo(other.dragon) < 64)) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.dragon_ball.already_here"));
            return false;
        }
        var dragon = (StoryNpc) ModEntities.CHARACTERS.get(CharacterKind.SHENRON).get().create(level, EntitySpawnReason.EVENT);
        if (dragon == null) {
            return false;
        }
        Vec3 spot = StorySites.standingSpot(level, BlockPos.containing(place));
        float yaw = player.getYRot() + 180;
        dragon.snapTo(spot, yaw, 0);
        dragon.setYHeadRot(yaw);
        dragon.setYBodyRot(yaw);
        // Belonging to a place, it is never saved with the world.
        dragon.settle(StorySites.id("wish"), spot);
        dragon.setBusy(true);
        dragon.setNoAi(true);
        var sky = new ServerBossEvent(Mth.createInsecureUUID(level.getRandom()), dragon.getDisplayName(),
                BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
        sky.setDarkenScreen(true);
        var calling = new Calling(level, dragon, sky);
        calling.waiting.add(player.getUUID());
        // One Shenron for the whole party, with a wish for each.
        partners(player).stream().filter(mate -> mate.level() == level && mate.distanceTo(player) < PARTY_RANGE && mate.isAlive()
                && Journey.of(mate).hasAllBalls() && calling(mate).isEmpty()).forEach(mate -> calling.waiting.add(mate.getUUID()));
        wishers(calling).forEach(wisher -> {
            sky.addPlayer(wisher);
            // Counts from now, whether or not they make a wish.
            wisher.setData(ModAttachments.JOURNEY, Journey.of(wisher).withBallsReturn(wakeUp(wisher)));
        });
        level.addFreshEntity(dragon);
        calling.actors.add(dragon);
        for (int stars = 1; stars <= Journey.BALLS; stars++) {
            double angle = Mth.TWO_PI * stars / (Journey.BALLS - 1);
            Vec3 at = stars == Journey.BALLS ? middle : middle.add(Math.cos(angle) * 0.7, 0, Math.sin(angle) * 0.7);
            var ball = DragonBallEntity.of(level, stars, -1, StorySites.standingSpot(level, BlockPos.containing(at))
                    .multiply(0, 1, 0).add(at.x, 0, at.z));
            level.addFreshEntity(ball);
            calling.actors.add(ball);
        }
        CALLINGS.add(calling);
        level.playSound(null, player.blockPosition(), ModSounds.DRAGON_ARRIVE.get(), SoundSource.PLAYERS, 1, 1);
        return true;
    }

    private static Optional<Calling> calling(Player player) {
        return CALLINGS.stream().filter(calling -> calling.leaving < 0 && calling.waiting.contains(player.getUUID())).findFirst();
    }

    private static List<ServerPlayer> wishers(Calling calling) {
        var players = calling.level.getServer().getPlayerList();
        return calling.waiting.stream().map(players::getPlayer).filter(Objects::nonNull).toList();
    }

    /** Every tick. */
    static void tick(MinecraftServer server) {
        for (var calling : List.copyOf(CALLINGS)) {
            calling.ticks++;
            if (calling.leaving < 0) {
                var wishers = wishers(calling);
                calling.waiting.removeIf(id -> wishers.stream().noneMatch(player -> player.getUUID().equals(id)
                        && player.isAlive() && player.level() == calling.level && player.distanceTo(calling.dragon) < 64));
                if (calling.waiting.isEmpty() || calling.ticks > LONGEST_WISH || calling.dragon.isRemoved()) {
                    // The balls stay with whoever found them, so they can call again once he has rested.
                    wishers(calling).forEach(player -> PacketDistributor.sendToPlayer(player, WishPayload.CLOSE));
                    calling.leaving = calling.waiting.isEmpty() ? 1 : FAREWELL;
                } else if (calling.ticks == SPEECH) {
                    calling.dragon.play("speak");
                    wishers.forEach(player -> PacketDistributor.sendToPlayer(player, WishPayload.OPEN));
                }
            } else if (--calling.leaving <= 0) {
                end(calling);
                CALLINGS.remove(calling);
                continue;
            }
            if (calling.ticks % 4 == 0) {
                calling.level.sendParticles(ParticleTypes.END_ROD, calling.dragon.getX(), calling.dragon.getY(0.35),
                        calling.dragon.getZ(), 12, 3, 4, 3, 0.1);
            }
        }
    }

    /** The client chose. Only while Shenron is waiting for this player. The others of a party still have their turn. */
    public static void choose(ServerPlayer player, int choice) {
        var calling = calling(player).orElse(null);
        if (calling == null || calling.ticks < SPEECH || !player.isAlive()
                || !Journey.of(player).hasAllBalls()) {
            return;
        }
        if (choice < 0 || choice >= Wish.values().length) {
            // Sent away without a wish.
            calling.waiting.remove(player.getUUID());
            if (calling.waiting.isEmpty()) {
                calling.leaving = FAREWELL / 2;
            }
            return;
        }
        var wish = Wish.values()[choice];
        player.setData(ModAttachments.JOURNEY, Journey.of(player).withWish(wakeUp(player)));
        player.setData(ModAttachments.BALL_PLACES, Map.of());
        calling.waiting.remove(player.getUUID());
        calling.dragon.play("speak");
        player.level().playSound(null, player.blockPosition(), ModSounds.DRAGON_WISH.get(), SoundSource.PLAYERS, 1, 1);
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.dragon_ball.granted",
                ServerConfig.BALL_SLEEP_MINUTES.get()));
        Feats.grant(player, "wish");
        wish.grant(player);
        if (!calling.waiting.isEmpty()) {
            return;
        }
        calling.leaving = FAREWELL;
        for (var actor : calling.actors) {
            if (actor instanceof DragonBallEntity) {
                calling.level.sendParticles(ParticleTypes.FIREWORK, actor.getX(), actor.getY() + 0.3, actor.getZ(),
                        14, 0.1, 1.2, 0.1, 0.12);
                actor.discard();
            }
        }
    }

    private static void end(Calling calling) {
        calling.sky.removeAllPlayers();
        if (!calling.dragon.isRemoved()) {
            calling.level.sendParticles(ParticleTypes.POOF, calling.dragon.getX(), calling.dragon.getY(0.4),
                    calling.dragon.getZ(), 90, 3, 4, 3, 0.1);
        }
        calling.actors.forEach(Entity::discard);
    }

    /**
     * For operators: which balls a player has, one bit for each. Giving some also wakes them, so they are of use at once.
     * Returns whether that changed anything.
     */
    public static boolean set(ServerPlayer player, int balls) {
        var journey = Journey.of(player);
        if (balls == journey.balls() || calling(player).isPresent()) {
            return false;
        }
        boolean more = (balls & ~journey.balls()) != 0;
        player.setData(ModAttachments.JOURNEY, more ? journey.withBalls(balls).withBallsReturn(0) : journey.withBalls(balls));
        return true;
    }

    static void clear() {
        CALLINGS.forEach(DragonHunt::end);
        CALLINGS.clear();
        LYING.clear();
    }
}
