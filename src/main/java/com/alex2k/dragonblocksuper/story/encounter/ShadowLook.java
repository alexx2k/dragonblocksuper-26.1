package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Whom a shadow looks like, for everyone who sees it. */
public record ShadowLook(CharacterAppearance appearance, Optional<Identifier> form) {
    public static final ShadowLook DEFAULT = new ShadowLook(CharacterAppearance.DEFAULT, Optional.empty());
    public static final StreamCodec<ByteBuf, ShadowLook> STREAM_CODEC = StreamCodec.composite(
            CharacterAppearance.STREAM_CODEC, ShadowLook::appearance,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), ShadowLook::form,
            ShadowLook::new);
}
