package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Villagers in the stands of the World Tournament, as long as somebody near is taking part. Never saved. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
final class Crowd {
    private static final int SEATED = 38;
    private static final int ROWS = 5;
    private static final double RANGE = 64;
    private static final int FROM = 51;
    private static final int UNTIL = 85;
    private static final List<Villager> SEATS = new ArrayList<>();

    private Crowd() {
    }

    /** About once a second. */
    static void tick(MinecraftServer server) {
        var ring = StorySites.position(server, StorySites.ARENA_RING).orElse(null);
        var level = server.overworld();
        boolean wanted = ring != null && level.isPositionEntityTicking(ring) && level.players().stream().anyMatch(player -> {
            int point = Cast.point(Story.progress(player), Quests::find);
            return point >= FROM && point <= UNTIL && player.distanceToSqr(ring.getCenter()) < RANGE * RANGE;
        });
        if (!wanted) {
            SEATS.forEach(Villager::discard);
            SEATS.clear();
            return;
        }
        if (SEATS.stream().anyMatch(Villager::isRemoved)) {
            SEATS.forEach(Villager::discard);
            SEATS.clear();
        }
        if (SEATS.isEmpty()) {
            sit(level, ring);
        } else if (level.getRandom().nextInt(4) == 0) {
            var voice = SEATS.get(level.getRandom().nextInt(SEATS.size()));
            level.playSound(null, voice.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 0.6F,
                    0.85F + level.getRandom().nextFloat() * 0.35F);
        }
    }

    /** The rows are those of tools/structures/papaya_island.py. */
    private static void sit(ServerLevel level, BlockPos ring) {
        var random = RandomSource.create(ring.asLong());
        var taken = new java.util.HashSet<BlockPos>();
        var types = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.VILLAGER_TYPE).listElements().toList();
        var jobs = BuiltInRegistries.VILLAGER_PROFESSION.listElements().toList();
        for (int i = 0; i < SEATED; i++) {
            int row = random.nextInt(ROWS);
            int z = random.nextInt(25) - 12;
            int x = (i % 2 == 0 ? 1 : -1) * (17 + row * 2);
            var seat = ring.offset(x, row - 1, z);
            if (x > 0 && row < 2 && Math.abs(z) < 9) {
                // Kept for the players and their friends.
                continue;
            }
            // Steps and posts.
            if (Math.abs(z) == 6 || !taken.add(seat) || !level.noCollision(EntityType.VILLAGER.getDimensions()
                    .makeBoundingBox(seat.getBottomCenter()))) {
                continue;
            }
            var guest = new Villager(EntityType.VILLAGER, level) {
                @Override
                public boolean hurtServer(ServerLevel world, DamageSource source, float damage) {
                    return false;
                }

                @Override
                public InteractionResult mobInteract(Player player, InteractionHand hand) {
                    return InteractionResult.PASS;
                }

                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            };
            guest.setVillagerData(guest.getVillagerData().withType(types.get(random.nextInt(types.size())))
                    .withProfession(jobs.get(random.nextInt(jobs.size()))));
            guest.setNoAi(true);
            float yaw = (x > 0 ? 90 : -90) + random.nextInt(31) - 15;
            guest.snapTo(seat.getBottomCenter(), yaw, 8);
            guest.setYBodyRot(yaw);
            guest.setYHeadRot(yaw);
            if (level.addFreshEntity(guest)) {
                SEATS.add(guest);
            }
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        SEATS.clear();
    }
}
