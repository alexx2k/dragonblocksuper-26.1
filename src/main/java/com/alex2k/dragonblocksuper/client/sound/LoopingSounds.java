package com.alex2k.dragonblocksuper.client.sound;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.client.sound.FollowSound.Level;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.move.MoveCast;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.player.aura.AuraState;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Starts the sounds that last: auras, charging, beams, discs and the Nimbus. Each reads what is already synced. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class LoopingSounds {
    private static final double RANGE = 48;

    private enum Kind { AURA, CHARGE, BEAM, DISC, NIMBUS }

    private record Key(int entity, Kind kind) {
    }

    private static final Map<Key, FollowSound> PLAYING = new HashMap<>();
    /** Ticks each player has been charging a move, for the rising pitch. */
    private static final Map<Integer, Integer> CHARGED = new HashMap<>();
    /** Ticks each player's aura has burned without charging or rising. */
    private static final Map<Integer, Integer> RESTED = new HashMap<>();
    /** By then an aura at rest has faded to silence. */
    private static final int SETTLE_TICKS = 70;

    private LoopingSounds() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.getCameraEntity() == null) {
            PLAYING.clear();
            CHARGED.clear();
            RESTED.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        PLAYING.values().removeIf(FollowSound::isStopped);
        var ears = minecraft.getCameraEntity().getBoundingBox().inflate(RANGE);
        for (Entity entity : minecraft.level.getEntities((Entity) null, ears, LoopingSounds::canHum)) {
            switch (entity) {
                case Player player -> {
                    if (cast(player).phase() == MoveCast.Phase.CHARGING) {
                        CHARGED.merge(player.getId(), 1, Integer::sum);
                    } else {
                        CHARGED.remove(player.getId());
                    }
                    if (isResting(player)) {
                        RESTED.merge(player.getId(), 1, Integer::sum);
                    } else {
                        RESTED.remove(player.getId());
                    }
                    if (aura(player).volume() > 0 && start(player, Kind.AURA, ModSounds.AURA_LOOP.get(),
                            () -> aura(player))) {
                        minecraft.level.playLocalSound(player, ModSounds.AURA_START.get(), SoundSource.PLAYERS, 0.7F, 1);
                    }
                    if (charge(player).volume() > 0) {
                        start(player, Kind.CHARGE, ModSounds.KI_CHARGE_LOOP.get(), () -> charge(player));
                    }
                }
                case KiWaveEntity wave -> {
                    if (!wave.isFading()) {
                        start(wave, Kind.BEAM, ModSounds.KI_WAVE_LOOP.get(),
                                () -> wave.isFading() ? Level.SILENT : new Level(0.9F, wave.trim().voice().pitch()));
                    }
                }
                case KiProjectileEntity disc when disc.isDisc() -> start(disc, Kind.DISC,
                        ModSounds.KI_DISC_LOOP.get(), () -> new Level(0.8F, disc.trim().voice().pitch()));
                case Nimbus nimbus when nimbus.isVehicle() -> start(nimbus, Kind.NIMBUS,
                        ModSounds.NIMBUS_LOOP.get(), () -> nimbus(nimbus));
                default -> {
                }
            }
        }
    }

    private static boolean canHum(Entity entity) {
        return entity instanceof Player || entity instanceof KiWaveEntity || entity instanceof KiProjectileEntity
                || entity instanceof Nimbus;
    }

    /** Returns whether it was not already playing. */
    private static boolean start(Entity entity, Kind kind, SoundEvent sound, FollowSound.Tuning tuning) {
        var key = new Key(entity.getId(), kind);
        if (PLAYING.containsKey(key)) {
            return false;
        }
        var loop = new FollowSound(sound, entity, tuning);
        PLAYING.put(key, loop);
        Minecraft.getInstance().getSoundManager().play(loop);
        return true;
    }

    private static MoveCast cast(Player player) {
        return MoveCasting.cast(player);
    }

    private static AuraState auraState(Player player) {
        return player.getExistingData(ModAttachments.AURA).orElse(AuraState.NONE);
    }

    private static boolean isResting(Player player) {
        AuraState state = auraState(player);
        return !state.source().equals(AuraState.NO_AURA) && !state.charging() && !state.rising();
    }

    private static Level aura(Player player) {
        AuraState state = auraState(player);
        if (state.source().equals(AuraState.NO_AURA) || player.isSpectator()) {
            return Level.SILENT;
        }
        // Your own is always right at your ears, so it is kept lower. A form at rest falls silent,
        // because people stay in one for minutes.
        float rest = RESTED.getOrDefault(player.getId(), 0) / (float) SETTLE_TICKS;
        float loud = isResting(player) ? 0.4F * Math.max(0, 1 - rest) : 0.75F;
        return new Level(player == Minecraft.getInstance().player ? loud * 0.65F : loud,
                state.rising() ? 1.25F : state.charging() ? 1.1F : 0.95F);
    }

    private static Level charge(Player player) {
        MoveCast cast = cast(player);
        if (cast.phase() != MoveCast.Phase.CHARGING || cast.charge() == 0) {
            return Level.SILENT;
        }
        float full = Mth.clamp(CHARGED.getOrDefault(player.getId(), 0) / (float) cast.charge(), 0, 1);
        return new Level(0.35F + 0.45F * full, (0.7F + 0.7F * full) * cast.trim().voice().pitch());
    }

    private static Level nimbus(Nimbus nimbus) {
        if (!nimbus.isVehicle()) {
            return Level.SILENT;
        }
        float speed = (float) nimbus.position().subtract(nimbus.xo, nimbus.yo, nimbus.zo).length();
        return new Level(0.15F + Math.min(0.7F, speed), 0.8F + Math.min(0.5F, speed * 0.6F));
    }
}
