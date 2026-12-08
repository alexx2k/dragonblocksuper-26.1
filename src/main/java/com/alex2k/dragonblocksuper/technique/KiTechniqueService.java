package com.alex2k.dragonblocksuper.technique;

import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

public class KiTechniqueService {

    public static void useEquippedTechnique(
            ServerPlayer player,
            int slot
    ) {
        if (!player.isAlive() || player.isSpectator()
                || !player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        KiTechnique technique = resolveEquippedTechnique(slot);

        if (!(technique instanceof KiProjectileTechnique projectileTechnique)) {
            return;
        }

        PlayerState state = PlayerStateHelper.get(player);
        long currentTick = player.level().getGameTime();

        if (!state.canUseTechnique(currentTick)) {
            return;
        }

        if (!PlayerResourceManager.consumeKi(player, technique.kiCost())) {
            return;
        }

        state.startTechniqueCooldown(
                currentTick,
                projectileTechnique.cooldownTicks()
        );

        launchProjectile(player, projectileTechnique);
    }

    private static KiTechnique resolveEquippedTechnique(int slot) {
        if (slot == 0) {
            return ModKiTechniques.BASIC_KI_BLAST;
        }

        return null;
    }

    private static void launchProjectile(
            ServerPlayer player,
            KiProjectileTechnique technique
    ) {
        Vec3 direction = player.getLookAngle();

        KiProjectileEntity projectile =
                new KiProjectileEntity(
                        player.level(),
                        player,
                        direction,
                        technique
                );

        Vec3 spawnPosition = player.getEyePosition()
                .add(direction.scale(0.75));

        projectile.setPos(spawnPosition);

        player.level().addFreshEntity(projectile);
    }

    private KiTechniqueService() {
    }
}