package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.resources.Identifier;

public final class ChapterFights {
    private ChapterFights() {
    }

    public static void register() {
        register("oolong", 0, OolongFight::new);
        register("oolong_chase", 3, OolongChase::new);
        register("yamcha", 0, YamchaFight::new);
        register("pilaf_machine", 0, MachineFight::new);
        register("great_ape", 3, GreatApeFight::new);
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }

    private static void register(String name, int goal, Encounters.Factory factory) {
        Encounters.register(id(name), new Encounters.Type(goal, factory));
    }
}
