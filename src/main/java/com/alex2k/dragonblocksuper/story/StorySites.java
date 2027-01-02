package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

/**
 * The places where the story happens, all in the overworld. Each is chosen once per world, saved, and shared by
 * everyone. The characters living there are never saved: they appear when a player comes near.
 */
public final class StorySites {
    /** Close to where new players appear. */
    public static final Identifier ARRIVAL = id("arrival");
    public static final Identifier CAMP = id("camp");
    public static final Identifier TURTLE_ROAD = id("turtle_road");

    public static final Identifier HOUSE = id("kame_house");
    public static final Identifier VILLAGE = id("village");
    static final Identifier OOLONG_HOUSE = id("oolong_house");
    public static final Identifier HIDEOUT = id("hideout");
    static final Identifier MOUNTAIN = id("fire_mountain");
    /** What is left of the mountain after the Kamehameha. Elsewhere, so others still find it burning. */
    static final Identifier RUINS = id("fire_mountain_ruins");
    public static final Identifier CASTLE = id("castle");
    public static final Identifier CELL = id("castle_cell");
    /** Where the Great Ape stood. Goku and Bulma are here instead of in the cell once it is beaten. */
    public static final Identifier YARD = id("castle_yard");

    /** The way to the mainland where Launch is being chased. */
    public static final Identifier LAUNCH_ROAD = id("launch_road");
    /** Roshi's big island. Everything on it is at a fixed place, from {@link #WITHIN}. */
    public static final Identifier TRAINING_ISLAND = id("training_island");
    public static final Identifier ISLAND_JUNGLE = id("island_jungle");
    public static final Identifier ISLAND_FIELD = id("island_field");
    public static final Identifier ISLAND_TREE = id("island_tree");
    public static final Identifier ISLAND_BEACH = id("island_beach");
    public static final Identifier ISLAND_BOULDER = id("island_boulder");
    /** The square in front of the World Tournament's arena. */
    public static final Identifier PAPAYA_ISLAND = id("papaya_island");
    public static final Identifier ARENA_RING = id("arena_ring");
    public static final Identifier ARENA_HALL = id("arena_hall");
    public static final Identifier ARENA_DINNER = id("arena_dinner");

    /** Places within a building or island, in blocks from the middle of it. The same numbers are in tools/structures. */
    private static final Map<Identifier, BlockPos> WITHIN = Map.of(
            CELL, new BlockPos(0, 0, 12), YARD, BlockPos.ZERO,
            ISLAND_JUNGLE, new BlockPos(0, 0, -24), ISLAND_FIELD, new BlockPos(24, 0, 16),
            ISLAND_TREE, new BlockPos(-24, 0, 4), ISLAND_BEACH, new BlockPos(0, 0, 34),
            ISLAND_BOULDER, new BlockPos(24, 0, -8), ARENA_RING, new BlockPos(0, 2, -30),
            ARENA_HALL, new BlockPos(0, 1, -58), ARENA_DINNER, new BlockPos(20, 0, 4));

    /** Characters only exist while a player is this close. */
    private static final double RESIDENT_RANGE = 64;
    private static final int TRIES_PER_RING = 40;
    private static final int RING_GROWTH = 32;
    private static final int STRICT_TRIES = 160;
    private static final int ROOMY_TRIES = 240;
    /** From here on a small gap between trees will do. */
    private static final int MAX_TRIES = 480;
    /** Places loaded for a landmark before settling for plain ground, and places looked at for each. */
    private static final int LANDMARK_TRIES = 60;
    private static final int LANDMARK_LOOKS = 12;
    private static final int LANDMARK_GROWTH = 8;
    /** The sea can be far. */
    private static final int ISLAND_GROWTH = 24;

    private static final Map<Identifier, Site> SITES = new LinkedHashMap<>();

