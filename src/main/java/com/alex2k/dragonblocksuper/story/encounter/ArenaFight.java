package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.player.form.FormTraining;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Shared server rules for the later fights. The cast and any weak point belong to one attempt. */
abstract class ArenaFight extends Encounter {
    private static final DustParticleOptions ORANGE = new DustParticleOptions(0xFF7A1E, 1.2F);
    private static final DustParticleOptions RED = new DustParticleOptions(0xFF3024, 1.1F);
    private final List<StoryNpc> cast = new ArrayList<>();
    private final CharacterKind kind;
    private final Identifier encounter;
    private final Identifier quest;
    private final int maxHealth;
    private final ServerBossEvent bar;
    private int nextHit;
    protected StoryNpc boss;
    protected WeakPoint weakPoint;
    protected float health;
    protected int ticks;

    ArenaFight(ServerLevel level, Identifier site, BlockPos middle, CharacterKind kind, String encounter,
               String quest, int health) {
        super(level, site, middle);
        this.kind = kind;
        this.encounter = ChapterFights.id(encounter);
        this.quest = ChapterFights.id(quest.contains("/") ? quest : "ch1/" + quest);
        this.maxHealth = health;
        this.health = health;
        bar = new ServerBossEvent(Mth.createInsecureUUID(level.getRandom()), type(kind).getDescription(),
                BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.PROGRESS);
    }

    static EntityType<? extends CharacterEntity> type(CharacterKind role) {
        return role == CharacterKind.BULMA ? ModEntities.BULMA.get()
                : role == CharacterKind.CHILD_GOKU ? ModEntities.CHILD_GOKU.get() : ModEntities.CHARACTERS.get(role).get();
    }

