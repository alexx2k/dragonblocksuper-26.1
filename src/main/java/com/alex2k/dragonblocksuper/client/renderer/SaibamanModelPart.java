package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

enum SaibamanModelPart {
    BODY("body", 0, 0, 0, 0),
    LEFT_ARM("left_arm", -0.1806F, 0.8091F, 0.0039F, 1),
    RIGHT_ARM("right_arm", 0.1806F, 0.8091F, 0.0039F, -1),
    LEFT_LEG("left_leg", -0.0635F, 0.4565F, 0.0039F, -1),
    RIGHT_LEG("right_leg", 0.0635F, 0.4565F, 0.0039F, 1);

    private final Identifier id;
    private final StandaloneModelKey<BlockStateModelPart> key;

    // Joint positions in the exported OBJ, measured from the common foot origin.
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
