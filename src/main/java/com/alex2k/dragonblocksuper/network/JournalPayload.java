package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.form.Awakening;
import com.alex2k.dragonblocksuper.story.Challenges;
import com.alex2k.dragonblocksuper.story.DragonHunt;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import com.alex2k.dragonblocksuper.story.encounter.ImageTraining;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Something the player asks of the story. The server decides whether it is possible.
 *
 * @param about  the fight to choose
 * @param number the wish to make, or -1 for none
 */
public record JournalPayload(Action action, Identifier about, int number) implements CustomPacketPayload {
    /** Order is part of the protocol. */
    public enum Action { CHALLENGE, SKIP_SCENE, WISH, IMAGE }

    public static final Type<JournalPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "journal"));
    public static final StreamCodec<ByteBuf, JournalPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Action.values()[Math.clamp(i, 0, Action.values().length - 1)], Action::ordinal),
            JournalPayload::action,
            Identifier.STREAM_CODEC, JournalPayload::about,
            ByteBufCodecs.VAR_INT, JournalPayload::number,
            JournalPayload::new);

    public static JournalPayload challenge(Identifier encounter) {
        return new JournalPayload(Action.CHALLENGE, encounter, 0);
    }

    public static JournalPayload image(Identifier opponent) {
        return new JournalPayload(Action.IMAGE, opponent, 0);
    }

    public static JournalPayload skipScene() {
        return new JournalPayload(Action.SKIP_SCENE, Challenges.NONE, 0);
    }

    public static JournalPayload wish(int number) {
        return new JournalPayload(Action.WISH, Challenges.NONE, number);
    }

    @Override
    public Type<JournalPayload> type() {
        return TYPE;
    }

    public static void handle(JournalPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            switch (payload.action()) {
                case CHALLENGE -> Challenges.choose(player, payload.about());
                case SKIP_SCENE -> {
                    if (!Awakening.skip(player)) {
                        Encounters.skip(player);
                    }
                }
                case IMAGE -> ImageTraining.choose(player, payload.about());
                case WISH -> DragonHunt.choose(player, payload.number());
            }
        }
    }
}
