package com.alex2k.dragonblocksuper.player.data;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.aura.AuraState;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ModAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, DragonBlockSuper.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerData>> PLAYER_DATA =
            ATTACHMENT_TYPES.register(
                    "player_data",
                    () -> AttachmentType.builder(
                            () -> new PlayerData())
                            .serialize(PlayerData.CODEC)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CharacterAppearance>> CHARACTER_APPEARANCE =
            ATTACHMENT_TYPES.register("character_appearance",
                    () -> AttachmentType.builder(() -> CharacterAppearance.DEFAULT)
                            .serialize(CharacterAppearance.CODEC)
                            .copyOnDeath()
                            .sync(CharacterAppearance.STREAM_CODEC)
                            .build());

    // Retain the old save keys so existing unlocks and SSJ1 mastery can be migrated.
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> SUPER_SAIYAN_MASTERY =
            ATTACHMENT_TYPES.register("super_saiyan_mastery",
                    () -> AttachmentType.builder(() -> 0)
                            .serialize(Codec.intRange(0, 600).fieldOf("seconds"))
                            .copyOnDeath()
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerState>> PLAYER_STATE =
            ATTACHMENT_TYPES.register(
                    "player_state",
                    () -> AttachmentType.builder(PlayerState::new)
                            .build()
            );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> UNLOCKED_FORMS =
            ATTACHMENT_TYPES.register("unlocked_forms",
                    () -> AttachmentType.builder(() -> 1)
                            .serialize(Codec.INT.fieldOf("forms"))
                            .copyOnDeath()
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Identifier>> ACTIVE_FORM =
            ATTACHMENT_TYPES.register("active_form",
                    () -> AttachmentType.builder(() -> PlayerForms.BASE)
                            .sync(Identifier.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Identifier>>> UNLOCKED_FORM_IDS =
            ATTACHMENT_TYPES.register("unlocked_form_ids",
                    () -> AttachmentType.<List<Identifier>>builder(() -> List.of())
                            .serialize(Identifier.CODEC.listOf().fieldOf("forms"))
                            .copyOnDeath()
                            .sync(Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()))
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Identifier>> SELECTED_FORM =
            ATTACHMENT_TYPES.register("selected_form",
                    () -> AttachmentType.builder(() -> PlayerForms.BASE)
                            .serialize(Identifier.CODEC.fieldOf("form"))
                            .copyOnDeath()
                            .sync(Identifier.STREAM_CODEC)
                            .build());

    // Live visual state only: synced to viewers, never saved.
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AuraState>> AURA =
            ATTACHMENT_TYPES.register("aura",
                    () -> AttachmentType.builder(() -> AuraState.NONE)
                            .sync(AuraState.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, Integer>>> FORM_MASTERY =
            ATTACHMENT_TYPES.register("form_mastery",
                    () -> AttachmentType.<Map<Identifier, Integer>>builder(Map::of)
                            .serialize(Codec.unboundedMap(Identifier.CODEC, Codec.intRange(0, Integer.MAX_VALUE))
                                    .fieldOf("seconds"))
                            .copyOnDeath()
                            .build());

}


