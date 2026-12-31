package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class NimbusItem extends Item {
    public NimbusItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer && !Nimbus.summon(serverPlayer)) {
            return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }
}
