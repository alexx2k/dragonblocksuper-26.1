package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.party.Duels;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.story.Challenges;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Fights in the player's own head. They sit down, close their eyes, and stand on an empty plain against their shadow or
 * someone they have beaten. Every win makes that opponent harder. Nothing that happens there follows them out.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class ImageTraining {
    public static final ResourceKey<Level> MIND = ResourceKey.create(Registries.DIMENSION, StorySites.id("mind"));
    public static final Identifier SHADOW = StorySites.id("shadow");
    /** All opponents share one allowance a day. */
    private static final Identifier PAID = StorySites.id("image_training");
    private static final Set<Identifier> OPPONENTS = Set.of(StorySites.id("spar_goku"), StorySites.id("spar_yamcha"),
            StorySites.id("spar_roshi"), StorySites.id("yamcha"), StorySites.id("pilaf_machine"), StorySites.id("great_ape"));

    public static final int SIT_TICKS = 50;
    private static final int CALM_TICKS = 100;
    private static final int START_TICKS = 50;
    private static final int AFTER_TICKS = 40;
    private static final int APART = 512;
    private static final int FLOOR = 64;
    private static final double ROOM = 44;
    private static final int SHADOW_REWARD = 50;
    private static final float BOSS_SHARE = 0.6F;
    private static final float HARDER = 0.12F;
    private static final float MORE = 0.08F;
    private static final float MOST_MORE = 2;

    /** Where a player sits while their mind is elsewhere, and how they were. Saved, in case the game stops meanwhile. */
    public record Body(ResourceKey<Level> level, Vec3 position, float yaw, float pitch, float health, int ki, int food) {
        public static final MapCodec<Body> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceKey.codec(Registries.DIMENSION).fieldOf("level").forGetter(Body::level),
                Vec3.CODEC.fieldOf("position").forGetter(Body::position),
                Codec.FLOAT.fieldOf("yaw").forGetter(Body::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(Body::pitch),
                Codec.FLOAT.fieldOf("health").forGetter(Body::health),
                Codec.INT.fieldOf("ki").forGetter(Body::ki),
                Codec.INT.fieldOf("food").forGetter(Body::food)).apply(instance, Body::new));
    }

    private static final class Session {
        private final Identifier opponent;
        private final Vec3 seat;
        private final float health;
        private int ticks;
        private int plot = -1;
        private Encounter encounter;
        private int leaving;

        private Session(Identifier opponent, ServerPlayer player) {
            this.opponent = opponent;
            seat = player.position();
            health = player.getHealth();
        }

        private BlockPos middle() {
            return new BlockPos(plot * APART, FLOOR, 0);
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private ImageTraining() {
    }

    /** Everyone who can be imagined, the shadow first. */
    public static List<Identifier> opponents() {
        var all = new java.util.ArrayList<Identifier>();
        all.add(SHADOW);
        Challenges.all().stream().map(Challenges.Challenge::encounter).filter(OPPONENTS::contains).forEach(all::add);
        return List.copyOf(all);
    }

    public static boolean isOpen(Player player, Identifier opponent) {
        return Abilities.has(player, Abilities.IMAGE_TRAINING) && (opponent.equals(SHADOW)
                || OPPONENTS.contains(opponent) && Challenges.find(opponent).filter(found -> found.isOpen(player)).isPresent());
    }

    public static boolean isIn(Player player) {
        return player.level().dimension() == MIND;
    }

    static boolean isMind(Level level) {
        return level.dimension() == MIND;
    }

    public static boolean isSitting(Player player) {
        return player.getExistingData(ModAttachments.MEDITATING).orElse(false);
    }

    /** How often this player has beaten an opponent in here. */
    public static int level(Player player, Identifier opponent) {
        return player.getExistingData(ModAttachments.IMAGE_LEVELS).orElse(Map.of()).getOrDefault(opponent, 0);
    }

    /** What the next win would pay today. */
    public static int reward(Player player, Identifier opponent) {
        int paid = Journey.of(player).paid(PAID, Challenges.day(player));
        float base = opponent.equals(SHADOW) ? SHADOW_REWARD
                : Challenges.find(opponent).map(Challenges.Challenge::reward).orElse(0) * BOSS_SHARE;
        return paid >= Challenges.PAID_WINS ? 0
                : Math.round(base * Math.min(MOST_MORE, 1 + MORE * level(player, opponent))) >> paid;
    }

    /** The player asked to sit down, or to wake up. */
    public static void choose(ServerPlayer player, Identifier opponent) {
        var session = SESSIONS.get(player.getUUID());
        if (session != null) {
            if (session.encounter == null) {
                stand(player, "stopped");
            } else {
                leave(player);
            }
            return;
        }
        if (isIn(player) || !player.isAlive() || player.isSpectator() || !isOpen(player, opponent)) {
            return;
        }
        if (!player.onGround() || player.isPassenger() || player.isInWater() || Duels.isDueling(player)
                || player.getLastHurtByMob() != null && player.tickCount - player.getLastHurtByMobTimestamp() < CALM_TICKS) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.image_training.not_calm"));
            return;
        }
        SESSIONS.put(player.getUUID(), new Session(opponent, player));
        player.setData(ModAttachments.MEDITATING, true);
        player.level().playSound(null, player.blockPosition(), ModSounds.KI_CHARGE_START.get(), SoundSource.PLAYERS, 0.5F, 0.6F);
    }

    private static void stand(ServerPlayer player, String why) {
        SESSIONS.remove(player.getUUID());
        player.setData(ModAttachments.MEDITATING, false);
        if (why != null) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.image_training." + why));
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (var player : List.copyOf(event.getServer().getPlayerList().getPlayers())) {
            var session = SESSIONS.get(player.getUUID());
            if (session == null) {
                if (isIn(player) && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                    // The game stopped while they were in here, or something else brought them.
                    wake(player);
                }
            } else if (session.encounter == null) {
                sit(event.getServer(), player, session);
            } else {
                fight(player, session);
            }
        }
    }

    private static void sit(MinecraftServer server, ServerPlayer player, Session session) {
        if (!player.isAlive() || player.position().distanceTo(session.seat) > 0.3 || player.getHealth() < session.health
                || player.isPassenger()) {
            stand(player, "stopped");
            return;
        }
        if (++session.ticks < SIT_TICKS) {
            return;
        }
        ServerLevel mind = server.getLevel(MIND);
        if (mind == null) {
            DragonBlockSuper.LOGGER.warn("The dimension {} is missing, so nobody can train there", MIND.identifier());
            stand(player, "stopped");
            return;
        }
        session.plot = IntStream.iterate(0, i -> i + 1)
                .filter(i -> SESSIONS.values().stream().noneMatch(other -> other.plot == i)).findFirst().orElse(0);
        session.ticks = 0;
        var resources = PlayerDataHelper.get(player).getResources();
        player.setData(ModAttachments.BODY, new Body(player.level().dimension(), player.position(), player.getYRot(),
                player.getXRot(), player.getHealth(), resources.getCurrentKi(), player.getFoodData().getFoodLevel()));
        player.setData(ModAttachments.MEDITATING, false);
        BlockPos middle = session.middle();
        // Whatever was left there.
        mind.getChunkAt(middle);
        player.teleportTo(mind, middle.getX() + 0.5, FLOOR, middle.getZ() - 8.5, Set.of(), 0, 0, true);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        resources.setCurrentKi(maxKi(player));
        PlayerDataSync.sync(player);
        session.encounter = session.opponent.equals(SHADOW) ? new ShadowFight(mind, SHADOW, middle)
                : Encounters.create(session.opponent, mind, middle);
        session.encounter.hardness = 1 + HARDER * level(player, session.opponent);
        if (session.encounter instanceof ShadowFight shadow) {
            shadow.of(player);
        }
        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.image_training.begin",
                Component.keybind("key.dragonblocksuper.open_character_screen")));
    }

    private static void fight(ServerPlayer player, Session session) {
        if (!isIn(player)) {
            // A command or another mod took them away. They keep what they have now.
            close(player, session, false);
            player.removeData(ModAttachments.BODY);
            return;
        }
        if (session.leaving > 0) {
            if (--session.leaving == 0) {
                leave(player);
            }
            return;
        }
        Vec3 middle = session.middle().getBottomCenter();
        if (player.position().multiply(1, 0, 1).distanceTo(middle.multiply(1, 0, 1)) > ROOM || player.getY() < FLOOR - 4) {
            // There is nowhere else to go in here.
            player.teleportTo((ServerLevel) player.level(), middle.x, FLOOR, middle.z - 8, Set.of(), player.getYRot(), player.getXRot(), false);
        }
        var encounter = session.encounter;
        encounter.emptyTicks = 0;
        if (!encounter.running) {
            encounter.stage();
            if (++session.ticks >= START_TICKS) {
                encounter.running = true;
                encounter.begin();
            }
            return;
        }
        encounter.runningTicks++;
        encounter.fight(List.of(player));
        if (encounter.succeeded) {
            won(player, session);
            session.leaving = AFTER_TICKS;
            encounter.pause();
        } else if (encounter.over) {
            lost(player);
        }
    }

    private static void won(ServerPlayer player, Session session) {
        int reward = reward(player, session.opponent);
        var levels = new HashMap<>(player.getData(ModAttachments.IMAGE_LEVELS));
        int next = levels.merge(session.opponent, 1, Integer::sum);
        player.setData(ModAttachments.IMAGE_LEVELS, Map.copyOf(levels));
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.image_training.won",
                name(session.opponent), next + 1, Challenges.time(session.encounter.runningTicks)));
        if (reward > 0) {
            player.setData(ModAttachments.JOURNEY, Journey.of(player).withPaid(PAID, Challenges.day(player)));
            int gained = AttributeProgressionService.awardTrainingPoints(player, reward);
            PlayerDataSync.sync(player);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.training_points_gained", gained));
        } else {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.challenge.no_reward"));
        }
        Feats.grant(player, "image_training");
    }

    public static Component name(Identifier opponent) {
        return Component.translatable("challenge." + opponent.getNamespace() + "." + opponent.getPath());
    }

    /** Beaten, which in here only means waking up. */
    static void lost(ServerPlayer player) {
        var session = SESSIONS.get(player.getUUID());
        if (session != null && session.encounter != null && session.leaving == 0) {
            player.sendSystemMessage(Component.translatable("message.dragonblocksuper.image_training.lost"));
            leave(player);
        }
    }

    private static void close(ServerPlayer player, Session session, boolean collect) {
        SESSIONS.remove(player.getUUID());
        session.encounter.end(false);
        if (collect) {
            // What they dropped or shot comes back with them.
            var room = new AABB(session.middle()).inflate(ROOM + 16, 64, ROOM + 16);
            for (Entity entity : player.level().getEntities(player, room)) {
                if (entity instanceof ItemEntity item) {
                    var stack = item.getItem().copy();
                    if (!player.getInventory().add(stack)) {
                        player.drop(stack, false);
                        continue;
                    }
                }
                if (!(entity instanceof Player)) {
                    entity.discard();
                }
            }
        }
    }

    private static void leave(ServerPlayer player) {
        var session = SESSIONS.get(player.getUUID());
        if (session != null) {
            close(player, session, true);
        }
        wake(player);
    }

    private static int maxKi(ServerPlayer player) {
        return PlayerStatCalculator.getMaxKi(PlayerDataHelper.get(player).getAttributes());
    }

    /** Back to the body. */
    private static void wake(ServerPlayer player) {
        var body = player.getExistingData(ModAttachments.BODY).orElse(null);
        var server = player.level().getServer();
        player.removeData(ModAttachments.BODY);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.clearFire();
        ServerLevel level = body == null ? null : server.getLevel(body.level());
        if (level == null) {
            var spawn = server.overworld().getRespawnData();
            Vec3 spot = StorySites.standingSpot(server.overworld(), spawn.pos());
            player.teleportTo(server.overworld(), spot.x, spot.y, spot.z, Set.of(), 0, 0, true);
            return;
        }
        player.teleportTo(level, body.position().x, body.position().y, body.position().z, Set.of(), body.yaw(), body.pitch(), true);
        player.setHealth(Math.clamp(body.health(), 1, player.getMaxHealth()));
        player.getFoodData().setFoodLevel(body.food());
        var resources = PlayerDataHelper.get(player).getResources();
        resources.setCurrentKi(Math.min(body.ki(), maxKi(player)));
        PlayerDataSync.sync(player);
        level.playSound(null, player.blockPosition(), ModSounds.AURA_END.get(), SoundSource.PLAYERS, 0.5F, 1.2F);
    }

    // Nothing in here is real

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void die(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isIn(player) && SESSIONS.containsKey(player.getUUID())) {
            event.setCanceled(true);
            player.setHealth(1);
            lost(player);
        }
    }

    @SubscribeEvent
    public static void afterWin(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player && isIn(player)) {
            var session = SESSIONS.get(player.getUUID());
            if (session != null && session.leaving > 0) {
                event.setNewDamage(0);
            }
        }
    }

    @SubscribeEvent
    public static void totem(LivingUseTotemEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isIn(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void dig(BlockEvent.BreakEvent event) {
        if (isIn(event.getPlayer()) && !event.getPlayer().isCreative()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void build(PlayerInteractEvent.RightClickBlock event) {
        if (isIn(event.getEntity()) && !event.getEntity().isCreative()) {
            event.setUseItem(net.minecraft.util.TriState.FALSE);
        }
    }

    @SubscribeEvent
    public static void pour(PlayerInteractEvent.RightClickItem event) {
        // Water would stay for the next fight.
        if (isIn(event.getEntity()) && !event.getEntity().isCreative() && event.getItemStack().getItem() instanceof BucketItem) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        var session = SESSIONS.remove(event.getEntity().getUUID());
        if (session != null && session.encounter != null && event.getEntity() instanceof ServerPlayer player) {
            close(player, session, true);
        }
        event.getEntity().setData(ModAttachments.MEDITATING, false);
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        SESSIONS.clear();
    }
}
