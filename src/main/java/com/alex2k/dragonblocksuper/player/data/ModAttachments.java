package com.alex2k.dragonblocksuper.player.data;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveBook;
import com.alex2k.dragonblocksuper.move.MoveCast;
import com.alex2k.dragonblocksuper.move.MoveCooldown;
import com.alex2k.dragonblocksuper.player.pole.PoleState;
import com.alex2k.dragonblocksuper.story.encounter.ImageTraining;
import com.alex2k.dragonblocksuper.story.encounter.ShadowLook;
import com.alex2k.dragonblocksuper.player.ability.AbilityBook;
import com.alex2k.dragonblocksuper.player.aura.AuraState;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.guard.GuardMode;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.alex2k.dragonblocksuper.story.StoryProgress;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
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

    /** What is on the transformation wheel, in order. Missing until the player changes it. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Identifier>>> FORM_WHEEL =
            ATTACHMENT_TYPES.register("form_wheel",
                    () -> AttachmentType.<List<Identifier>>builder(() -> List.of())
                            .serialize(Identifier.CODEC.listOf().fieldOf("forms"))
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer,
                                    Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()))
                            .build());

    /** Forms whose first time is over. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Identifier>>> AWAKENED_FORMS =
            ATTACHMENT_TYPES.register("awakened_forms",
                    () -> AttachmentType.<List<Identifier>>builder(() -> List.of())
                            .serialize(Identifier.CODEC.listOf().fieldOf("forms"))
                            .copyOnDeath()
                            .build());

    /** World time at which pushing into each form last gave back health. Saved, so rejoining does not reset it. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, Long>>> FORM_BOOSTS =
            ATTACHMENT_TYPES.register("form_boosts",
                    () -> AttachmentType.<Map<Identifier, Long>>builder(Map::of)
                            .serialize(Codec.unboundedMap(Identifier.CODEC, Codec.LONG).fieldOf("times"))
                            .copyOnDeath()
                            .build());

    /** The form breaking out of a player right now. Everyone near sees it, and it is never saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Identifier>> AWAKENING =
            ATTACHMENT_TYPES.register("awakening",
                    () -> AttachmentType.builder(() -> PlayerForms.BASE)
                            .sync(Identifier.STREAM_CODEC)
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

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AbilityBook>> ABILITIES =
            ATTACHMENT_TYPES.register("abilities",
                    () -> AttachmentType.builder(() -> AbilityBook.EMPTY)
                            .serialize(AbilityBook.CODEC)
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer, AbilityBook.STREAM_CODEC)
                            .build());

    /** Levels of skills above the first, by skill. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, Integer>>> SKILL_LEVELS =
            ATTACHMENT_TYPES.register("skill_levels",
                    () -> AttachmentType.<Map<Identifier, Integer>>builder(() -> Map.of())
                            .serialize(Codec.unboundedMap(Identifier.CODEC, Codec.intRange(1, 1000)).fieldOf("levels"))
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer,
                                    ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT))
                            .build());

    /** Whether the player sits with their eyes closed, about to train in their head. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> MEDITATING =
            ATTACHMENT_TYPES.register("meditating",
                    () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());

    /** Where the body of someone training in their head is. Only there while they do. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ImageTraining.Body>> BODY =
            ATTACHMENT_TYPES.register("image_training_body",
                    () -> AttachmentType.<ImageTraining.Body>builder(() -> {
                        throw new IllegalStateException("No body was left behind");
                    }).serialize(ImageTraining.Body.CODEC).build());

    /** How often a player has beaten each opponent in their head. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, Integer>>> IMAGE_LEVELS =
            ATTACHMENT_TYPES.register("image_training_levels",
                    () -> AttachmentType.<Map<Identifier, Integer>>builder(() -> Map.of())
                            .serialize(Codec.unboundedMap(Identifier.CODEC, Codec.INT).fieldOf("levels"))
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer,
                                    ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT))
                            .build());

    /** On the shadow someone fights in their head: whose it is. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ShadowLook>> SHADOW =
            ATTACHMENT_TYPES.register("shadow",
                    () -> AttachmentType.builder(() -> ShadowLook.DEFAULT).sync(ShadowLook.STREAM_CODEC).build());

    /** What a player's Power Pole is doing. Everyone who sees the player sees it grow. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PoleState>> POLE =
            ATTACHMENT_TYPES.register("power_pole",
                    () -> AttachmentType.builder(() -> PoleState.NONE).sync(PoleState.STREAM_CODEC).build());

    /** Whether the player is feeling for the Ki of others right now. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> SENSING =
            ATTACHMENT_TYPES.register("sensing",
                    () -> AttachmentType.builder(() -> false)
                            .sync((holder, viewer) -> holder == viewer, ByteBufCodecs.BOOL)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MoveBook>> MOVE_BOOK =
            ATTACHMENT_TYPES.register("move_book",
                    () -> AttachmentType.builder(() -> MoveBook.EMPTY)
                            .serialize(MoveBook.CODEC)
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer, MoveBook.STREAM_CODEC)
                            .build());

    // Live state only: synced to viewers, never saved.
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<MoveCast>> MOVE_CAST =
            ATTACHMENT_TYPES.register("move_cast",
                    () -> AttachmentType.builder(() -> MoveCast.NONE)
                            .sync(MoveCast.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, MoveCooldown>>> MOVE_COOLDOWNS =
            ATTACHMENT_TYPES.register("move_cooldowns",
                    () -> AttachmentType.<Map<Identifier, MoveCooldown>>builder(() -> Map.of())
                            .sync((holder, viewer) -> holder == viewer, ByteBufCodecs.map(HashMap::new,
                                    Identifier.STREAM_CODEC, MoveCooldown.STREAM_CODEC))
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StoryProgress>> STORY =
            ATTACHMENT_TYPES.register("story",
                    () -> AttachmentType.builder(() -> StoryProgress.EMPTY)
                            .serialize(StoryProgress.CODEC)
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer, StoryProgress.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<FlightMode>> FLIGHT =
            ATTACHMENT_TYPES.register("flight",
                    () -> AttachmentType.builder(() -> FlightMode.NONE)
                            .sync(FlightMode.STREAM_CODEC)
                            .build());

    // Live state only: synced to viewers, never saved.
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<GuardMode>> GUARD =
            ATTACHMENT_TYPES.register("guard",
                    () -> AttachmentType.builder(() -> GuardMode.DOWN)
                            .sync(GuardMode.STREAM_CODEC)
                            .build());

    /** How much more the guard can take, in percent. Only its owner sees it. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> GUARD_STRENGTH =
            ATTACHMENT_TYPES.register("guard_strength",
                    () -> AttachmentType.builder(() -> 100)
                            .sync((holder, viewer) -> holder == viewer, ByteBufCodecs.VAR_INT)
                            .build());

    // Saved, so logging out mid-drift does not turn it into a fall.
    /** Whether the player is in the air on Ki. Saved, because the game itself forgets it when they leave. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> ALOFT =
            ATTACHMENT_TYPES.register("aloft",
                    () -> AttachmentType.builder(() -> false)
                            .serialize(Codec.BOOL.fieldOf("aloft"))
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> FLIGHT_DRIFT =
            ATTACHMENT_TYPES.register("flight_drift",
                    () -> AttachmentType.builder(() -> false)
                            .serialize(Codec.BOOL.fieldOf("drifting"))
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Identifier, Integer>>> FORM_MASTERY =
            ATTACHMENT_TYPES.register("form_mastery",
                    () -> AttachmentType.<Map<Identifier, Integer>>builder(Map::of)
                            .serialize(Codec.unboundedMap(Identifier.CODEC, Codec.intRange(0, Integer.MAX_VALUE))
                                    .fieldOf("seconds"))
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer,
                                    ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT))
                            .build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Journey>> JOURNEY =
            ATTACHMENT_TYPES.register("journey",
                    () -> AttachmentType.builder(() -> Journey.EMPTY)
                            .serialize(Journey.CODEC)
                            .copyOnDeath()
                            .sync((holder, viewer) -> holder == viewer, Journey.STREAM_CODEC)
                            .build());

    // Live state only: synced to its owner, never saved.
    /** The fight a player has asked for, or {@link com.alex2k.dragonblocksuper.story.Challenges#NONE}. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Identifier>> CHALLENGE =
            ATTACHMENT_TYPES.register("challenge",
                    () -> AttachmentType.builder(() -> com.alex2k.dragonblocksuper.story.Challenges.NONE)
                            .sync((holder, viewer) -> holder == viewer, Identifier.STREAM_CODEC)
                            .build());

    /** Where the Dragon Balls of this player's round are, by number of stars. Empty while they sleep. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Map<Integer, BlockPos>>> BALL_PLACES =
            ATTACHMENT_TYPES.register("ball_places",
                    () -> AttachmentType.<Map<Integer, BlockPos>>builder(() -> Map.of())
                            .sync((holder, viewer) -> holder == viewer, ByteBufCodecs.map(HashMap::new,
                                    ByteBufCodecs.VAR_INT, BlockPos.STREAM_CODEC))
                            .build());

}
