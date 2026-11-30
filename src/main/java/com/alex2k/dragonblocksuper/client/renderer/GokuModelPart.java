package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

enum GokuModelPart {
    BODY("goku"),
    BASE_HAIR("goku_base_hair"),
    SUPER_SAIYAN_HAIR("goku_super_saiyan_hair"),
    LEFT_ARM("goku_left_arm"),
    RIGHT_ARM("goku_right_arm");

    private final Identifier id;
    private final StandaloneModelKey<BlockStateModelPart> key;

    GokuModelPart(String path) {
        this.id = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "entity/" + path);
        this.key = new StandaloneModelKey<>(id::toString);
    }

    static void registerAll(ModelEvent.RegisterStandalone event) {
        for (GokuModelPart part : values()) {
            event.register(part.key, SimpleUnbakedStandaloneModel.simpleModelWrapper(part.id));
        }
    }

    BlockStateModelPart baked(ModelManager models) {
        return models.getStandaloneModel(key);
    }
}