    static {
        register(new Site(ARRIVAL, Optional.empty(), 7, 16, false, List.of(
                character(CharacterKind.MASTER_ROSHI, 0, 0))));
        register(new Site(CAMP, Optional.empty(), 150, 220, true, List.of(
                new Resident(ModEntities.BULMA, 2, 1), new Resident(ModEntities.CHILD_GOKU, -3, 1))));
        register(new Site(TURTLE_ROAD, Optional.of(CAMP), 80, 120, false, List.of(
                new Resident(ModEntities.TURTLE, 0, 0), new Resident(ModEntities.CHILD_GOKU, -2, -1))));
        register(new Site(HOUSE, Optional.of(TURTLE_ROAD), 300, 520, false, List.of(
                character(CharacterKind.MASTER_ROSHI, 0, 0), character(CharacterKind.FLYING_NIMBUS, 3, 0),
                new Resident(ModEntities.TURTLE, -3, 1), character(CharacterKind.CHILD_CHI_CHI, -3, -2),
                new Resident(ModEntities.CHILD_GOKU, 2, 3), character(CharacterKind.KID_KRILLIN, 0, 4),
                character(CharacterKind.LAUNCH, 4, 3))));
        register(new Site(VILLAGE, Optional.of(HOUSE), 340, 600, false, List.of(
                new Resident(ModEntities.GRANDMA, -4, 2))));
        register(new Site(OOLONG_HOUSE, Optional.of(VILLAGE), 45, 90, false, List.of()));
        register(new Site(HIDEOUT, Optional.of(VILLAGE), 320, 600, false, List.of(
                new Resident(ModEntities.CAPSULE, 1, 1))));
        register(new Site(MOUNTAIN, Optional.of(HIDEOUT), 300, 500, false, List.of(
                character(CharacterKind.OX_KING, -4, 1))));
        register(new Site(RUINS, Optional.of(MOUNTAIN), 260, 460, false, List.of(
                character(CharacterKind.OX_KING, -4, 1), new Resident(ModEntities.RUBBLE, 2, -2))));
        register(new Site(CASTLE, Optional.of(MOUNTAIN), 380, 620, false, List.of()));
        register(new Site(CELL, Optional.of(CASTLE), 0, 0, false, List.of(
                new Resident(ModEntities.CHILD_GOKU, -2, 0), new Resident(ModEntities.BULMA, 2, 0))));
        register(new Site(YARD, Optional.of(CASTLE), 0, 0, false, List.of(
                new Resident(ModEntities.CHILD_GOKU, 0, 0), new Resident(ModEntities.BULMA, 2, 1))));
        register(new Site(LAUNCH_ROAD, Optional.of(HOUSE), 160, 420, false, List.of()));
        register(new Site(TRAINING_ISLAND, Optional.of(HOUSE), 220, 520, false, List.of(
                character(CharacterKind.MASTER_ROSHI, 0, 0), new Resident(ModEntities.CHILD_GOKU, 3, 2),
                character(CharacterKind.KID_KRILLIN, -3, 2), character(CharacterKind.LAUNCH, -5, -2))));
        register(within(ISLAND_JUNGLE, TRAINING_ISLAND));
        register(within(ISLAND_FIELD, TRAINING_ISLAND));
        register(within(ISLAND_TREE, TRAINING_ISLAND));
        register(within(ISLAND_BEACH, TRAINING_ISLAND, character(CharacterKind.MASTER_ROSHI, 0, 0),
                new Resident(ModEntities.CHILD_GOKU, 3, 1), character(CharacterKind.KID_KRILLIN, -3, 1)));
        register(within(ISLAND_BOULDER, TRAINING_ISLAND, character(CharacterKind.MASTER_ROSHI, 0, 3),
                new Resident(ModEntities.CHILD_GOKU, 3, 4), character(CharacterKind.KID_KRILLIN, -3, 4)));
        register(new Site(PAPAYA_ISLAND, Optional.of(TRAINING_ISLAND), 360, 700, false, List.of(
                character(CharacterKind.ANNOUNCER, 0, -3), new Resident(ModEntities.CHILD_GOKU, 4, 0),
                character(CharacterKind.KID_KRILLIN, 6, 2), character(CharacterKind.YAMCHA, -5, 4),
                new Resident(ModEntities.BULMA, -7, 2), character(CharacterKind.PUAR, -4, 6),
                character(CharacterKind.OOLONG, -8, 5), character(CharacterKind.JACKIE_CHUN, 7, -3),
                character(CharacterKind.NAM, -6, -3), character(CharacterKind.MASTER_ROSHI, 2, 6))));
        register(within(ARENA_RING, PAPAYA_ISLAND));
        register(within(ARENA_HALL, PAPAYA_ISLAND, character(CharacterKind.KID_KRILLIN, 0, 8),
                character(CharacterKind.JADE, -9, 5), character(CharacterKind.WINE, 9, 5),
                character(CharacterKind.IVORY, 9, 1)));
        register(within(ARENA_DINNER, PAPAYA_ISLAND));
    }