    /** The client sees the usual registered character. Only actors created by this fight take hits for it. */
    protected StoryNpc actor(CharacterKind role, int x, int z) {
        var actor = new StoryNpc(type(role), level, role) {
            @Override
            public boolean hurtServer(ServerLevel world, DamageSource source, float damage) {
                if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                    discard();
                    return true;
                }
                if (this == boss && source.getEntity() instanceof ServerPlayer player && hit(player, damage, false,
                        source.getDirectEntity() instanceof KiProjectileEntity bolt && bolt.isRapid())) {
                    world.broadcastDamageEvent(this, source);
                    return true;
                }
                return false;
            }

            @Override
            protected InteractionResult mobInteract(Player player, InteractionHand hand) {
                return InteractionResult.PASS;
            }
        };
        Vec3 spot = StorySites.standingSpot(level, middle.offset(x, 0, z));
        actor.snapTo(spot, (float) Math.toDegrees(Math.atan2(x, -z)), 0);
        actor.settle(site, spot);
        actor.setBusy(true);
        if (!level.addFreshEntity(actor)) {
            actor.discard();
        }
        cast.add(actor);
        return actor;
    }

    @Override
    protected void stage() {
        if ((boss == null || boss.isRemoved()) && level.isPositionEntityTicking(middle)) {
            cast.forEach(StoryNpc::discard);
            cast.clear();
            boss = actor(kind, 0, 0);
            if (!boss.isRemoved()) {
                enter();
            }
        }
    }

    protected void enter() {
    }

    @Override
    protected final void fight(List<ServerPlayer> players) {
        stage();
        if (boss == null || boss.isRemoved()) {
            return;
        }
        if (boss.distanceToSqr(middle.getCenter()) > 24 * 24) {
            boss.getNavigation().stop();
            Vec3 home = StorySites.standingSpot(level, middle);
            boss.teleportTo(home.x, home.y, home.z);
        }
        for (ServerPlayer player : players) {
            if (player.getVehicle() instanceof Nimbus) {
                player.stopRiding();
            }
        }
        if (maxHealth > 0) {
            showBar(players, health / maxHealth);
        }
        ServerPlayer closest = players.stream().min(Comparator.comparingDouble(p -> boss.distanceToSqr(p))).orElseThrow();
        act(players, closest);
        ticks++;
    }

    protected abstract void act(List<ServerPlayer> players, ServerPlayer closest);

    protected final void showBar(List<ServerPlayer> players, float remaining) {
        bar.setProgress(Math.clamp(remaining, 0F, 1F));
        players.forEach(bar::addPlayer);
        List.copyOf(bar.getPlayers()).stream().filter(p -> !players.contains(p)).forEach(bar::removePlayer);
    }

    final boolean hit(ServerPlayer player, float damage, boolean weak) {
        return hit(player, damage, weak, false);
    }

    /**
     * Keep the boss alive. Combat health here cannot trigger loot, death or TP for repeatable hits.
     *
     * @param rapid one bolt of a barrage, which the pause between hits would swallow
     */
    private boolean hit(ServerPlayer player, float damage, boolean weak, boolean rapid) {
        if (!running || succeeded || emptyTicks > 0 || !rapid && ticks < nextHit || !(damage > 0) || !Float.isFinite(damage)
                || boss == null || boss.isRemoved() || player.level() != level || !player.isAlive() || player.isSpectator()
                || player.getVehicle() instanceof Nimbus || player.distanceToSqr(middle.getCenter()) > 48 * 48
                || !(Story.isOnEncounter(player, encounter) || Story.progress(player).completed().contains(quest))) {
            return false;
        }
        float before = health;
        if (!acceptHit(damage, weak)) {
            return false;
        }
        landed(player);
        FormTraining.dealt(player, before > health ? before - health : hitWorth());
        if (!rapid) {
            nextHit = ticks + 10;
        }
        boss.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 0.7F, 0.9F);
        level.sendParticles(ParticleTypes.CRIT, boss.getX(), boss.getY(0.5), boss.getZ(), 8, 0.3, 0.3, 0.3, 0.12);
        return true;
    }

    /** A hit by this player counted. */
    protected void landed(ServerPlayer player) {
    }

    /** Bosses without health of their own: how much health a hit on them counts for when it trains a transformation. */
    protected float hitWorth() {
        return 5;
    }

    protected boolean acceptHit(float damage, boolean weak) {
        if (health <= 0) {
            return false;
        }
        health = Math.max(0, health - Math.min(weak ? damage * 2 : damage, maxHealth * largestHit()) / hardness);
        return true;
    }

    protected void attack(ServerPlayer player, float damage) {
        if (!player.isCreative() && boss.hasLineOfSight(player)) {
            player.hurtServer(level, boss.damageSources().mobAttack(boss), damage * hardness);
        }
    }

    /** The most one hit takes, as a share of full health. */
    protected float largestHit() {
        return 0.15F;
    }

    protected final Vec3 aim(ServerPlayer player) {
        Vec3 line = player.position().subtract(boss.position()).multiply(1, 0, 1);
        return line.lengthSqr() < 0.001 ? Vec3.directionFromRotation(0, boss.getYRot()) : line.normalize();
    }

    protected final void face(Vec3 direction) {
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        boss.getLookControl().setLookAt(boss.getEyePosition().add(direction.scale(5)));
    }

    protected final void pursue(ServerPlayer player, double speed) {
        boss.getLookControl().setLookAt(player);
        if (ticks % 8 == 0) {
            boss.getNavigation().moveTo(player, speed);
        }
    }

    protected final void warn(int remaining) {
        boss.getNavigation().stop();
        boss.setGlowingTag(remaining > 0);
        if (remaining > 0 && remaining % 5 == 0) {
            boss.playSound(ModSounds.GADGET_WARNING.get(), 1.0F, Math.max(0.55F, 1.6F - remaining * 0.04F));
            level.sendParticles(ORANGE, boss.getX(), boss.getY(0.6), boss.getZ(), 9, 0.45, 0.5, 0.45, 0);
        }
    }

    protected final void line(Vec3 start, Vec3 direction, int length) {
        for (double i = 0.5; i <= length; i += 0.5) {
            Vec3 spot = start.add(direction.scale(i));
            level.sendParticles(RED, spot.x, spot.y + 0.12, spot.z, 1, 0.05, 0.03, 0.05, 0);
        }
    }

    protected final void circle(Vec3 position, double radius) {
        for (int i = 0; i < 18; i++) {
            double angle = Math.PI * i / 9;
            level.sendParticles(ORANGE, position.x + radius * Math.cos(angle), position.y + 0.14,
                    position.z + radius * Math.sin(angle), 1, 0.04, 0.04, 0.04, 0);
        }
    }

    protected final void impact(List<ServerPlayer> players, Vec3 spot, double radius, float damage) {
        level.sendParticles(ParticleTypes.EXPLOSION, spot.x, spot.y + 0.3, spot.z, 2, 0.5, 0.1, 0.5, 0);
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.75F, 0.8F);
        for (var player : players) {
            Vec3 offset = player.position().subtract(spot);
            if (offset.horizontalDistanceSqr() <= radius * radius && Math.abs(offset.y) <= 2) {
                attack(player, damage);
            }
        }
    }

    protected final void hint(List<ServerPlayer> players, String name) {
        var hint = Component.translatable("message.dragonblocksuper.story." + name);
        players.forEach(player -> player.sendOverlayMessage(hint));
    }

    protected final void removeWeakPoint() {
        if (weakPoint != null) {
            weakPoint.remove();
            weakPoint = null;
        }
    }

    @Override
    protected final void pause() {
        bar.removeAllPlayers();
        if (boss != null) {
            boss.getNavigation().stop();
        }
    }

    @Override
    protected final void end(boolean won) {
        pause();
        removeWeakPoint();
        cast.forEach(StoryNpc::discard);
        left();
    }

    protected void left() {
    }
}
