package com.alex2k.dragonblocksuper.client.look;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

/** Puts the look from the character creator on players, in every view. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class PlayerLooks {
    /** What the hair layer draws: the character, and the form they are in. */
    public static final ContextKey<Shown> SHOWN =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "character_look"));

    public record Shown(CharacterAppearance appearance, @Nullable PlayerForm form) {
        private int hairColor() {
            return form == null || form.hairMesh() == null ? appearance.hairColor() : form.hairColor();
        }

        private int eyeColor() {
            return form == null || form.eyeColor() == PlayerForm.OWN_EYES ? appearance.look().eyeColor()
                    : form.eyeColor();
        }
    }

    private PlayerLooks() {
    }

    @SubscribeEvent
    public static void onReload(EntityRenderersEvent.AddLayers event) {
        LookTextures.reload();
    }

    @SubscribeEvent
    public static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.<Avatar, AvatarRenderState>registerEntityModifier(rendererType(), (entity, state) -> {
            if (entity instanceof AbstractClientPlayer player) {
                show(state, shown(player));
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<AvatarRenderer<AbstractClientPlayer>> rendererType() {
        return (Class) AvatarRenderer.class;
    }

    private static Shown shown(AbstractClientPlayer player) {
        return new Shown(player.getExistingData(ModAttachments.CHARACTER_APPEARANCE).orElse(CharacterAppearance.DEFAULT),
                PlayerForms.active(player).orElse(null));
    }

    /** Dresses a figure. The character creator uses this for choices that are not saved yet. */
    public static void show(AvatarRenderState state, Shown shown) {
        state.setRenderData(SHOWN, shown);
        state.skin = dressed(state.skin, shown);
        // Clothes use the outer layer, so the player's settings for their own skin must not hide parts of them.
        state.showHat = state.showJacket = true;
        state.showLeftSleeve = state.showRightSleeve = true;
        state.showLeftPants = state.showRightPants = true;
    }

    /** Use this instead of the player's own skin when drawing their arms. */
    public static PlayerSkin skin(AbstractClientPlayer player) {
        return dressed(player.getSkin(), shown(player));
    }

    /** The composed picture for a look, for drawing parts of it in a menu. */
    public static Identifier texture(Shown shown, boolean slim) {
        return LookTextures.get(shown.appearance().look(), shown.hairColor(), shown.eyeColor(), slim);
    }

    private static PlayerSkin dressed(PlayerSkin own, Shown shown) {
        var texture = texture(shown, own.model() == PlayerModelType.SLIM);
        return new PlayerSkin(new ClientAsset.ResourceTexture(texture, texture), own.cape(), own.elytra(), own.model(),
                own.secure());
    }

    /** The bare arm in first person. Late, so anything that hides or replaces the arm goes first. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderArm(RenderArmEvent event) {
        var player = event.getPlayer();
        if (event.isCanceled()) {
            return;
        }
        boolean right = event.getArm() == HumanoidArm.RIGHT;
        AvatarRenderer<AbstractClientPlayer> renderer =
                net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        PlayerModel model = renderer.getModel();
        // The same steps as the game's own arm, with our texture.
        ModelPart arm = right ? model.rightArm : model.leftArm;
        arm.resetPose();
        arm.visible = true;
        model.rightSleeve.visible = true;
        model.leftSleeve.visible = true;
        arm.zRot = right ? 0.1F : -0.1F;
        event.getSubmitNodeCollector().submitModelPart(arm, event.getPoseStack(),
                RenderTypes.entityTranslucent(skin(player).body().texturePath()), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, null);
        event.setCanceled(true);
    }
}