    private static Site within(Identifier id, Identifier whole, Resident... residents) {
        return new Site(id, Optional.of(whole), 0, 0, false, List.of(residents));
    }

    private static Resident character(CharacterKind kind, int x, int z) {
        return new Resident(ModEntities.CHARACTERS.get(kind), x, z);
    }

    // Forgotten when the server stops.
    private static final Map<Identifier, Integer> TRIES = new HashMap<>();
    private static final Set<Identifier> MOVING = new HashSet<>();
    private static final Map<Identifier, StoryNpc[]> RESIDENTS = new HashMap<>();
    /** Residents who are elsewhere for now, because they are in a fight as someone else's entity. */
    private static final Set<EntityType<?>> AWAY = new HashSet<>();
    private static final Set<Identifier> EMPTY = new HashSet<>();
    /** Characters of one site who are busy in a scene, with every scene that has them. */
    private static final Map<Person, Set<Object>> ON_STAGE = new HashMap<>();

    /**
     * @param near     the site it is measured from, or the world spawn
     * @param campfire whether a campfire is lit in the middle, once, if there is open air for it
     */
    public record Site(Identifier id, Optional<Identifier> near, int minDistance, int maxDistance, boolean campfire,
                       List<Resident> residents) {
    }

    /** A character and where it stands, in blocks from the middle of its site. */
    public record Resident(Supplier<? extends EntityType<? extends CharacterEntity>> type, int x, int z) {
        Identifier npcId() {
            return type == ModEntities.CHILD_GOKU ? StoryNpc.GOKU : BuiltInRegistries.ENTITY_TYPE.getKey(type.get());
        }
    }

    private record Person(Identifier site, Identifier npc) {
    }

    private static final class Saved extends SavedData {
        static final Codec<Saved> CODEC = Codec.unboundedMap(Identifier.CODEC, BlockPos.CODEC)
                .fieldOf("sites").codec().xmap(Saved::new, saved -> saved.positions);
        static final SavedDataType<Saved> TYPE =
                new SavedDataType<>(StorySites.id("story_sites"), () -> new Saved(Map.of()), CODEC);

        final Map<Identifier, BlockPos> positions;

        Saved(Map<Identifier, BlockPos> positions) {
            this.positions = new HashMap<>(positions);
        }
    }

