package com.example.exampleaddon;

import com.alex2k.dragonblocksuper.player.data.CharacterParts;
import com.alex2k.dragonblocksuper.player.form.FormScene;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;

/** A transformation, a hair style and clothes. */
final class ExampleLooks {
    /** For any race. The last quest step unlocks it. It keeps the player's own hair, as it has no mesh. */
    static final PlayerForm VIOLET_DAWN = new PlayerForm(
            ExampleAddon.id("violet_dawn"), "form.exampleaddon.violet_dawn",
            50, 400,                   // ticks to transform for a new one, and seconds of fighting to master it
            0.08F, 0.02F, 0.005F,      // share of maximum Ki to transform, then per second when new, and when mastered
            1.4F, 0x9B5CFF,            // damage once mastered, and the aura
            null, 0xFFFFFF, 0xB48CFF,  // hair mesh (none), its colour, and the eyes
            player -> true)            // who may use it. Runs often, so only look and change nothing
            .withControl(1500)         // from here on it costs no Ki
            .withScene(FormScene.DEFAULT.withLine("form.exampleaddon.violet_dawn.line"));

    private ExampleLooks() {
    }

    static void register() {
        PlayerForms.register(VIOLET_DAWN);
        CharacterParts.registerHair(ExampleAddon.id("afro"));
        CharacterParts.registerOutfit(ExampleAddon.id("tunic"));
    }
}
