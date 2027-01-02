package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.story.Quest;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Something to watch, written as a list of moments. Everyone may skip it for themselves. See {@link ChapterTwoScenes}. */
final class StoryScene extends Staged {
    private static final int SKIP_AFTER = 10;
    /** The second row. Posts stand in front of the third. */
    private static final int STAND_X = 19;
    /** How far matches move towards the stand. */
    private static final double CLOSER = 5;
    private final Consumer<StoryScene> script;
    private final Map<Integer, List<Runnable>> moments = new TreeMap<>();
    private final Set<UUID> skipping = new HashSet<>();
    private int length;
    private int spoken;
    /** Whether it is played for the stand on the east side of the ring, a quarter turn from how it is written. */
    private boolean forStand;
    List<ServerPlayer> audience = List.of();

    StoryScene(ServerLevel level, Identifier site, BlockPos middle, String name, Consumer<StoryScene> script) {
        super(level, site, middle, name);
        this.script = script;
    }

    /** Something that happens at this tick. */
    void at(int tick, Runnable what) {
        moments.computeIfAbsent(tick, ignored -> new ArrayList<>()).add(what);
    }

    /** The next line of the scene's text. */
    void say(int tick) {
        int number = ++spoken;
        at(tick, () -> subtitles.say(number));
    }

    void until(int tick) {
        length = tick;
    }

    void play(int tick, StoryNpc npc, String action) {
        at(tick, () -> npc.play(action));
    }

    StoryNpc enter(CharacterKind kind, String look, Vec3 at, Vec3 facing) {
        return actor(kind, look, at, facing);
    }

    /** For a match between others: the audience sits in the stand, and sees both fighters from the side. */
    void ringside() {
        forStand = true;
        seat(STAND_X, 0, 0, 0, 1, 90);
    }

    /** One of those who watch, in the row before the audience. */
    void watcher(int number, CharacterKind kind, String look) {
        double aside = (number / 2 + 1) * 1.5 * (number % 2 == 0 ? -1 : 1);
        Vec3 seat = super.spot(STAND_X - 2, -1, aside);
        actor(kind, look, seat, spot(0, 0, aside / 3));
    }

    @Override
    protected Vec3 spot(double x, double y, double z) {
        return forStand ? super.spot(z + CLOSER, y, -x) : super.spot(x, y, z);
    }

    /** From one place of the scene to another. */
    Vec3 way(double x, double y, double z) {
        return forStand ? new Vec3(z, y, -x) : new Vec3(x, y, z);
    }

    static boolean isInStand(ServerPlayer player, BlockPos ring) {
        return player.getX() - ring.getX() > STAND_X - 4 && flat(player, ring) < 32;
    }

    private static double flat(ServerPlayer player, BlockPos ring) {
        return player.position().subtract(ring.getBottomCenter()).horizontalDistance();
    }

    /** Down to the front of the ring, where the way on begins. */
    static void leaveStand(ServerLevel level, ServerPlayer player, BlockPos ring, int number) {
        if (isInStand(player, ring)) {
            Vec3 at = StorySites.standingSpot(level, ring.offset((number + 1) / 2 * (number % 2 == 0 ? 1 : -1), -1, 10));
            player.teleportTo(level, at.x, at.y, at.z, Set.of(), 180, 0, false);
            player.resetFallDistance();
        }
    }

    /** Before the player's story moves on. What comes next in the ring brings them there itself. */
    private void seen(ServerPlayer player) {
        var next = Story.nextStep(player).orElse(null);
        if (forStand && (next == null || next.type() != Quest.Type.ENCOUNTER)) {
            leaveStand(level, player, middle, audience.indexOf(player));
        }
    }

    /** Brings the audience to where everything can be seen, beside each other along the given direction. */
    void seat(int x, int y, int z, int alongX, int alongZ, float yaw) {
        at(1, () -> {
            for (int i = 0; i < audience.size(); i++) {
                var player = audience.get(i);
                int aside = (i + 1) / 2 * (i % 2 == 0 ? 1 : -1);
                Vec3 seat = StorySites.standingSpot(level, middle.offset(x + aside * alongX, y, z + aside * alongZ));
                player.stopRiding();
                player.teleportTo(level, seat.x, seat.y, seat.z, Set.of(), yaw, 0, false);
                player.resetFallDistance();
            }
        });
    }

    void beam(Vec3 from, Vec3 to, float width, int duration) {
        level.addFreshEntity(KiWaveEntity.scene(level, from, to, width, 0x42CFFF, 0xFFFFFF, duration));
    }

    @Override
    void skip(ServerPlayer player) {
        skipping.add(player.getUUID());
    }

    @Override
    protected void begin() {
        ticks = 0;
        spoken = 0;
        moments.clear();
        script.accept(this);
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        if (lostAnActor()) {
            end(false);
            begin();
        }
        audience = participants;
        advance();
        if (ticks > SKIP_AFTER) {
            for (var player : participants) {
                if (skipping.remove(player.getUUID())) {
                    seen(player);
                    Story.encounterWon(player, id);
                }
            }
            if (participants.stream().noneMatch(player -> Story.isOnEncounter(player, id))) {
                succeed();
                return;
            }
        }
        var now = moments.remove(ticks);
        if (now != null) {
            now.forEach(Runnable::run);
        }
        darken(participants);
        subtitles.tick(participants);
        if (ticks >= length) {
            participants.forEach(this::seen);
            succeed();
        }
    }
}
