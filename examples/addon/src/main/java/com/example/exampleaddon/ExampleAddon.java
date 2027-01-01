package com.example.exampleaddon;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** Registers everything. This runs on both the client and the server, which Dragon Block Super needs. */
@Mod(ExampleAddon.MODID)
public final class ExampleAddon {
    public static final String MODID = "exampleaddon";

    public ExampleAddon(IEventBus modBus) {
        ExampleMoves.register();
        ExampleSkills.register();
        ExampleLooks.register();
        ExampleItems.register(modBus);
        ExampleStory.register(modBus);
    }

    /** IDs are written into players' saves. Never rename one after a release. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
