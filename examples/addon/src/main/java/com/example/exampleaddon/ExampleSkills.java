package com.example.exampleaddon;

import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.Ability;
import com.alex2k.dragonblocksuper.player.ability.SkillLevels;
import com.alex2k.dragonblocksuper.player.ability.SkillSetting;
import com.alex2k.dragonblocksuper.player.ability.SkillUseEvent;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.common.NeoForge;

final class ExampleSkills {
    /** A new skill: slow healing. Roshi shows it from level 10, and it costs 80 Training Points to learn. */
    static final Ability SECOND_WIND =
            new Ability(ExampleAddon.id("second_wind"), Ability.Kind.SKILL, 80, 10);
    /** A number that edit files can change. Read it each time with value(). */
    private static final SkillSetting HEALING = SkillSetting.register(SECOND_WIND, "healing", 1, 0, 20);

    private ExampleSkills() {
    }

    static void register() {
        Abilities.register(SECOND_WIND, player -> {
            if (player.tickCount % 100 == 0) {
                player.heal(HEALING.value() * SkillLevels.of(player, SECOND_WIND));
            }
        });
        // Two upgrades on the Skills tab, for 100 and 200 Training Points.
        SkillLevels.register(SECOND_WIND, 100, 200);

        // Changing a skill of the mod: nobody can dodge while slowed.
        NeoForge.EVENT_BUS.addListener((SkillUseEvent event) -> {
            if (event.skill().id().equals(Abilities.DODGE.id()) && event.player().hasEffect(MobEffects.SLOWNESS)) {
                event.setCanceled(true);
            }
        });
    }
}
