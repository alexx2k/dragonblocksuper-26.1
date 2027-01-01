package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeight;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, DragonBlockSuper.MODID);

    /** On a scouter worn over the right eye. Without it the lens covers the left. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> RIGHT_EYE =
            COMPONENTS.registerComponentType("right_eye",
                    builder -> builder.persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC));

    /** Makes an item a training weight. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TrainingWeight>> TRAINING_WEIGHT =
            COMPONENTS.registerComponentType("training_weight",
                    builder -> builder.persistent(TrainingWeight.CODEC).networkSynchronized(TrainingWeight.STREAM_CODEC));

    private ModDataComponents() {
    }
}
