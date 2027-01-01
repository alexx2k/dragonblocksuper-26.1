package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatModifiers;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.story.Story;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A finished character, or a new look for one that already exists. The race is only read the first time. */
public record CreateCharacterPayload(int race, CharacterAppearance appearance) implements CustomPacketPayload {
    public static final Type<CreateCharacterPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "create_character"));

    public static final StreamCodec<ByteBuf, CreateCharacterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CreateCharacterPayload::race,
            CharacterAppearance.STREAM_CODEC, CreateCharacterPayload::appearance,
            CreateCharacterPayload::new);

    @Override
    public Type<CreateCharacterPayload> type() {
        return TYPE;
    }

    public static void handle(CreateCharacterPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        var appearance = payload.appearance().asCreated();
        var current = player.getData(ModAttachments.CHARACTER_APPEARANCE);
        if (current.created()) {
            if (!current.equals(appearance) && appearance.isValidAfter(current)) {
                player.setData(ModAttachments.CHARACTER_APPEARANCE, appearance);
                PlayerStatModifiers.applyHeight(player);
            }
            return;
        }
        Race[] races = Race.values();
        if (payload.race() < 0 || payload.race() >= races.length || !appearance.isValid()) {
            return;
        }

        PlayerDataHelper.get(player).setRace(races[payload.race()]);
        player.setData(ModAttachments.CHARACTER_APPEARANCE, appearance);
        player.setData(ModAttachments.UNLOCKED_FORM_IDS, List.of());
        PlayerStatModifiers.apply(player);
        PlayerForms.checkProgressionUnlocks(player);
        PlayerDataSync.sync(player);
        Abilities.grantBasics(player);
        Story.refresh(player);
        Feats.grant(player, "root");
    }
}
