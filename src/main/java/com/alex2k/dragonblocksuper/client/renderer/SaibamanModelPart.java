package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

enum SaibamanModelPart {
    HEAD("head", 0, 0.725F, -0.025F, 0),
    BODY("body", 0, 0, 0, 0),
    LEFT_ARM("left_arm", -0.2175F, 0.675F, -0.0125F, 1),
    RIGHT_ARM("right_arm", 0.2175F, 0.675F, -0.0125F, -1),
    LEFT_LEG("left_leg", -0.09F, 0.39F, 0.0125F, -1),
    RIGHT_LEG("right_leg", 0.09F, 0.39F, 0.0125F, 1);

    private final Identifier id;
    private final StandaloneModelKey<BlockStateModelPart> key;

    // Joint positions in blocks from the common foot origin. They match tools/saibaman/build_saibaman.py.
    final float pivotX;
    final float pivotY;
    final float pivotZ;
    final int swingDirection;

    SaibamanModelPart(String path, float pivotX, float pivotY, float pivotZ, int swingDirection) {
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.pivotZ = pivotZ;
        this.swingDirection = swingDirection;
        this.id = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "entity/saibaman/" + path);
        this.key = new StandaloneModelKey<>(id::toString);
    }

    static void registerAll(ModelEvent.RegisterStandalone event) {
        for (SaibamanModelPart part : values()) {
            event.register(part.key, SimpleUnbakedStandaloneModel.simpleModelWrapper(part.id));
        }
    }

    BlockStateModelPart baked(ModelManager models) {
        return models.getStandaloneModel(key);
    }
}
