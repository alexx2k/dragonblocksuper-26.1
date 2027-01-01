package com.example.exampleaddon;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.story.Challenges;
import com.alex2k.dragonblocksuper.story.QuestStepEvent;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What the quest files of this addon need from code: a character, a place, a fight and something to count. The quest
 * itself is data/exampleaddon/quest/hermits_favour.json.
 */
final class ExampleStory {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(ExampleAddon.MODID);

    /** Who this is in quest files. Its name comes from npc.exampleaddon.hermit in the language file. */
    static final Identifier HERMIT_ID = ExampleAddon.id("hermit");
    static final DeferredHolder<EntityType<?>, EntityType<StoryNpc>> HERMIT = ENTITIES.registerEntityType("hermit",
            (type, level) -> new StoryNpc(type, level, HERMIT_ID), MobCategory.MISC,
            builder -> builder.sized(0.6F, 1.95F).eyeHeight(1.65F).clientTrackingRange(8).fireImmune()
                    .noLootTable().noSave());

    /** A place. The world picks a clear spot 80 to 140 blocks from Goku's house, once, and remembers it. */
    static final Identifier CAMP = ExampleAddon.id("hermit_camp");
    static final Identifier AMBUSH = ExampleAddon.id("husk_ambush");
    static final Identifier MONSTER_BEATEN = ExampleAddon.id("monster_beaten");

    private ExampleStory() {
    }

    static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(HERMIT.get(),
                Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.25).build()));

        StorySites.register(new StorySites.Site(CAMP, Optional.of(StorySites.CAMP), 80, 140, true,
                List.of(new StorySites.Resident(HERMIT, 2, 1))));
        Encounters.register(AMBUSH, new Encounters.Type(HuskAmbush.HUSKS, HuskAmbush::new));

        // Players who finished the quest can fight it again from the journal, for up to 30 Training Points.
        Challenges.register(new Challenges.Challenge(AMBUSH, CAMP, ExampleAddon.id("hermits_favour"), 30, false));

        // Counts for the quest step of type "trigger". On any other step this does nothing.
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer player) {
                Story.trigger(player, MONSTER_BEATEN);
            }
        });
        // Reacting to a quest of the mod: full hunger after Goku's spar.
        NeoForge.EVENT_BUS.addListener((QuestStepEvent event) -> {
            if (event.quest().equals(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "ch1/radar_girl"))
                    && event.step().equals("step3")) {
                event.player().getFoodData().eat(20, 1);
            }
        });
    }
}
