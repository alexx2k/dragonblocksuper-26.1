package com.alex2k.dragonblocksuper.client.mind;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.story.encounter.ImageTraining;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;

/** Eyes stay closed while the mind, or the world around the body, comes up. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
final class MindLoadingScreen extends LevelLoadingScreen {
    private MindLoadingScreen(LevelLoadTracker tracker, Reason reason) {
        super(tracker, reason);
        Meditation.close();
    }

    @SubscribeEvent
    public static void register(RegisterDimensionTransitionScreenEvent event) {
        event.registerIncomingEffect(ImageTraining.MIND, MindLoadingScreen::new);
        event.registerOutgoingEffect(ImageTraining.MIND, MindLoadingScreen::new);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xFF000000 | Meditation.DARK);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xFF000000 | Meditation.DARK);
    }
}
