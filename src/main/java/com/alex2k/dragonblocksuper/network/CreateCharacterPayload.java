package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.HairColor;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.story.Story;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CreateCharacterPayload(int race, String hairStyle, int hairColor, int auraColor) implements CustomPacketPayload {
    public static final Type<CreateCharacterPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "create_character"));

    public static final StreamCodec<ByteBuf, CreateCharacterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CreateCharacterPayload::race,
            ByteBufCodecs.stringUtf8(32), CreateCharacterPayload::hairStyle,
            ByteBufCodecs.INT, CreateCharacterPayload::hairColor,
            ByteBufCodecs.INT, CreateCharacterPayload::auraColor,
            CreateCharacterPayload::new);

    @Override
    public Type<CreateCharacterPayload> type() {
        return TYPE;
    }

    public static void handle(CreateCharacterPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            player.syncData(ModAttachments.CHARACTER_APPEARANCE);
            return;
        }
        Race[] races = Race.values();
        if (payload.race() < 0 || payload.race() >= races.length
                || !CharacterAppearance.SPIKY_HAIR.equals(payload.hairStyle())
                || !HairColor.isSelectable(payload.hairColor())
                || (payload.auraColor() & 0xFF000000) != 0) {
            return;
        }

        PlayerDataHelper.get(player).setRace(races[payload.race()]);
        player.setData(ModAttachments.CHARACTER_APPEARANCE, new CharacterAppearance(
                true, payload.hairStyle(), payload.hairColor(), payload.auraColor()));
        player.setData(ModAttachments.UNLOCKED_FORM_IDS, List.of());
        PlayerForms.checkProgressionUnlocks(player);
        PlayerDataSync.sync(player);
        Abilities.grantBasics(player);
        Story.refresh(player);
    }
}
