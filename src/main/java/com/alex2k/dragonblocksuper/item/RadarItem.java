package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.story.DragonHunt;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Shows the way. With all seven Dragon Balls found, using it lays them out and calls Shenron. */
public final class RadarItem extends Item {
    public RadarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!DragonHunt.isOpen(player) || !Journey.of(player).hasAllBalls()) {
            return InteractionResult.PASS;
        }
        return player instanceof ServerPlayer serverPlayer && !DragonHunt.call(serverPlayer) ? InteractionResult.FAIL
                : InteractionResult.SUCCESS;
    }
}
