package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What Shenron grants. Small wishes: help along the way, not a way around it. */
public enum Wish {
    STRENGTH(player -> {
        AttributeProgressionService.awardTrainingPoints(player, 500);
        PlayerDataSync.sync(player);
    }),
    RICHES(player -> List.of(new ItemStack(Items.DIAMOND, 10), new ItemStack(Items.EMERALD, 24),
            new ItemStack(Items.GOLD_INGOT, 32)).forEach(stack -> {
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
            })),
    HEALTH(player -> {
        int hour = 20 * 60 * 60;
        player.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, hour, 1, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, hour, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 1, false, false, true));
        player.setHealth(player.getMaxHealth());
    }),
    /** Choose a race again. Stats, moves and the story stay. The creator opens by itself for whoever has no look. */
    REBIRTH(player -> {
        Transformations.descend(player);
        var look = player.getData(ModAttachments.CHARACTER_APPEARANCE);
        player.setData(ModAttachments.CHARACTER_APPEARANCE, new CharacterAppearance(false, look.hairStyle(),
                look.hairColor(), look.auraColor(), look.look()));
    });

    private final Consumer<ServerPlayer> grant;

    Wish(Consumer<ServerPlayer> grant) {
        this.grant = grant;
    }

    void grant(ServerPlayer player) {
        grant.accept(player);
    }

    public String key() {
        return "wish.dragonblocksuper." + name().toLowerCase(Locale.ROOT);
    }
}
