package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One shared circuit. Show only the next gate and only to participants. No blocks or persistent ring entities. */
final class NimbusRings extends Encounter {
    private static final List<BlockPos> COURSE = List.of(new BlockPos(0, 9, 15), new BlockPos(15, 12, 15),
            new BlockPos(19, 14, 0), new BlockPos(9, 12, -15), new BlockPos(-8, 9, -10));
    private static final DustParticleOptions GOLD = new DustParticleOptions(0xFFCF36, 2);
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static final double RADIUS = 2.5;
    private Vec3 center;
    private Vec3 side;
    private int ticks;

    NimbusRings(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
    }

    @Override
    protected void begin() {
        nextRing(middle.getCenter());
    }

    private void nextRing(Vec3 from) {
        center = middle.offset(COURSE.get(count())).getCenter();
        // Keep the entire circuit inside the shared encounter and above local trees where possible.
        while (center.y < middle.getY() + 30 && !level.noCollision(AABB.ofSize(center, 6, 7, 6))) {
            center = center.add(0, 1, 0);
        }
        if (!level.noCollision(AABB.ofSize(center, 6, 7, 6))) {
            // A cliff can exceed the height budget. Fall back to the sky above the open island.
            center = middle.getCenter().add(COURSE.get(count()).getX() / 4.0, 14 + count(),
                    COURSE.get(count()).getZ() / 4.0);
        }
        Vec3 approach = center.subtract(from).horizontal().normalize();
        side = new Vec3(approach.z, 0, -approach.x);
        ticks = 0;
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        if (participants.stream().anyMatch(this::insideRing)) {
            level.playSound(null, BlockPos.containing(center), ModSounds.STORY_QUEST_STEP.get(),
                    SoundSource.PLAYERS, 1, 1 + count() * 0.2F);
            setCount(count() + 1);
            if (count() == COURSE.size()) {
                succeed();
                return;
            }
            nextRing(center);
        }
        if (ticks++ % 6 == 0) {
            participants.forEach(this::show);
        }
    }

    private boolean insideRing(ServerPlayer player) {
        if (!(player.getVehicle() instanceof Nimbus cloud)) {
            return false;
        }
        Vec3 offset = cloud.position().add(0, 1, 0).subtract(center);
        double across = offset.dot(side);
        double depth = offset.z * side.x - offset.x * side.z;
        return Math.abs(depth) < 1 && across * across + offset.y * offset.y <= RADIUS * RADIUS;
    }

    private void show(ServerPlayer player) {
        Vec3 delta = center.subtract(player.position());
        double turns = Math.atan2(-delta.x, delta.z) / (2 * Math.PI) - player.getYRot() / 360.0;
        String arrow = ARROWS[Math.floorMod(Math.round(turns * ARROWS.length), ARROWS.length)];
        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.nimbus.ring",
                count() + 1, arrow, Math.round(delta.length()), (int) Math.floor(center.y)));
        for (int i = 0; i < 28; i++) {
            double angle = i * Math.PI / 14;
            Vec3 point = center.add(side.scale(RADIUS * Math.cos(angle))).add(0, RADIUS * Math.sin(angle), 0);
            level.sendParticles(player, i % 4 == 0 ? ParticleTypes.CLOUD : GOLD, true, true,
                    point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
    }
}
