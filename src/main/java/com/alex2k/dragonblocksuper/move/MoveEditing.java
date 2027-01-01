package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Creating and changing a player's own moves. Everything a client asks for is checked here. */
public final class MoveEditing {
    private MoveEditing() {
    }

    private static boolean canEdit(ServerPlayer player) {
        // Not in the middle of using one.
        return player.isAlive() && !player.isSpectator() && !MoveCasting.isCasting(player)
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created();
    }

    private static void save(ServerPlayer player, MoveBook book) {
        if (!book.equals(MoveCasting.book(player))) {
            player.setData(ModAttachments.MOVE_BOOK, book);
        }
    }

    /** Every learned move comes with a first version of it, once. Also brings older characters up to date. */
    public static void grantLearned(ServerPlayer player) {
        var book = MoveCasting.book(player);
        for (Move move : Moves.all()) {
            if (Abilities.hasLearned(player, move.id())) {
                book = book.grant(move.id());
            }
        }
        save(player, book);
    }

    /** Takes away every version of a forgotten move, and gives back what was spent on them. */
    public static void forget(ServerPlayer player, Identifier kind) {
        if (MoveCasting.isCasting(player)) {
            MoveCasting.cancel(player);
        }
        var book = MoveCasting.book(player);
        refund(player, book.moves().stream().filter(move -> move.move().equals(kind))
                .mapToInt(PlayerMove::invested).sum());
        save(player, book.withoutKind(kind));
    }

    public static void create(ServerPlayer player, Identifier kind, String name, int color, int core,
                              MoveTrim trim) {
        var book = MoveCasting.book(player);
        if (!canEdit(player) || book.moves().size() >= MoveBook.MAX_MOVES || Moves.find(kind).isEmpty()
                || !Abilities.hasLearned(player, kind) || !validColors(color, core)) {
            return;
        }
        save(player, book.with(PlayerMove.basic(book.nextKey(), kind)
                .styled(PlayerMove.cleanName(name), color, core, trim)));
        Feats.grant(player, "own_move");
    }

    public static void restyle(ServerPlayer player, int key, String name, int color, int core,
                              MoveTrim trim) {
        var book = MoveCasting.book(player);
        if (canEdit(player) && validColors(color, core)) {
            book.find(key).ifPresent(move ->
                    save(player, book.replace(move.styled(PlayerMove.cleanName(name), color, core, trim))));
        }
    }

    private static boolean validColors(int color, int core) {
        return (color == PlayerMove.AURA_COLOR || (color & 0xFF000000) == 0) && (core & 0xFF000000) == 0;
    }

    public static void upgrade(ServerPlayer player, int key, PlayerMove.Upgrade upgrade) {
        var book = MoveCasting.book(player);
        var move = book.find(key).orElse(null);
        if (!canEdit(player) || move == null || move.level(upgrade) >= PlayerMove.MAX_LEVEL) {
            return;
        }
        var data = PlayerDataHelper.get(player);
        int cost = PlayerMove.upgradeCost(move.level(upgrade));
        if (data.getTrainingPoints() < cost) {
            return;
        }
        data.setTrainingPoints(data.getTrainingPoints() - cost);
        save(player, book.replace(move.raised(upgrade)));
        PlayerDataSync.sync(player);
    }

    /** Gives back everything spent on it, so trying things out is never a mistake. */
    public static void delete(ServerPlayer player, int key) {
        var book = MoveCasting.book(player);
        var move = book.find(key).orElse(null);
        if (canEdit(player) && move != null) {
            save(player, book.without(key));
            refund(player, move.invested());
        }
    }

    private static void refund(ServerPlayer player, int points) {
        if (points > 0) {
            AttributeProgressionService.awardTrainingPoints(player, points);
            PlayerDataSync.sync(player);
        }
    }

    public static void equip(ServerPlayer player, int key, int slot) {
        var book = MoveCasting.book(player);
        if (canEdit(player) && slot >= 0 && slot < MoveBook.SLOTS && book.find(key).isPresent()) {
            save(player, book.equip(key, slot));
        }
    }

    public static void select(ServerPlayer player, int slot) {
        if (player.isAlive() && slot >= 0 && slot < MoveBook.SLOTS) {
            save(player, MoveCasting.book(player).select(slot));
        }
    }
}
