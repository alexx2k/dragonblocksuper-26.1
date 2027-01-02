package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.flight.Flight;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * A match at the World Tournament. Whoever leaves the platform or is beaten loses, and nobody dies. Flying, riding and
 * transforming are against the rules. After a defeat the match simply starts over.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class RingFight extends ArenaFight {
    private enum Special { NONE, CHARGE, KICK, DIVE, GOKU }

    /**
     * Who is fought. {@code half} is the platform from its middle to its edge in blocks, as in
     * tools/structures/papaya_island.py. {@code pushed} is how far a blow moves them, {@code strength} the damage of a
     * punch against someone with 20 health.
     */
    private enum Opponent {
        PRELIM_JADE(CharacterKind.JADE, null, "papaya_island", 5.5, 200, 1.6F, 1.15, 0.62, Special.NONE),
        PRELIM_WINE(CharacterKind.WINE, null, "papaya_island", 5.5, 75, 2.2F, 1.25, 0.18, Special.CHARGE),
        PRELIM_IVORY(CharacterKind.IVORY, null, "papaya_island", 5.5, 85, 2, 1.4, 0.18, Special.KICK),
        NAM(CharacterKind.NAM, null, "final_eight", 9.5, 115, 2F, 1.3, 0.1, Special.DIVE),
        SEMI_GOKU(CharacterKind.CHILD_GOKU, "child_goku_training_tail", "semifinals", 9.5, 135, 2.2F, 1.45, 0.08, Special.GOKU);

        final CharacterKind kind;
        final String look;
        final String quest;
        final double half;
        final int health;
        final float strength;
        final double speed;
        final double pushed;
        final Special special;

        Opponent(CharacterKind kind, String look, String quest, double half, int health, float strength, double speed,
                 double pushed, Special special) {
            this.kind = kind;
            this.look = look;
            this.quest = quest;
            this.half = half;
            this.health = health;
            this.strength = strength;
            this.speed = speed;
            this.pushed = pushed;
            this.special = special;
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private enum Act { BOW, APPROACH, COMBO, BACK_OFF, SPECIAL, DIZZY, RESTART, OVER }

    private static final int BOW_TICKS = 62;
    private static final int COMBO_GAP = 11;
    private static final int DIZZY_TICKS = 55;
    private static final int RESTART_TICKS = 45;
    private static final double REACH = 2.3;
    private static final float LEAST_HEALTH = 2;
    /** Every round won tires the opponent too, so a hard match gets easier with each attempt. */
    private static final float TIRED = 0.2F;
    private static final float MOST_TIRED = 0.3F;
    private static final int DASH_WARNING = 18;
    private static final int WAVE_WARNING = 50;

    private final Opponent opponent;
    private final Subtitles subtitles;
    private final Set<UUID> fighters = new HashSet<>();
    /** Brought down since the last tick. */
    private final Set<UUID> beaten = new HashSet<>();
    private final Map<UUID, Integer> waiting = new HashMap<>();
    private StoryNpc announcer;
    private Act act = Act.BOW;
    private int since;
    private int special = 90;
    private int specials;
    private String move = "";
    private Vec3 direction = Vec3.ZERO;
    private Vec3 target = Vec3.ZERO;
    private Vec3 from = Vec3.ZERO;
    private boolean landed;
    private int defeats;
    /** Has leapt back from over the edge. */
    private boolean caught;

    private RingFight(ServerLevel level, Identifier site, BlockPos middle, Opponent opponent) {
        super(level, site, middle, opponent.kind, opponent.id(), "ch2/" + opponent.quest, opponent.health);
        this.opponent = opponent;
        subtitles = new Subtitles(opponent.id());
    }

    static void register() {
        for (var opponent : Opponent.values()) {
            Encounters.register(ChapterFights.id(opponent.id()), new Encounters.Type(0,
                    (level, site, middle) -> new RingFight(level, site, middle, opponent)));
        }
    }

    private Identifier who() {
        return opponent.kind == CharacterKind.CHILD_GOKU ? StoryNpc.GOKU : StorySites.id(opponent.kind.id());
    }

    private void onStage(boolean there) {
        for (var home : List.of(StorySites.PAPAYA_ISLAND, StorySites.ARENA_HALL)) {
            StorySites.setOnStage(this, home, who(), there);
            StorySites.setOnStage(this, home, StorySites.id(CharacterKind.ANNOUNCER.id()), there);
        }
    }

    private Vec3 spot(double x, double z) {
        return middle.getBottomCenter().add(x, 0, z);
    }

    @Override
    protected void enter() {
        onStage(true);
        if (opponent.look != null) {
            boss.setForm(opponent.look);
        }
        announcer = actor(CharacterKind.ANNOUNCER, (int) opponent.half - 1, (int) -opponent.half + 1);
        corner();
    }

    private void corner() {
        Vec3 at = spot(0, -opponent.half * 0.45);
        boss.setNoGravity(false);
        boss.getNavigation().stop();
        boss.setDeltaMovement(Vec3.ZERO);
        boss.teleportTo(at.x, at.y, at.z);
        face(new Vec3(0, 0, 1));
    }

    @Override
    protected void left() {
        onStage(false);
    }

    /** Everyone taking part begins at the front of the platform, looking at their opponent. */
    private void bringIn(ServerPlayer player, int number) {
        fighters.add(player.getUUID());
        if (player.isPassenger()) {
            player.stopRiding();
        }
        Vec3 at = spot((number + 1) / 2 * (number % 2 == 0 ? 1.6 : -1.6), opponent.half * 0.5);
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), 180, 0, false);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;
        player.resetFallDistance();
    }

    private void next(Act what) {
        act = what;
        since = 0;
        boss.setGlowingTag(false);
    }

    @Override
    protected float largestHit() {
        return act == Act.DIZZY ? 0.15F : 0.1F;
    }

    @Override
    protected boolean acceptHit(float damage, boolean weak) {
        return act != Act.BOW && act != Act.RESTART && act != Act.OVER && !boss.isNoGravity()
                && super.acceptHit(damage, act == Act.DIZZY);
    }

    @Override
    protected void landed(ServerPlayer player) {
        // What Roshi taught with the boulder is worth something here.
        boolean heavy = player.isSprinting() && Abilities.has(player, Abilities.HEAVY_BLOW);
        Vec3 away = aim(player).scale(-(opponent.pushed + (heavy ? 0.28 : 0)));
        boss.setDeltaMovement(away.x, 0.16 + (heavy ? 0.08 : 0), away.z);
        if (heavy) {
            boss.playSound(ModSounds.KI_IMPACT.get(), 1, 0.8F);
        }
    }

    private boolean isOut(Vec3 at, double grace) {
        double edge = opponent.half + grace;
        return Math.abs(at.x - middle.getX() - 0.5) > edge || Math.abs(at.z - middle.getZ() - 0.5) > edge || at.y < middle.getY() - 0.7;
    }

    @Override
    protected void act(List<ServerPlayer> players, ServerPlayer closest) {
        subtitles.tick(players);
        for (int i = 0; i < players.size(); i++) {
            var player = players.get(i);
            if (!fighters.contains(player.getUUID())) {
                bringIn(player, i);
            }
            rules(player);
        }
        since++;
        if (act != Act.BOW && act != Act.RESTART && act != Act.OVER) {
            judge(players);
        }
        // Whoever is out for a moment is not chased.
        var target = players.stream().filter(player -> !waiting.containsKey(player.getUUID()))
                .min(java.util.Comparator.comparingDouble(boss::distanceToSqr)).orElse(closest);
        switch (act) {
            case BOW -> bow();
            case APPROACH -> approach(target);
            case COMBO -> combo(target);
            case BACK_OFF -> backOff(target);
            case SPECIAL -> special(players, target);
            case DIZZY -> {
                if (since == 1) {
                    boss.getNavigation().stop();
                }
                if (since % 6 == 0) {
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT, boss.getX(), boss.getY(1.15), boss.getZ(), 5, 0.35, 0.05, 0.35, 0);
                }
                if (since > DIZZY_TICKS) {
                    next(Act.APPROACH);
                }
            }
            case RESTART -> {
                if (since == RESTART_TICKS) {
                    for (int i = 0; i < players.size(); i++) {
                        var player = players.get(i);
                        bringIn(player, i);
                        player.setHealth(player.getMaxHealth());
                    }
                    waiting.clear();
                    health = opponent.health * Math.max(MOST_TIRED, 1 - TIRED * defeats);
                    special = ticks + 90;
                    caught = false;
                    corner();
                    next(Act.APPROACH);
                }
            }
            case OVER -> over(players);
        }
    }

    /** No flying and no changing into anything. */
    private void rules(ServerPlayer player) {
        boolean broken = false;
        if (PlayerForms.active(player).isPresent()) {
            Transformations.descend(player);
            broken = true;
        }
        if (FlightMode.of(player) != FlightMode.NONE) {
            Flight.stop(player);
            broken = true;
        }
        if (broken) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.ring.rules"));
        }
    }

    private void judge(List<ServerPlayer> players) {
        waiting.replaceAll((id, left) -> left - 1);
        for (int i = 0; i < players.size(); i++) {
            var player = players.get(i);
            Integer left = waiting.get(player.getUUID());
            if (left != null) {
                if (left <= 0) {
                    waiting.remove(player.getUUID());
                    bringIn(player, i);
                }
            } else if (beaten.contains(player.getUUID())) {
                lose(player, players, "down");
            } else if (isOut(player.position(), 0.35) && (player.onGround() || player.getY() < middle.getY() - 0.7)) {
                lose(player, players, "out");
            }
        }
        beaten.clear();
        if (act == Act.RESTART) {
            return;
        }
        if (health <= 0) {
            win(players);
        } else if (isOut(boss.position(), 0.3) && !boss.isNoGravity()) {
            if (opponent == Opponent.SEMI_GOKU || opponent == Opponent.NAM && !caught) {
                // Back before anyone has counted to one. Nam manages that once, and it costs him.
                if (!caught) {
                    health = Math.max(1, health - opponent.health * 0.15F);
                    tell(players, "caught");
                }
                caught = true;
                Vec3 at = spot(Math.clamp(boss.getX() - middle.getX() - 0.5, -6, 6), Math.clamp(boss.getZ() - middle.getZ() - 0.5, -6, 6));
                boss.teleportTo(at.x, at.y, at.z);
                boss.setDeltaMovement(Vec3.ZERO);
                boss.playSound(ModSounds.DODGE_STEP.get(), 1, 1);
            } else {
                win(players);
            }
        }
    }

    private void tell(List<ServerPlayer> players, String what) {
        players.forEach(player -> player.sendOverlayMessage(
                Component.translatable("message.dragonblocksuper.ring." + what, boss.getName())));
    }

    private void lose(ServerPlayer player, List<ServerPlayer> players, String how) {
        if (player.isCreative() && how.equals("down")) {
            return;
        }
        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.ring." + how));
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 0.8F);
        waiting.put(player.getUUID(), 60);
        player.setHealth(player.getMaxHealth());
        if (players.stream().allMatch(other -> waiting.containsKey(other.getUUID()))) {
            boss.setNoGravity(false);
            boss.getNavigation().stop();
            defeats++;
            next(Act.RESTART);
        } else {
            health = Math.min(opponent.health, health + opponent.health * 0.15F);
        }
    }

    private void win(List<ServerPlayer> players) {
        boss.setNoGravity(false);
        boss.getNavigation().stop();
        next(Act.OVER);
        if (opponent == Opponent.SEMI_GOKU) {
            subtitles.say(3);
        } else {
            boolean out = isOut(boss.position(), 0.3);
            boss.play(out ? "flung" : opponent == Opponent.PRELIM_IVORY ? "give_up" : "down");
            if (out && opponent != Opponent.PRELIM_JADE) {
                tell(players, "won");
            } else {
                subtitles.say(3);
            }
        }
        players.forEach(player -> player.setHealth(Math.max(player.getHealth(), player.getMaxHealth() * 0.6F)));
    }

    private void bow() {
        if (since == 3) {
            subtitles.say(1);
            announcer.play("declare");
        }
        if (since == 10) {
            boss.play("bow");
        }
        if (since == 34) {
            subtitles.say(2);
        }
        if (since >= BOW_TICKS) {
            next(Act.APPROACH);
            special = ticks + 70;
        }
    }

    private void approach(ServerPlayer closest) {
        pursue(closest, opponent.speed);
        double distance = boss.distanceToSqr(closest);
        if (opponent.special != Special.NONE && ticks >= special && distance < 11 * 11 && distance > 2.5 * 2.5) {
            next(Act.SPECIAL);
            move = switch (opponent.special) {
                case CHARGE -> "punch";
                case KICK -> "jump_kick";
                case DIVE -> "cross_dive";
                default -> health < opponent.health * 0.55F && specials % 3 == 2 ? "kamehameha" : specials % 3 == 1 ? "spin" : "double_kick";
            };
            specials++;
        } else if (distance < REACH * REACH) {
            next(Act.COMBO);
        }
    }

    private void combo(ServerPlayer closest) {
        boss.getLookControl().setLookAt(closest);
        int blows = opponent == Opponent.PRELIM_JADE ? 2 : 3;
        if (since % COMBO_GAP == 5) {
            boss.swing(InteractionHand.MAIN_HAND);
        }
        if (since % COMBO_GAP == 8 && boss.distanceToSqr(closest) < REACH * REACH && strike(closest, 1)) {
            Vec3 way = aim(closest);
            // The last blow of a row pushes, which matters near the edge.
            closest.knockback(since > (blows - 1) * COMBO_GAP ? 0.45 : 0.1, -way.x, -way.z);
            closest.hurtMarked = true;
        }
        if (boss.distanceToSqr(closest) > REACH * REACH) {
            pursue(closest, opponent.speed);
        }
        if (since >= blows * COMBO_GAP) {
            next(Act.BACK_OFF);
        }
    }

    /** Towards the middle rather than over the edge. */
    private void backOff(ServerPlayer closest) {
        boss.getLookControl().setLookAt(closest);
        if (since == 1) {
            double room = opponent.half - 2;
            Vec3 away = boss.position().subtract(aim(closest).scale(5)).subtract(spot(0, 0));
            Vec3 to = spot(Math.clamp(away.x, -room, room), Math.clamp(away.z, -room, room));
            boss.getNavigation().moveTo(to.x, to.y, to.z, opponent.speed);
        }
        if (since > 28) {
            next(Act.APPROACH);
        }
    }

    private void special(List<ServerPlayer> players, ServerPlayer closest) {
        switch (move) {
            case "cross_dive" -> dive(players, closest);
            case "spin" -> spin(players);
            case "kamehameha" -> wave(players, closest);
            default -> dash(players, closest);
        }
    }

    private void endSpecial(boolean dizzy) {
        special = ticks + (opponent == Opponent.SEMI_GOKU ? 85 : 120);
        next(dizzy ? Act.DIZZY : Act.BACK_OFF);
    }

    /** A marked line, then along it. */
    private void dash(List<ServerPlayer> players, ServerPlayer closest) {
        if (since == 1) {
            direction = aim(closest);
            landed = false;
            boss.getNavigation().stop();
        }
        face(direction);
        if (since <= DASH_WARNING) {
            warn(DASH_WARNING - since);
            if (since % 4 == 1) {
                line(boss.position(), direction, 6);
            }
            if (since == DASH_WARNING - 7) {
                boss.play(move);
            }
            return;
        }
        int elapsed = since - DASH_WARNING;
        if (elapsed == 1) {
            boss.playSound(ModSounds.DODGE_STEP.get(), 1, 0.9F);
        }
        // It stops short of the edge.
        boolean room = !isOut(boss.position().add(direction.scale(1.6)), 0);
        if (elapsed < 8 && room) {
            boss.setDeltaMovement(direction.x * 0.8, elapsed == 1 ? 0.24 : boss.getDeltaMovement().y, direction.z * 0.8);
        } else {
            boss.setDeltaMovement(direction.x * 0.05, boss.getDeltaMovement().y, direction.z * 0.05);
        }
        for (var player : players) {
            if (!landed && elapsed < 10 && boss.distanceToSqr(player) < 1.8 * 1.8 && strike(player, 2)) {
                landed = true;
                player.knockback(0.7, -direction.x, -direction.z);
                player.hurtMarked = true;
            }
        }
        if (elapsed >= 16) {
            endSpecial(!landed && !move.equals("double_kick"));
        }
    }

    /** Nam leaps out of sight and comes down with crossed arms where his opponent was a moment ago. */
    private void dive(List<ServerPlayer> players, ServerPlayer closest) {
        if (since == 1) {
            boss.getNavigation().stop();
            boss.play("cross_dive");
            landed = false;
        }
        if (since < 20) {
            face(aim(closest));
            warn(20 - since);
            return;
        }
        if (since == 20) {
            boss.setGlowingTag(false);
            boss.setNoGravity(true);
            from = boss.position();
            boss.playSound(ModSounds.DODGE_STEP.get(), 1, 0.6F);
        }
        if (since <= 34) {
            double room = opponent.half - 1;
            Vec3 to = closest.position().subtract(spot(0, 0));
            target = spot(Math.clamp(to.x, -room, room), Math.clamp(to.z, -room, room));
        }
        if (since % 3 == 0 && since < 46) {
            circle(target, 2.2);
        }
        boss.setDeltaMovement(Vec3.ZERO);
        if (since <= 34) {
            double share = (since - 20) / 14.0;
            boss.setPos(from.lerp(target, share * 0.9).add(0, 9 * Math.sin(share * Math.PI / 2), 0));
        } else if (since <= 46) {
            double share = (since - 34) / 12.0;
            boss.setPos(from.lerp(target, 0.9 + 0.1 * share).add(0, 9 * (1 - share * share), 0));
        }
        if (since == 46) {
            boss.setNoGravity(false);
            boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1);
            level.sendParticles(ParticleTypes.EXPLOSION, target.x, target.y + 0.3, target.z, 3, 0.7, 0.1, 0.7, 0);
            for (var player : players) {
                Vec3 offset = player.position().subtract(target);
                if (offset.horizontalDistance() < 2.2 && Math.abs(offset.y) < 2 && strike(player, 2.6F)) {
                    landed = true;
                    player.knockback(0.7, -offset.x, -offset.z);
                    player.hurtMarked = true;
                }
            }
        }
        if (since >= 58) {
            // Missing hurts him more than being hit.
            endSpecial(!landed);
        }
    }

    /** Goku whirls about with his arms out, and then the world goes on turning for him. */
    private void spin(List<ServerPlayer> players) {
        if (since == 1) {
            boss.getNavigation().stop();
            landed = false;
        }
        if (since <= DASH_WARNING) {
            warn(DASH_WARNING - since);
            if (since % 4 == 1) {
                circle(boss.position(), 3);
            }
            if (since == DASH_WARNING - 4) {
                boss.play("spin");
            }
            return;
        }
        if (since % 3 == 0 && since < 50) {
            circle(boss.position(), 3);
            level.sendParticles(ParticleTypes.CLOUD, boss.getX(), boss.getY(0.4), boss.getZ(), 4, 1.2, 0.2, 1.2, 0.02);
        }
        if (since < 50 && since % 10 == 0) {
            boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1);
            for (var player : players) {
                if (boss.distanceToSqr(player) < 3 * 3 && strike(player, 1.3F)) {
                    Vec3 way = aim(player);
                    player.knockback(0.6, -way.x, -way.z);
                    player.hurtMarked = true;
                }
            }
        }
        if (since >= 54) {
            endSpecial(true);
        }
    }

    /** It keeps to the line it was aimed along halfway through. */
    private void wave(List<ServerPlayer> players, ServerPlayer closest) {
        if (since == 1) {
            boss.getNavigation().stop();
            boss.play("kamehameha");
            boss.playSound(ModSounds.KI_CHARGE_START.get(), 1, 0.9F);
        }
        if (since < WAVE_WARNING / 2) {
            direction = aim(closest);
        }
        face(direction);
        Vec3 hands = boss.getEyePosition().add(direction.scale(0.7)).add(0, -0.25, 0);
        if (since <= WAVE_WARNING) {
            warn(WAVE_WARNING - since);
            if (since >= WAVE_WARNING / 2 && since % 4 == 0) {
                line(boss.position(), direction, 16);
            }
            return;
        }
        if (since == WAVE_WARNING + 3) {
            boss.playSound(ModSounds.KI_WAVE_FIRE.get(), 1, 1.1F);
            level.addFreshEntity(KiWaveEntity.scene(level, hands, hands.add(direction.scale(20)), 0.5F, 0x42CFFF, 0xFFFFFF, 16));
        }
        if (since == WAVE_WARNING + 7) {
            for (var player : players) {
                Vec3 to = player.position().subtract(boss.position()).multiply(1, 0, 1);
                double along = to.dot(direction);
                if (along > 0 && along < 20 && to.subtract(direction.scale(along)).length() < 1.1 && strike(player, 2.6F)) {
                    player.knockback(1, -direction.x, -direction.z);
                    player.hurtMarked = true;
                }
            }
        }
        if (since >= WAVE_WARNING + 46) {
            endSpecial(false);
        }
    }

    /** Blows grow with the health of whoever takes them, as in a spar. The one that would finish them ends the round. */
    private boolean strike(ServerPlayer player, float times) {
        if (player.isCreative() || waiting.containsKey(player.getUUID()) || !boss.hasLineOfSight(player)) {
            return false;
        }
        float blow = opponent.strength * times * Math.max(1, player.getMaxHealth() / 20) * hardness;
        // Still theirs to dodge or block. What would finish them is caught in lastBlow.
        return player.hurtServer(level, boss.damageSources().mobAttack(boss), blow);
    }

    /** Nobody dies in the ring, whatever hits them there: they are counted out. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void lastBlow(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Encounters.of(player, RingFight.class).filter(fight -> fight.fighters.contains(player.getUUID())).ifPresent(fight -> {
            float most = Math.max(0, player.getHealth() - LEAST_HEALTH);
            if (event.getNewDamage() >= most) {
                event.setNewDamage(most);
                fight.beaten.add(player.getUUID());
            }
        });
    }

    private void over(List<ServerPlayer> players) {
        if (opponent == Opponent.SEMI_GOKU) {
            // Both put everything into one blow, and both fly.
            if (since == 1) {
                face(aim(players.getFirst()));
                boss.play("double_kick");
            }
            if (since == 13) {
                boss.playSound(ModSounds.KI_EXPLOSION.get(), 1, 1);
                level.sendParticles(ParticleTypes.EXPLOSION, boss.getX(), boss.getY(0.6), boss.getZ(), 4, 0.5, 0.5, 0.5, 0);
                boss.play("flung");
                for (var player : players) {
                    Vec3 away = player.position().subtract(spot(0, 0)).multiply(1, 0, 1);
                    away = away.lengthSqr() < 0.1 ? new Vec3(0, 0, 1) : away.normalize();
                    player.setDeltaMovement(away.x * 1.7, 0.62, away.z * 1.7);
                    player.hurtMarked = true;
                }
                direction = boss.position().subtract(players.getFirst().position()).multiply(1, 0, 1);
                direction = direction.lengthSqr() < 0.1 ? new Vec3(0, 0, -1) : direction.normalize();
            }
            if (since > 13 && since < 30) {
                boss.setDeltaMovement(direction.x * 0.75, since == 14 ? 0.55 : boss.getDeltaMovement().y, direction.z * 0.75);
            }
            if (since == 38) {
                boss.play("down");
                announcer.play("count");
            }
            players.forEach(ServerPlayer::resetFallDistance);
            if (since > 105) {
                succeed();
            }
            return;
        }
        if (since == 30) {
            announcer.play("declare");
        }
        if (since > 80) {
            succeed();
        }
    }
}
