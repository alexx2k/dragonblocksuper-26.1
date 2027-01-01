package com.alex2k.dragonblocksuper.player.form;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ServerConfig;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.story.Story;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class PlayerForms {
    private static final Map<Identifier, PlayerForm> FORMS = new LinkedHashMap<>();
    public static final Identifier BASE = id("base");
    /** The most forms the wheel holds. */
    public static final int WHEEL_SIZE = 8;
    /** Every Super Saiyan form shares one blond; only the style changes. */
    private static final int SUPER_SAIYAN_HAIR = 0xFFC91A;
    private static final int SUPER_SAIYAN_EYES = 0x2FB8A6;
    public static final int SUPER_SAIYAN_LEVEL = 18;
    public static final int SUPER_SAIYAN_2_LEVEL = 36;
    public static final int SUPER_SAIYAN_3_LEVEL = 54;
    /** Seconds in Super Saiyan that open Super Saiyan 2, and in that one for Super Saiyan 3. */
    public static final int SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM = 90;
    public static final int SUPER_SAIYAN_2_SECONDS_FOR_NEXT_FORM = 240;
    // The last number is when it costs no Ki any more: soon for the first, and only after hours for the third.
    // Each form takes longer to master than the one before and has more to gain. A new one already beats the last mastered.
    public static final PlayerForm SUPER_SAIYAN = register(saiyan("super_saiyan", 0xFFC449,
            65, 500, 0.10F, 0.025F, 0.005F, 1.5F, 1.9F, 1800).withScene(FormScene.SUPER_SAIYAN));
    public static final PlayerForm SUPER_SAIYAN_2 = register(saiyan("super_saiyan_2", 0xFFD83D,
            90, 900, 0.16F, 0.045F, 0.012F, 2.0F, 2.9F, 4800));
    public static final PlayerForm SUPER_SAIYAN_3 = register(saiyan("super_saiyan_3", 0xFFE14D,
            120, 1300, 0.22F, 0.050F, 0.025F, 3.0F, 4.5F, 14400).withoutBrows().withScene(FormScene.SUPER_SAIYAN_3));

    public static final int MAX_POWER_LEVEL = 18;
    /** The one form of Humans. It starts below Super Saiyan, but training it keeps paying for much longer. */
    public static final PlayerForm MAX_POWER = register(new PlayerForm(id("max_power"), "screen.dragonblocksuper.forms.max_power",
            65, 2700, 0.10F, 0.025F, 0.010F, 3.5F, 0xEFF6FF, null, 0xFFFFFF, PlayerForms::isHuman)
            .withFreshMultiplier(1.45F).withControl(9000).withBulk(160).withScene(FormScene.MAX_POWER));

    private PlayerForms() {}

    /** Register the same definition on both sides during common mod initialization. */
    public static synchronized PlayerForm register(PlayerForm form) {
        if (BASE.equals(form.id()) || FORMS.putIfAbsent(form.id(), form) != null) {
            throw new IllegalArgumentException("Duplicate transformation ID: " + form.id());
        }
        return form;
    }

    public static synchronized Optional<PlayerForm> find(Identifier id) {
        return Optional.ofNullable(FORMS.get(id));
    }

    /** Every form there is, in the order they were registered. */
    public static synchronized List<PlayerForm> all() {
        return List.copyOf(FORMS.values());
    }

    public static synchronized List<PlayerForm> unlocked(Player player) {
        List<Identifier> ids = player.getExistingData(ModAttachments.UNLOCKED_FORM_IDS).orElse(List.of());
        return FORMS.values().stream().filter(form -> ids.contains(form.id())).toList();
    }

    /** The forms on the player's wheel, in order. Until they change it, that is everything they unlocked. */
    public static List<PlayerForm> wheel(Player player) {
        var pinned = player.getExistingData(ModAttachments.FORM_WHEEL);
        if (pinned.isEmpty()) {
            return unlocked(player).stream().limit(WHEEL_SIZE).toList();
        }
        return pinned.get().stream().filter(id -> isUnlocked(player, id)).map(PlayerForms::find)
                .flatMap(Optional::stream).limit(WHEEL_SIZE).toList();
    }

    public static void setWheel(ServerPlayer player, List<Identifier> ids) {
        if (ids.size() > WHEEL_SIZE || Set.copyOf(ids).size() != ids.size()
                || ids.stream().anyMatch(id -> find(id).isEmpty() || !isUnlocked(player, id))) {
            return;
        }
        var pinned = new ArrayList<>(ids);
        // Forms of an addon that is missing right now keep their place for when it returns.
        player.getExistingData(ModAttachments.FORM_WHEEL).orElse(List.of()).stream()
                .filter(id -> find(id).isEmpty()).forEach(pinned::add);
        player.setData(ModAttachments.FORM_WHEEL, List.copyOf(pinned));
    }

    /** How long a form has been held, from 0 to 1. */
    public static float mastery(Player player, PlayerForm form) {
        return Math.min(1, seconds(player, form) / (float) form.masterySeconds());
    }

    /** How far a form is trained, in seconds of a fight. See {@link FormTraining}. */
    public static int seconds(Player player, PlayerForm form) {
        return Math.min(form.trainingSeconds(),
                player.getExistingData(ModAttachments.FORM_MASTERY).orElse(Map.of()).getOrDefault(form.id(), 0));
    }

    /** Whether the player is in a form that costs them Ki. One they fully control is as good as their own self. */
    public static boolean isStrained(Player player) {
        return active(player).filter(form -> form.drain(seconds(player, form)) > 0).isPresent();
    }

    /** What the player's current form gives them, as far as they have mastered it. */
    public static PlayerForm.Power power(Player player) {
        return active(player).map(form -> form.power(mastery(player, form)).share(ServerConfig.FORM_POWER.get() / 100.0F))
                .orElse(PlayerForm.Power.BASE);
    }

    public static boolean isUnlocked(Player player, Identifier id) {
        return BASE.equals(id) || player.getExistingData(ModAttachments.UNLOCKED_FORM_IDS)
                .orElse(List.of()).contains(id);
    }

    public static Optional<PlayerForm> active(Player player) {
        return player.getExistingData(ModAttachments.ACTIVE_FORM).flatMap(PlayerForms::find);
    }

    public static Optional<PlayerForm> selected(Player player) {
        return player.getExistingData(ModAttachments.SELECTED_FORM)
                .flatMap(PlayerForms::find)
                .filter(form -> isUnlocked(player, form.id()))
                .or(() -> unlocked(player).stream().findFirst());
    }

    /** Grant a registered form from server-side progression code. Returns true for a new unlock. */
    public static boolean unlock(ServerPlayer player, Identifier id) {
        if (find(id).isEmpty()) {
            return false;
        }
        initializeUnlocks(player);
        var saved = player.getExistingData(ModAttachments.UNLOCKED_FORM_IDS);
        if (saved.isEmpty()) {
            return false;
        }
        var ids = new ArrayList<>(saved.get());
        if (ids.contains(id)) {
            return false;
        }
        ids.add(id);
        player.setData(ModAttachments.UNLOCKED_FORM_IDS, List.copyOf(ids));
        // A wheel the player arranged gets the new form at its end, if there is room.
        player.getExistingData(ModAttachments.FORM_WHEEL).filter(pinned -> !pinned.contains(id))
                .filter(pinned -> wheel(player).size() < WHEEL_SIZE).ifPresent(pinned -> {
                    var wheel = new ArrayList<>(pinned);
                    wheel.add(id);
                    player.setData(ModAttachments.FORM_WHEEL, List.copyOf(wheel));
                });
        return true;
    }

    /** Unlocks a form, for example as a reward, and tells the player. Forms meant for others stay locked. */
    public static boolean grant(ServerPlayer player, Identifier id) {
        var form = find(id).filter(found -> found.canUse().test(player)).orElse(null);
        if (form == null || !unlock(player, id)) {
            return false;
        }
        announceUnlock(player, form);
        return true;
    }

    public static void initializeUnlocks(ServerPlayer player) {
        if (player.hasData(ModAttachments.UNLOCKED_FORM_IDS)
                || player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                        .stream().noneMatch(appearance -> appearance.created())) {
            return;
        }
        var ids = new ArrayList<Identifier>();
        if (isSaiyan(player)) {
            int legacy = player.getExistingData(ModAttachments.UNLOCKED_FORMS).orElse(7);
            if ((legacy & 2) != 0) {
                ids.add(SUPER_SAIYAN.id());
            }
            if ((legacy & 4) != 0) {
                ids.add(SUPER_SAIYAN_2.id());
            }
        }
        player.setData(ModAttachments.UNLOCKED_FORM_IDS, List.copyOf(ids));
        player.getExistingData(ModAttachments.SUPER_SAIYAN_MASTERY).filter(seconds -> seconds > 0)
                .ifPresent(seconds -> player.setData(ModAttachments.FORM_MASTERY, Map.of(SUPER_SAIYAN.id(), seconds)));
    }

    /**
     * Super Saiyan and Max Power wait for the end of Chapter 1, so the story is played without it. Later chapters will teach it. Forms
     * unlocked before this rule stay unlocked.
     */
    public static void checkProgressionUnlocks(ServerPlayer player) {
        if (isHuman(player) && Story.progress(player).completed().contains(Story.FINALE)
                && PlayerDataHelper.get(player).getLevel() >= MAX_POWER_LEVEL && unlock(player, MAX_POWER.id())) {
            announceUnlock(player, MAX_POWER);
        }
        if (!isSaiyan(player) || !Story.progress(player).completed().contains(Story.FINALE) || !player.hasData(ModAttachments.UNLOCKED_FORM_IDS)
                || isUnlocked(player, SUPER_SAIYAN_3.id())) {
            return;
        }
        int level = PlayerDataHelper.get(player).getLevel();
        if (level >= SUPER_SAIYAN_LEVEL && unlock(player, SUPER_SAIYAN.id())) {
            announceUnlock(player, SUPER_SAIYAN);
        }
        var seconds = player.getExistingData(ModAttachments.FORM_MASTERY).orElse(Map.of());
        if (level >= SUPER_SAIYAN_2_LEVEL
                && seconds.getOrDefault(SUPER_SAIYAN.id(), 0) >= SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM
                && unlock(player, SUPER_SAIYAN_2.id())) {
            announceUnlock(player, SUPER_SAIYAN_2);
        }
        if (level >= SUPER_SAIYAN_3_LEVEL && isUnlocked(player, SUPER_SAIYAN_2.id())
                && seconds.getOrDefault(SUPER_SAIYAN_2.id(), 0) >= SUPER_SAIYAN_2_SECONDS_FOR_NEXT_FORM
                && unlock(player, SUPER_SAIYAN_3.id())) {
            announceUnlock(player, SUPER_SAIYAN_3);
        }
    }

    /** Whether training a form from one time to another may open the next one. */
    static boolean opensNext(PlayerForm form, int before, int after) {
        int needed = form.equals(SUPER_SAIYAN) ? SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM
                : form.equals(SUPER_SAIYAN_2) ? SUPER_SAIYAN_2_SECONDS_FOR_NEXT_FORM : Integer.MAX_VALUE;
        return before < needed && after >= needed;
    }

    private static void announceUnlock(ServerPlayer player, PlayerForm form) {
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.form.unlocked",
                Component.translatable(form.translationKey())));
    }

    private static boolean isSaiyan(ServerPlayer player) {
        return PlayerDataHelper.get(player).getRace() == Race.SAIYAN;
    }

    private static boolean isHuman(ServerPlayer player) {
        return PlayerDataHelper.get(player).getRace() == Race.HUMAN;
    }

    private static PlayerForm saiyan(String path, int color, int chargeTicks, int masterySeconds,
                                    float activation, float drain, float masteredDrain, float fresh,
                                    float multiplier, int controlSeconds) {
        return new PlayerForm(id(path), "screen.dragonblocksuper.forms." + path, chargeTicks, masterySeconds,
                activation, drain, masteredDrain, multiplier, color,
                id("models/entity/player/" + path + ".mesh"), SUPER_SAIYAN_HAIR, SUPER_SAIYAN_EYES,
                PlayerForms::isSaiyan).withFreshMultiplier(fresh).withControl(controlSeconds);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }
}
