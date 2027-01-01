package com.alex2k.dragonblocksuper.client.hud;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.combat.LockOn;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.input.ClientInputHandler;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.client.screen.CharacterScreen;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.player.sense.KiSense;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.pole.PoleState;
import com.alex2k.dragonblocksuper.player.pole.PowerPole;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Explains a control the first time it would help, once. A hint goes away when the player does what it says, or after
 * a while. Which ones were shown is kept on this computer, not in the world.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class Hints {
    private static final int SHOWN_TICKS = 220;
    /** Done sooner still leaves it readable for a moment. */
    private static final int SHORTEST = 40;
    private static final int PAUSE = 160;
    private static final int CHECK_EVERY = 10;
    private static final int WIDTH = 208;
    private static final double FIGHT_RANGE = 12;

    /** In the order they matter when several would fit. */
    private enum Hint {
        LOCK_ON(PixelIcon.CONTROL, minecraft -> ModKeyMappings.LOCK_ON, Hints::enemyNear,
                player -> LockOn.target() != null),
        BLOCK(PixelIcon.BLOCK, minecraft -> ModKeyMappings.BLOCK,
                player -> Abilities.has(player, Abilities.BLOCK) && enemyNear(player), Guard::isUp),
        DODGE(PixelIcon.DODGE, minecraft -> ModKeyMappings.DODGE,
                player -> Abilities.has(player, Abilities.DODGE) && enemyNear(player),
                player -> ModKeyMappings.DODGE.isDown()),
        FIRE(PixelIcon.FLAME, minecraft -> ModKeyMappings.USE_TECHNIQUE_1,
                player -> MoveCasting.book(player).current().isPresent() && enemyNear(player), MoveCasting::isCasting),
        CHARGE(PixelIcon.SPIRIT, minecraft -> ModKeyMappings.CHARGE_KI,
                player -> ClientPlayerData.getCurrentKi() < ClientPlayerData.getMaxKi() * 0.5F,
                player -> ClientInputHandler.isCharging()),
        PROFILE(PixelIcon.STRENGTH, minecraft -> ModKeyMappings.OPEN_CHARACTER_SCREEN, player -> canTrain(),
                player -> Minecraft.getInstance().screen instanceof CharacterScreen),
        MOVES(PixelIcon.WILLPOWER, minecraft -> ModKeyMappings.MOVE_SLOTS.get(1),
                player -> MoveCasting.book(player).inSlot(1).isPresent(),
                player -> MoveCasting.book(player).selected() > 0),
        FLIGHT(PixelIcon.FLIGHT, minecraft -> minecraft.options.keyJump,
                player -> Abilities.has(player, Abilities.FLIGHT), player -> FlightMode.of(player) != FlightMode.NONE),
        TRANSFORM(PixelIcon.ARROW, minecraft -> ModKeyMappings.SUPER_SAIYAN,
                player -> !PlayerForms.unlocked(player).isEmpty(), player -> PlayerForms.active(player).isPresent()),
        NIMBUS(PixelIcon.FLIGHT, minecraft -> minecraft.options.keyUse,
                player -> player.getInventory().contains(stack -> stack.is(ModItems.FLYING_NIMBUS)),
                player -> player.getVehicle() instanceof Nimbus),
        SENSE(PixelIcon.SENSE, minecraft -> ModKeyMappings.KI_SENSE,
                player -> Abilities.has(player, Abilities.KI_SENSE), KiSense::isOn),
        POLE(PixelIcon.POLE, minecraft -> minecraft.options.keyUse,
                player -> player.getMainHandItem().is(ModItems.POWER_POLE),
                player -> PowerPole.state(player).use() != PoleState.Use.NONE);

        private final PixelIcon icon;
        private final Function<Minecraft, KeyMapping> key;
        private final Predicate<LocalPlayer> useful;
        private final Predicate<LocalPlayer> done;

        Hint(PixelIcon icon, Function<Minecraft, KeyMapping> key, Predicate<LocalPlayer> useful,
             Predicate<LocalPlayer> done) {
            this.icon = icon;
            this.key = key;
            this.useful = useful;
            this.done = done;
        }

        private String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static Hint shown;
    private static int age;
    private static int endsAt;
    private static int pause = PAUSE;

    private Hints() {
    }

    private static boolean enemyNear(LocalPlayer player) {
        return !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(FIGHT_RANGE),
                entity -> entity instanceof Enemy && entity.isAlive() && player.hasLineOfSight(entity)).isEmpty();
    }

    private static boolean canTrain() {
        for (var type : AttributeType.values()) {
            int rank = ClientPlayerData.getAttribute(type);
            if (rank < AttributeProgressionService.MAX_TRAINING_RANK
                    && ClientPlayerData.getTrainingPoints() >= AttributeProgressionService.upgradeCost(rank)) {
                return true;
            }
        }
        return false;
    }

    private static boolean seen(Hint hint) {
        return ClientConfig.SEEN_HINTS.get().contains(hint.id());
    }

    private static void markSeen(Hint hint) {
        List<String> all = new ArrayList<>(ClientConfig.SEEN_HINTS.get());
        if (!all.contains(hint.id())) {
            all.add(hint.id());
            ClientConfig.SEEN_HINTS.set(all);
            ClientConfig.SEEN_HINTS.save();
        }
    }

    /** Shows every hint once more. */
    public static void startOver() {
        ClientConfig.SEEN_HINTS.set(List.of());
        ClientConfig.SEEN_HINTS.save();
        pause = PAUSE / 4;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || !ClientConfig.SHOW_HINTS.get() || ClientPlayerData.getMaxKi() <= 0) {
            shown = null;
            pause = PAUSE;
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        if (shown != null) {
            age++;
            if (shown.done.test(player)) {
                endsAt = Math.min(endsAt, Math.max(SHORTEST, age + 20));
            }
            if (age >= endsAt) {
                shown = null;
                pause = PAUSE;
            }
            return;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        if (minecraft.screen != null || player.isSpectator() || !player.isAlive() || player.tickCount % CHECK_EVERY != 0) {
            return;
        }
        for (Hint hint : Hint.values()) {
            if (!seen(hint) && hint.useful.test(player)) {
                // Someone who already does it needs no telling.
                markSeen(hint);
                if (!hint.done.test(player)) {
                    shown = hint;
                    age = 0;
                    endsAt = SHOWN_TICKS;
                    return;
                }
            }
        }
    }

    /** Above the hotbar and what vanilla writes there. */
    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        if (shown == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        float now = age + deltaTracker.getGameTimeDeltaPartialTick(false);
        float in = Mth.clamp(Math.min(now / 6, (endsAt - now) / 8), 0, 1);
        if (in <= 0.05F) {
            return;
        }
        var font = minecraft.font;
        var key = shown.key.apply(minecraft).getTranslatedKeyMessage();
        var text = font.split(Component.translatable("hint.dragonblocksuper." + shown.id(), key), WIDTH - 30);
        int height = 17 + text.size() * 9;
        int x = (g.guiWidth() - WIDTH) / 2;
        int y = Math.round(g.guiHeight() - 82 - height + (1 - in) * 10);
        int alpha = Math.round(255 * in);
        g.fill(x, y, x + WIDTH, y + height, Math.round(0xE0 * in) << 24 | 0x111B2E);
        g.outline(x, y, WIDTH, height, alpha << 24 | ClassicUi.CYAN & 0xFFFFFF);
        g.fill(x + 1, y + 1, x + 3, y + height - 1, alpha << 24 | ClassicUi.GOLD & 0xFFFFFF);
        g.pose().pushMatrix();
        g.pose().translate(x + 6, y + (height - 14) / 2.0F);
        g.pose().scale(2, 2);
        shown.icon.draw(g, 0, 0, alpha << 24 | ClassicUi.CYAN & 0xFFFFFF);
        g.pose().popMatrix();
        g.text(font, Component.translatable("hint.dragonblocksuper." + shown.id() + ".title"), x + 25, y + 4,
                alpha << 24 | ClassicUi.GOLD & 0xFFFFFF);
        for (int i = 0; i < text.size(); i++) {
            g.text(font, text.get(i), x + 25, y + 14 + i * 9, alpha << 24 | ClassicUi.TEXT & 0xFFFFFF);
        }
    }
}
