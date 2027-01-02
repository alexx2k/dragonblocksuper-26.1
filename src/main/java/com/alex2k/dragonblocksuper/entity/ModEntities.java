package com.alex2k.dragonblocksuper.entity;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.ki.KiBurstEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.entity.wild.WildCreature;
import com.alex2k.dragonblocksuper.entity.wild.WildEnemy;
import com.alex2k.dragonblocksuper.story.entity.BearThief;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import com.alex2k.dragonblocksuper.story.entity.StoryProp;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {

    public static final DeferredRegister.Entities ENTITY_TYPES =
            DeferredRegister.createEntities(DragonBlockSuper.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<GokuEntity>> GOKU =
            ENTITY_TYPES.registerEntityType(
                    "goku", GokuEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.7F, 2.36F).eyeHeight(1.75F).clientTrackingRange(8)
            );

    public static final DeferredHolder<EntityType<?>, EntityType<SaibamanEntity>> SAIBAMAN =
            ENTITY_TYPES.registerEntityType(
                    "saibaman", SaibamanEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(0.5F, 1.15F).eyeHeight(0.98F).clientTrackingRange(8)
            );

    public static final DeferredHolder<EntityType<?>, EntityType<KiProjectileEntity>>
            KI_PROJECTILE = ENTITY_TYPES.registerEntityType(
            "ki_projectile",
            KiProjectileEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .sized(0.4F, 0.4F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
    );

    // Both are over within seconds and never saved.
    public static final DeferredHolder<EntityType<?>, EntityType<KiWaveEntity>> KI_WAVE =
            ENTITY_TYPES.registerEntityType("ki_wave", KiWaveEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.1F, 0.1F).clientTrackingRange(8).updateInterval(1).fireImmune()
                            .noSummon().noSave());
    public static final DeferredHolder<EntityType<?>, EntityType<KiBurstEntity>> KI_BURST =
            ENTITY_TYPES.registerEntityType("ki_burst", KiBurstEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.1F, 0.1F).clientTrackingRange(8).fireImmune().noSummon().noSave());

    /** Put there and remembered by {@link com.alex2k.dragonblocksuper.story.DragonHunt}. */
    public static final DeferredHolder<EntityType<?>, EntityType<DragonBallEntity>> DRAGON_BALL =
            ENTITY_TYPES.registerEntityType("dragon_ball", DragonBallEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.42F, 0.4F).clientTrackingRange(8).updateInterval(10).fireImmune()
                            .noSummon().noSave().noLootTable());

    // Characters of the story. They are placed by the world's story sites and never saved with it. IDs are permanent.
    public static final DeferredHolder<EntityType<?>, EntityType<StoryNpc>> BULMA =
            friendly("bulma", StoryNpc.BULMA, 0.6F, 1.7F, 1.55F);
    public static final DeferredHolder<EntityType<?>, EntityType<StoryNpc>> CHILD_GOKU =
            friendly("child_goku", StoryNpc.GOKU, 0.6F, 1.25F, 1.05F);
    public static final DeferredHolder<EntityType<?>, EntityType<StoryNpc>> TURTLE =
            friendly("turtle", StoryNpc.TURTLE, 1.2F, 0.45F, 0.3F);

    public static final DeferredHolder<EntityType<?>, EntityType<BearThief>> BEAR_THIEF =
            ENTITY_TYPES.registerEntityType("bear_thief", BearThief::new, MobCategory.MISC,
                    builder -> builder.sized(0.6F, 1.95F).eyeHeight(1.74F).clientTrackingRange(8)
                            .fireImmune().noLootTable().noSave());

    public static final DeferredHolder<EntityType<?>, EntityType<StoryNpc>> GRANDMA =
            friendly("grandma", Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "grandma"), 0.6F, 1.95F, 1.65F);
    public static final DeferredHolder<EntityType<?>, EntityType<StoryProp>> CAPSULE = prop("dropped_capsule");
    public static final DeferredHolder<EntityType<?>, EntityType<StoryProp>> RUBBLE = prop("rubble");

    private static DeferredHolder<EntityType<?>, EntityType<StoryProp>> prop(String path) {
        return ENTITY_TYPES.registerEntityType(path, (type, level) -> new StoryProp(type, level, path),
                MobCategory.MISC, builder -> builder.sized(0.9F, 0.9F).eyeHeight(0.55F).clientTrackingRange(8)
                        .fireImmune().noLootTable().noSave());
    }

    /** Story sites use the same permanent entity types and models as the spawn eggs. */
    public static final Map<CharacterKind, DeferredHolder<EntityType<?>, EntityType<CharacterEntity>>> CHARACTERS =
            characters(CharacterKind.MASTER_ROSHI, CharacterKind.FLYING_NIMBUS, CharacterKind.OOLONG,
                    CharacterKind.YAMCHA, CharacterKind.PUAR, CharacterKind.OX_KING, CharacterKind.CHILD_CHI_CHI,
                    CharacterKind.PILAF, CharacterKind.SHU, CharacterKind.MAI, CharacterKind.PILAF_MACHINE,
                    CharacterKind.GREAT_APE, CharacterKind.SHENRON, CharacterKind.KID_KRILLIN, CharacterKind.LAUNCH,
                    CharacterKind.JACKIE_CHUN, CharacterKind.NAM, CharacterKind.BACTERIAN, CharacterKind.GIRAN,
                    CharacterKind.ANNOUNCER, CharacterKind.OFFICER, CharacterKind.JADE, CharacterKind.WINE,
                    CharacterKind.IVORY, CharacterKind.SHARK, CharacterKind.BOULDER, CharacterKind.GUM,
                    CharacterKind.MARKED_STONE);

    private static Map<CharacterKind, DeferredHolder<EntityType<?>, EntityType<CharacterEntity>>> characters(
            CharacterKind... kinds) {
        var types = new LinkedHashMap<CharacterKind, DeferredHolder<EntityType<?>, EntityType<CharacterEntity>>>();
        for (var kind : kinds) {
            var form = kind.form(0);
            types.put(kind, ENTITY_TYPES.registerEntityType(kind.id(),
                    (type, level) -> kind == CharacterKind.FLYING_NIMBUS
                            ? new Nimbus(type, level) : new StoryNpc(type, level, kind), MobCategory.MISC,
                    builder -> builder.sized(form.width(), form.height()).eyeHeight(form.eyes())
                            .clientTrackingRange(form.height() > 5 ? 12 : 8)
                            .updateInterval(kind == CharacterKind.FLYING_NIMBUS ? 1 : 3).noLootTable()));
        }
        return Collections.unmodifiableMap(types);
    }

    /** Dinosaurs, bandits and robots. Saved with the world like any other creature. IDs are permanent. */
    public static final Map<WildCreature.Species, DeferredHolder<EntityType<?>, EntityType<WildCreature>>> WILD = wild();

    private static Map<WildCreature.Species, DeferredHolder<EntityType<?>, EntityType<WildCreature>>> wild() {
        var types = new EnumMap<WildCreature.Species, DeferredHolder<EntityType<?>, EntityType<WildCreature>>>(
                WildCreature.Species.class);
        for (var species : WildCreature.Species.values()) {
            var form = species.kind.form(0);
            types.put(species, ENTITY_TYPES.registerEntityType(species.kind.id(),
                    (type, level) -> species.hostile() ? new WildEnemy(type, level, species)
                            : new WildCreature(type, level, species),
                    species.hostile() ? MobCategory.MONSTER : MobCategory.CREATURE,
                    builder -> {
                        builder.sized(form.width(), form.height()).eyeHeight(form.eyes())
                                .clientTrackingRange(form.height() > 4 ? 10 : 8);
                        return species.hostile() ? builder.notInPeaceful() : builder;
                    }));
        }
        return Collections.unmodifiableMap(types);
    }

    private static DeferredHolder<EntityType<?>, EntityType<StoryNpc>> friendly(
            String name, Identifier npc, float width, float height, float eyes) {
        return ENTITY_TYPES.registerEntityType(name, (type, level) -> new StoryNpc(type, level, npc),
                MobCategory.MISC, builder -> builder.sized(width, height).eyeHeight(eyes).clientTrackingRange(8)
                        .fireImmune().noLootTable().noSave());
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SAIBAMAN.get(), SaibamanEntity.createAttributes().build());
        event.put(GOKU.get(), Mob.createMobAttributes().build());
        event.put(BULMA.get(), Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.25).build());
        event.put(CHILD_GOKU.get(), Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.32).build());
        event.put(GRANDMA.get(), Mob.createMobAttributes().build());
        event.put(CAPSULE.get(), Mob.createMobAttributes().build());
        event.put(RUBBLE.get(), Mob.createMobAttributes().build());
        event.put(TURTLE.get(), Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.1).build());
        event.put(BEAR_THIEF.get(), BearThief.createAttributes().build());
        WILD.forEach((species, type) -> event.put(type.get(), species.attributes()));
        CHARACTERS.forEach((kind, type) -> event.put(type.get(), Mob.createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                // The giants step over what would stop a person.
                .add(Attributes.STEP_HEIGHT, Math.max(0.6, kind.form(0).height() * 0.3)).build()));
    }
}
