package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Ability;
import com.alex2k.dragonblocksuper.player.ability.AbilityEdits;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.HashSet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** What data packs and addons changed about moves and skills on this server. */
public record AbilityEditsPayload(AbilityEdits.Result result) implements CustomPacketPayload {
    public static final Type<AbilityEditsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "ability_edits"));

    private static final StreamCodec<ByteBuf, AbilityEdits.MoveNumbers> MOVE = StreamCodec.composite(
            Identifier.STREAM_CODEC, AbilityEdits.MoveNumbers::id,
            ByteBufCodecs.VAR_INT, AbilityEdits.MoveNumbers::kiCost,
            ByteBufCodecs.FLOAT, AbilityEdits.MoveNumbers::damage,
            ByteBufCodecs.VAR_INT, AbilityEdits.MoveNumbers::cooldownTicks,
            ByteBufCodecs.VAR_INT, AbilityEdits.MoveNumbers::chargeTicks,
            ByteBufCodecs.FLOAT, AbilityEdits.MoveNumbers::size,
            ByteBufCodecs.FLOAT, AbilityEdits.MoveNumbers::reach,
            ByteBufCodecs.VAR_INT, AbilityEdits.MoveNumbers::learnCost,
            ByteBufCodecs.VAR_INT, AbilityEdits.MoveNumbers::unlockLevel,
            AbilityEdits.MoveNumbers::new);
    private static final StreamCodec<ByteBuf, Ability> SKILL = StreamCodec.composite(
            Identifier.STREAM_CODEC, Ability::id,
            ByteBufCodecs.VAR_INT, Ability::cost,
            ByteBufCodecs.VAR_INT, Ability::unlockLevel,
            (id, cost, level) -> new Ability(id, Ability.Kind.SKILL, cost, level));

    public static final StreamCodec<ByteBuf, AbilityEditsPayload> STREAM_CODEC = StreamCodec.composite(
            MOVE.apply(ByteBufCodecs.list()), payload -> payload.result.moves(),
            SKILL.apply(ByteBufCodecs.list()), payload -> payload.result.skills(),
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC), payload -> new HashSet<>(payload.result.disabled()),
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC,
                    ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT)),
            payload -> {
                var settings = new HashMap<Identifier, HashMap<String, Float>>();
                payload.result.settings().forEach((skill, values) -> settings.put(skill, new HashMap<>(values)));
                return settings;
            },
            (moves, skills, disabled, settings) -> new AbilityEditsPayload(
                    new AbilityEdits.Result(moves, skills, disabled, new HashMap<>(settings))));

    @Override
    public Type<AbilityEditsPayload> type() {
        return TYPE;
    }
}
