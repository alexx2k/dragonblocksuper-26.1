package com.alex2k.dragonblocksuper.client.sound;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** A repeating sound that stays with someone and eases in and out, so it never starts or ends with a click. */
final class FollowSound extends AbstractTickableSoundInstance {
    private static final float IN = 0.12F;
    private static final float OUT = 0.16F;

    /** How loud and how high it should be. Asked every tick. Zero lets it fade away for good. */
    @FunctionalInterface
    interface Tuning {
        Level now();
    }

    record Level(float volume, float pitch) {
        static final Level SILENT = new Level(0, 1);
    }

    private final Entity entity;
    private final Tuning tuning;

    FollowSound(SoundEvent sound, Entity entity, Tuning tuning) {
        super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.entity = entity;
        this.tuning = tuning;
        this.looping = true;
        this.volume = 0.01F;
        this.pitch = tuning.now().pitch();
        move();
    }

    private void move() {
        x = entity.getX();
        y = entity.getY() + entity.getBbHeight() / 2;
        z = entity.getZ();
    }

    @Override
    public void tick() {
        Level wanted = entity.isRemoved() ? Level.SILENT : tuning.now();
        if (wanted.volume() <= 0 && volume <= OUT) {
            stop();
            return;
        }
        volume = Mth.clamp(wanted.volume(), volume - OUT, volume + IN);
        if (wanted.volume() > 0) {
            pitch = Mth.lerp(0.3F, pitch, wanted.pitch());
        }
        move();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