    private StorySites() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }

    /** For addons too. Call it while the game loads. */
    public static void register(Site site) {
        SITES.put(site.id(), site);
    }

    private static Saved saved(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Saved.TYPE);
    }

    /** Where every site chosen so far is. */
    /** Whether a site is only a part of another, like the ring of the arena. */
    static boolean isPart(Identifier site) {
        return WITHIN.containsKey(site);
    }

    public static Map<Identifier, BlockPos> positions(MinecraftServer server) {
        return Map.copyOf(saved(server).positions);
    }

    public static Optional<BlockPos> position(MinecraftServer server, Identifier id) {
        return Optional.ofNullable(saved(server).positions.get(id));
    }

    /**
     * Older versions put a place on top of its neighbour where the woods were too thick, with two of the same
     * character side by side. Those are looked for again.
     */
    static void separate(MinecraftServer server) {
        var saved = saved(server);
        for (Identifier id : List.of(TURTLE_ROAD, LAUNCH_ROAD)) {
            Site site = SITES.get(id);
            BlockPos at = saved.positions.get(id);
            BlockPos neighbour = site.near().map(saved.positions::get).orElse(null);
            if (at != null && neighbour != null && Mth.lengthSquared(at.getX() - neighbour.getX(), at.getZ() - neighbour.getZ())
                    < Mth.square(site.minDistance() / 2)) {
                saved.positions.remove(id);
                saved.setDirty();
                MOVING.add(id);
                DragonBlockSuper.LOGGER.info("Story site {} was too close to another, and moves", id);
            }
        }
    }

    /** Places that are being looked for again, whether or not a quest needs them now. */
    static Set<Identifier> moving() {
        return MOVING;
    }

    /** Tries one spot, so that a search never holds the server up for long. Returns true once the site is chosen. */
    static boolean search(MinecraftServer server, Identifier id) {
        Site site = SITES.get(id);
        var saved = saved(server);
        if (site == null || saved.positions.containsKey(id)) {
            return false;
        }
        ServerLevel level = server.overworld();
        BlockPos from = level.getRespawnData().dimension() == level.dimension()
                ? level.getRespawnData().pos() : BlockPos.ZERO;
        if (site.near().isPresent()) {
            from = saved.positions.get(site.near().get());
            if (from == null) {
                return search(server, site.near().get());
            }
        }
        if (Landmarks.pending(id)) {
            var spot = Landmarks.poll(level, id, TRIES.get(id));
            return spot != null && choose(level, saved, site, spot);
        }
        int tries = TRIES.merge(id, 1, Integer::sum);
        if (WITHIN.containsKey(id)) {
            BlockPos there = from.offset(WITHIN.get(id));
            level.getChunk(there);
            return choose(level, saved, site, id.equals(YARD) ? from : BlockPos.containing(standingSpot(level, there)));
        }
        if (id.equals(VILLAGE) && tries == 1) {
            if (Landmarks.requestVillage(level, id, from)) {
                return false;
            }
        }
        if (Landmarks.builtSite(id) && tries <= LANDMARK_TRIES) {
            for (int look = 0; look < LANDMARK_LOOKS; look++) {
                BlockPos place = somewhere(level, from, site.minDistance(),
                        site.maxDistance() + tries * (Landmarks.isIsland(id) ? ISLAND_GROWTH : LANDMARK_GROWTH));
                if (Landmarks.request(level, site, place.getX(), place.getZ(), tries, saved.positions)) {
                    break;
                }
            }
            return false;
        }
        BlockPos place = somewhere(level, from, site.minDistance(),
                site.maxDistance() + tries / TRIES_PER_RING * RING_GROWTH);
        boolean allowed = !Landmarks.builtSite(id) || Landmarks.isApart(level, site, place, saved.positions);
        BlockPos spot = allowed ? surface(level, place.getX(), place.getZ()) : place;
        boolean roomy = tries <= ROOMY_TRIES || Landmarks.builtSite(id);
        if (!allowed || !isClear(level, spot, tries <= STRICT_TRIES ? 1 : 3, roomy ? 4 : 1)) {
            if (tries < MAX_TRIES) {
                return false;
            }
            // Nowhere suitable, as on a tiny island. Playing on the spot beats a story that never starts.
            spot = surface(level, from.getX(), from.getZ());
        }
        return choose(level, saved, site, spot);
    }

    private static BlockPos somewhere(ServerLevel level, BlockPos from, int nearest, int farthest) {
        float angle = level.getRandom().nextFloat() * Mth.TWO_PI;
        float distance = Mth.lerp(level.getRandom().nextFloat(), nearest, farthest);
        return new BlockPos(from.getX() + Math.round(Mth.cos(angle) * distance), from.getY(),
                from.getZ() + Math.round(Mth.sin(angle) * distance));
    }

    private static boolean choose(ServerLevel level, Saved saved, Site site, BlockPos spot) {
        var id = site.id();
        saved.positions.put(id, spot);
        saved.setDirty();
        TRIES.remove(id);
        MOVING.remove(id);
        if (site.campfire()) {
            lightCampfire(level, spot);
        }
        DragonBlockSuper.LOGGER.info("Story site {} is at {}", id, spot.toShortString());
        return true;
    }

    static BlockPos surface(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    /** Dry, solid and about level for four blocks around. */
    static boolean isClear(ServerLevel level, BlockPos middle, int unevenness) {
        return isClear(level, middle, unevenness, 4);
    }

    private static boolean isClear(ServerLevel level, BlockPos middle, int unevenness, int around) {
        if (!level.getWorldBorder().isWithinBounds(middle)) {
            return false;
        }
        int step = Math.max(1, around / 2);
        for (int x = -around; x <= around; x += step) {
            for (int z = -around; z <= around; z += step) {
                BlockPos spot = surface(level, middle.getX() + x, middle.getZ() + z);
                BlockPos ground = spot.below();
                if (Math.abs(spot.getY() - middle.getY()) > unevenness || ground.getY() < level.getMinY()
                        || !level.getFluidState(ground).isEmpty() || !level.getFluidState(spot).isEmpty()
                        || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                        || !hasHeadroom(level, spot)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Three blocks free of trunks and leaves, so characters can be seen and reached. */
    private static boolean hasHeadroom(ServerLevel level, BlockPos spot) {
        for (int up = 0; up < 3; up++) {
            if (!level.getBlockState(spot.above(up)).getCollisionShape(level, spot.above(up)).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Only into open air on solid ground, so nothing in the world is replaced. */
    private static void lightCampfire(ServerLevel level, BlockPos middle) {
        if (level.getBlockState(middle).is(Blocks.CAMPFIRE)) {
            return;
        }
        for (BlockPos spot : BlockPos.withinManhattan(middle, 1, 1, 1)) {
            if (level.getBlockState(spot).isAir()
                    && level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)) {
                level.setBlockAndUpdate(spot, Blocks.CAMPFIRE.defaultBlockState());
                return;
            }
        }
    }

    /** Keeps the characters of every site near a player present and at home. Runs about once a second. */
    static void tickResidents(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Crowd.tick(server);
        saved(server).positions.forEach((id, middle) -> {
            Site site = SITES.get(id);
            if (site == null || !level.isPositionEntityTicking(middle)
                    || !level.hasNearbyAlivePlayer(middle.getX(), middle.getY(), middle.getZ(), RESIDENT_RANGE)) {
                return;
            }
            var present = RESIDENTS.computeIfAbsent(id, ignored -> new StoryNpc[site.residents().size()]);
            for (int i = 0; i < present.length; i++) {
                Resident resident = site.residents().get(i);
                boolean visiting = id.equals(ARRIVAL);
                Identifier npc = resident.npcId();
                boolean personal = Cast.isPersonal(id, npc);
                boolean prop = resident.type() == ModEntities.CAPSULE || resident.type() == ModEntities.RUBBLE;
                if (EMPTY.contains(id) || ON_STAGE.containsKey(new Person(id, npc)) || (visiting || prop || personal)
                        && level.players().stream().noneMatch(player -> player.distanceToSqr(middle.getCenter())
                                <= RESIDENT_RANGE * RESIDENT_RANGE
                                && (visiting ? Story.needsFirstLesson(player)
                                        : personal ? Cast.isHere(id, npc, Story.progress(player), Quests::find)
                                        : Story.needsProp(player, id)))) {
                    if (present[i] != null) {
                        if (visiting && !present[i].isRemoved()) {
                            level.sendParticles(ParticleTypes.POOF, present[i].getX(), present[i].getY(0.5),
                                    present[i].getZ(), 16, 0.3, 0.6, 0.3, 0.02);
                        }
                        present[i].discard();
                        present[i] = null;
                    }
                    continue;
                }
                if (!visiting && AWAY.contains(resident.type().get())) {
                    if (present[i] != null) {
                        present[i].discard();
                    }
                } else if (present[i] == null || present[i].isRemoved()) {
                    present[i] = spawn(level, id, middle, resident);
                } else {
                    present[i].keepHome();
                }
            }
        });
    }

    /** While away, nobody of this type stands at any site. Call it again with false, or they never come back. */
    public static void setAway(EntityType<?> type, boolean away) {
        if (away) {
            AWAY.add(type);
            RESIDENTS.values().forEach(present -> {
                for (var npc : present) {
                    if (npc != null && npc.getType() == type) {
                        npc.discard();
                    }
                }
            });
        } else {
            AWAY.remove(type);
        }
    }

    /**
     * While on stage, a character is not also standing at its place. Call it again with false, or it never comes back.
     *
     * @param scene who asks. The character returns once no scene has it any more
     */
    public static void setOnStage(Object scene, Identifier site, Identifier npc, boolean onStage) {
        var person = new Person(site, npc);
        if (!onStage) {
            ON_STAGE.computeIfPresent(person, (who, scenes) -> {
                scenes.remove(scene);
                return scenes.isEmpty() ? null : scenes;
            });
        } else if (ON_STAGE.computeIfAbsent(person, who -> new HashSet<>()).add(scene)) {
            resident(site, npc).ifPresent(StoryNpc::discard);
        }
    }

    /** While empty, nobody who lives at a site is there. Call it again with false, or they never come back. */
    public static void setEmpty(Identifier site, boolean empty) {
        if (!empty) {
            EMPTY.remove(site);
        } else if (EMPTY.add(site)) {
            for (var npc : RESIDENTS.getOrDefault(site, new StoryNpc[0])) {
                if (npc != null) {
                    npc.discard();
                }
            }
        }
    }

    /** Puts everyone who lives at a site there at once, without waiting for the next look around. */
    public static void arrive(ServerLevel level, Identifier id) {
        Site site = SITES.get(id);
        BlockPos middle = saved(level.getServer()).positions.get(id);
        if (middle == null) {
            return;
        }
        var present = RESIDENTS.computeIfAbsent(id, ignored -> new StoryNpc[site.residents().size()]);
        for (int i = 0; i < present.length; i++) {
            if (present[i] == null || present[i].isRemoved()) {
                present[i] = spawn(level, id, middle, site.residents().get(i));
            }
        }
    }

    /** Where someone could stand under the open sky at a place, if it is dry and already loaded. */
    public static Optional<BlockPos> dryGround(ServerLevel level, int x, int z) {
        if (!level.hasChunkAt(new BlockPos(x, level.getSeaLevel(), z))) {
            return Optional.empty();
        }
        BlockPos spot = surface(level, x, z);
        return level.getFluidState(spot).isEmpty() && level.getFluidState(spot.below()).isEmpty() && hasHeadroom(level, spot)
                && level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)
                ? Optional.of(spot) : Optional.empty();
    }

    private static StoryNpc spawn(ServerLevel level, Identifier site, BlockPos middle, Resident resident) {
        if (!(resident.type().get().create(level, EntitySpawnReason.EVENT) instanceof StoryNpc npc)) {
            return null;
        }
        Vec3 home = standingSpot(level, middle.offset(resident.x(), 0, resident.z()));
        // Facing the middle, where players arrive.
        float yaw = resident.x() == 0 && resident.z() == 0 ? level.getRandom().nextFloat() * 360
                : (float) Math.toDegrees(Math.atan2(resident.x(), -resident.z()));
        npc.snapTo(home.x, home.y, home.z, yaw, 0);
        npc.setYBodyRot(yaw);
        npc.setYHeadRot(yaw);
        npc.moveIn(site, home);
        return level.addFreshEntity(npc) ? npc : null;
    }

    /** The nearest level to stand on, in case the ground has been built on or dug up since. */
    public static Vec3 standingSpot(ServerLevel level, BlockPos wanted) {
        for (int step = 0; step <= 8; step++) {
            BlockPos spot = wanted.above((step + 1) / 2 * (step % 2 == 0 ? -1 : 1));
            if (!level.getBlockState(spot.below()).getCollisionShape(level, spot.below()).isEmpty()
                    && level.getBlockState(spot).getCollisionShape(level, spot).isEmpty()
                    && level.getBlockState(spot.above()).getCollisionShape(level, spot.above()).isEmpty()) {
                return Vec3.atBottomCenterOf(spot);
            }
        }
        return Vec3.atBottomCenterOf(wanted);
    }

    /** A character at its site, if it is there right now. */
    public static Optional<StoryNpc> resident(Identifier site, Identifier npc) {
        for (StoryNpc resident : RESIDENTS.getOrDefault(site, new StoryNpc[0])) {
            if (resident != null && !resident.isRemoved() && resident.npcId().equals(npc)) {
                return Optional.of(resident);
            }
        }
        return Optional.empty();
    }

    /** Takes a player to a site. A blocked landing leaves them free to follow the radar. */
    static void bring(ServerPlayer player, Identifier site) {
        ServerLevel level = player.level();
        var destination = position(level.getServer(), site).orElse(null);
        if (destination == null || level != level.getServer().overworld()) {
            return;
        }
        level.getChunkAt(destination);
        for (BlockPos pos : BlockPos.withinManhattan(destination.offset(0, 0, 5), 3, 2, 3)) {
            BlockState floor = level.getBlockState(pos.below());
            Vec3 point = pos.getBottomCenter();
            if (floor.isFaceSturdy(level, pos.below(), Direction.UP) && level.getFluidState(pos).isEmpty()
                    && floor.isValidSpawn(level, pos.below(), EntityType.PLAYER)
                    && level.getWorldBorder().isWithinBounds(pos)
                    && level.noCollision(player, player.getBoundingBox().move(point.subtract(player.position())))) {
                player.stopRiding();
                player.teleportTo(point.x, point.y, point.z);
                player.resetFallDistance();
                return;
            }
        }
    }

    static void clear() {
        Landmarks.clear();
        TRIES.clear();
        MOVING.clear();
        RESIDENTS.clear();
        AWAY.clear();
        EMPTY.clear();
        ON_STAGE.clear();
    }
}
