package com.alex2k.dragonblocksuper.technique.projectile.impact;

import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class KiProjectileImpactHandler {

    public static void handleEntityImpact(
            KiProjectileEntity projectile,
            Entity target,
            ServerLevel level
    ) {
        switch (projectile.getImpactType()) {
            case DISSIPATE -> {
                applyKnockback(projectile, target);
                dissipate(projectile, level);
            }
        }
    }

    public static void handleBlockImpact(
            KiProjectileEntity projectile,
            ServerLevel level
    ) {
        switch (projectile.getImpactType()) {
            case DISSIPATE -> dissipate(projectile, level);
        }
    }

    public static void handleExpiry(
            KiProjectileEntity projectile,
            ServerLevel level
    ) {
        dissipate(projectile, level);
    }

    private static void applyKnockback(
            KiProjectileEntity projectile,
            Entity target
    ) {
        float knockback = projectile.getKnockback();

        if (knockback <= 0) {
            return;
        }

        Vec3 movement = projectile.getDeltaMovement();

        Vec3 horizontalDirection = new Vec3(
                movement.x,
                0,
                movement.z
        );

        if (horizontalDirection.lengthSqr() < 0.0001) {
            return;
        }

        horizontalDirection = horizontalDirection
                .normalize()
                .scale(knockback);

        target.push(
                horizontalDirection.x,
                knockback * 0.25,
                horizontalDirection.z
        );
    }

    private static void dissipate(
            KiProjectileEntity projectile,
            ServerLevel level
    ) {
        double centreY =
                projectile.getY()
                        + projectile.getBbHeight() / 2.0;

        DustParticleOptions colouredParticle =
                new DustParticleOptions(
                        projectile.getColour(),
                        1.0F
                );

        level.sendParticles(
                colouredParticle,
                projectile.getX(),
                centreY,
                projectile.getZ(),
                16,
                0.22,
                0.22,
                0.22,
                0.02
        );

        level.sendParticles(
                ColorParticleOption.create(
                        ParticleTypes.FLASH,
                        0xFF000000 | projectile.getColour()
                ),
                projectile.getX(),
                centreY,
                projectile.getZ(),
                1,
                0.0,
                0.0,
                0.0,
                0.0
        );

        level.playSound(
                null,
                projectile.getX(),
                centreY,
                projectile.getZ(),
                SoundEvents.FIREWORK_ROCKET_BLAST,
                SoundSource.PLAYERS,
                0.6F,
                1.4F
        );

        projectile.discard();
    }

    private KiProjectileImpactHandler() {
    }
}