package com.alex2k.dragonblocksuper.story.entity;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.item.ModItems;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Reusable quest target. Only the server's step transition can put a reward into an inventory. */
public final class StoryProp extends StoryNpc implements ItemSupplier {
    public StoryProp(EntityType<? extends StoryProp> type, Level level, String path) {
        super(type, level, Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path));
        setNoAi(true);
        setGlowingTag(true);
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(npcId().getPath().equals("rubble") ? Items.COBBLED_DEEPSLATE : ModItems.CAPSULE_STORAGE_SMALL.get());
    }
}
