package com.alex2k.dragonblocksuper.client.look;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.client.renderer.ScouterLayer;
import com.alex2k.dragonblocksuper.client.renderer.TurtleShellLayer;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.Look;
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
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.BlockItem;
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

    /** Whether a block is worn, like a carved pumpkin. The game only keeps its picture, which says nothing of its shape. */
    public static final ContextKey<Boolean> BLOCK_ON_HEAD =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "block_on_head"));

    /** @param change how the hair is still turning into that of the form, or null when it is done */
    public record Shown(CharacterAppearance appearance, @Nullable PlayerForm form, @Nullable HairChange change) {
        public Shown(CharacterAppearance appearance, @Nullable PlayerForm form) {
            this(appearance, form, null);
        }

        /** How strong they look: 0 for a normal player, 1 for the strongest of the creator. See {@link BodyShape}. */
        public float build() {
            float swollen = change == null ? bulk(form) : Mth.lerp(change.shape(), bulk(change.from()), bulk(form));
            return (appearance.look().body().build() + swollen) / 100.0F;
        }

        private static float bulk(@Nullable PlayerForm form) {
            return form == null ? 0 : form.bulk();
        }

        private int browColor() {
            return change == null ? browColor(form) : change.painted(browColor(change.from()), browColor(form)) & 0xFFFFFF;
        }

        private int eyeColor() {
            return change == null ? eyeColor(form) : change.painted(eyeColor(change.from()), eyeColor(form)) & 0xFFFFFF;
        }

        /** Brows that are gone look like skin. */
        private int browColor(@Nullable PlayerForm form) {
            var look = appearance.look();
            if (form != null && form.hidesBrows()) {
                return look.skin();
            } else if (form != null && form.hairMesh() != null) {
                return form.hairColor();
            }
            return look.browColor() == Look.MATCH_HAIR ? appearance.hairColor() : look.browColor();
        }

        private int eyeColor(@Nullable PlayerForm form) {
            return form == null || form.eyeColor() == PlayerForm.OWN_EYES ? appearance.look().eyeColor()
                    : form.eyeColor();
        }
    }

    private static final int SHADOW_LIGHT = net.minecraft.util.LightCoordsUtil.pack(0, 0);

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
                boolean shell = TurtleShellLayer.isWorn(player);
                state.setRenderData(TurtleShellLayer.WORN, shell);
                state.showCape &= !shell;
                ScouterLayer.extract(player, state);
                state.setRenderData(BLOCK_ON_HEAD, player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof BlockItem);
            } else if (entity.getExistingData(ModAttachments.SHADOW).isPresent()) {
                var shadow = entity.getData(ModAttachments.SHADOW);
                show(state, new Shown(shadow.appearance(), shadow.form().flatMap(PlayerForms::find).orElse(null)));
                if (shadow.dark()) {
                    // No light falls on it. What is left is the faint glow of its dimension.
                    state.lightCoords = SHADOW_LIGHT;
                }
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<AvatarRenderer<AbstractClientPlayer>> rendererType() {
        return (Class) AvatarRenderer.class;
    }

    private static Shown shown(AbstractClientPlayer player) {
        var appearance = player.getExistingData(ModAttachments.CHARACTER_APPEARANCE).orElse(CharacterAppearance.DEFAULT);
        var active = PlayerForms.active(player).orElse(null);
        // Only the first time is gradual.
        var change = AwakeningScene.hair(player);
        return change == null ? new Shown(appearance, AwakeningScene.shown(player, active))
                : new Shown(appearance, AwakeningScene.form(player), change);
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

    /** For the player's own arms in first person. Milder, as whole shoulders would fill the view. */
    public static BodyShape shape(AbstractClientPlayer player) {
        return BodyShape.of(shown(player).build() * 0.5F);
    }

    /** Use this instead of the player's own skin when drawing their arms. */
    public static PlayerSkin skin(AbstractClientPlayer player) {
        return dressed(player.getSkin(), shown(player));
    }

    /** The composed picture for a look, for drawing parts of it in a menu. */
    public static Identifier texture(Shown shown, boolean slim) {
        return LookTextures.get(shown.appearance().look(), shown.browColor(), shown.eyeColor(), slim);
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
        var shape = shape(player);
        arm.xScale = shape.arm();
        arm.zScale = shape.arm();
        event.getSubmitNodeCollector().submitModelPart(arm, event.getPoseStack(),
                RenderTypes.entityTranslucent(skin(player).body().texturePath()), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, null);
        event.setCanceled(true);
    }
}
