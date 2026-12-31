package com.alex2k.dragonblocksuper.player.form;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.data.Race;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class PlayerForms {
    private static final Map<Identifier, PlayerForm> FORMS = new LinkedHashMap<>();
    public static final Identifier BASE = id("base");
    /** Every Super Saiyan form shares one blond; only the style changes. */
    private static final int SUPER_SAIYAN_HAIR = 0xFFC91A;
    private static final int SUPER_SAIYAN_EYES = 0x2FB8A6;
    public static final int SUPER_SAIYAN_LEVEL = 18;
    public static final int SUPER_SAIYAN_2_LEVEL = 36;
    public static final int SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM = 90;
    public static final PlayerForm SUPER_SAIYAN = register(saiyan("super_saiyan", 0xFFC449,
            65, 360, 0.10F, 0.025F, 0.008F, 1.40F));
    public static final PlayerForm SUPER_SAIYAN_2 = register(saiyan("super_saiyan_2", 0xFFD83D,
            90, 600, 0.16F, 0.045F, 0.016F, 1.75F));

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

    public static synchronized List<PlayerForm> unlocked(Player player) {
        List<Identifier> ids = player.getExistingData(ModAttachments.UNLOCKED_FORM_IDS).orElse(List.of());
        return FORMS.values().stream().filter(form -> ids.contains(form.id())).toList();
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

    public static void checkProgressionUnlocks(ServerPlayer player) {
        if (!isSaiyan(player) || !player.hasData(ModAttachments.UNLOCKED_FORM_IDS)
                || isUnlocked(player, SUPER_SAIYAN_2.id())) {
            return;
        }
        int level = PlayerDataHelper.get(player).getLevel();
        if (level >= SUPER_SAIYAN_LEVEL && unlock(player, SUPER_SAIYAN.id())) {
            announceUnlock(player, SUPER_SAIYAN);
        }
        int masteredSeconds = player.getExistingData(ModAttachments.FORM_MASTERY).orElse(Map.of())
                .getOrDefault(SUPER_SAIYAN.id(), 0);
        if (level >= SUPER_SAIYAN_2_LEVEL && masteredSeconds >= SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM
                && unlock(player, SUPER_SAIYAN_2.id())) {
            announceUnlock(player, SUPER_SAIYAN_2);
        }
    }

    private static void announceUnlock(ServerPlayer player, PlayerForm form) {
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.form.unlocked",
                Component.translatable(form.translationKey())));
    }

    private static boolean isSaiyan(ServerPlayer player) {
        return PlayerDataHelper.get(player).getRace() == Race.SAIYAN;
    }

    private static PlayerForm saiyan(String path, int color, int chargeTicks, int masterySeconds,
                                    float activation, float drain, float masteredDrain, float multiplier) {
        return new PlayerForm(id(path), "screen.dragonblocksuper.forms." + path, chargeTicks, masterySeconds,
                activation, drain, masteredDrain, multiplier, color,
                id("models/entity/player/" + path + ".mesh"), SUPER_SAIYAN_HAIR, SUPER_SAIYAN_EYES,
                PlayerForms::isSaiyan);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }
}
