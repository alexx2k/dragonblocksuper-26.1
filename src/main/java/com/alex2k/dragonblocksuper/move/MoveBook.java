package com.alex2k.dragonblocksuper.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * A player's own moves and the four ready to use. Saved, kept on death, and synced to its owner only.
 *
 * @param slots    the key of the move in each slot, or {@link #EMPTY_SLOT}
 * @param granted  moves that have already been given a first version, so deleting that one sticks
 */
public record MoveBook(List<PlayerMove> moves, List<Integer> slots, int selected, List<Identifier> granted,
                       int nextKey) {
    public static final int SLOTS = 4;
    public static final int MAX_MOVES = 12;
    public static final int EMPTY_SLOT = -1;
    public static final MoveBook EMPTY = new MoveBook(List.of(), List.of(), 0, List.of(), 0);

    public static final MapCodec<MoveBook> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            PlayerMove.CODEC.listOf().fieldOf("moves").forGetter(MoveBook::moves),
            Codec.INT.listOf().fieldOf("slots").forGetter(MoveBook::slots),
            Codec.INT.optionalFieldOf("selected", 0).forGetter(MoveBook::selected),
            Identifier.CODEC.listOf().optionalFieldOf("granted", List.of()).forGetter(MoveBook::granted),
            Codec.INT.optionalFieldOf("next_key", 0).forGetter(MoveBook::nextKey)
    ).apply(instance, MoveBook::new));

    public static final StreamCodec<ByteBuf, MoveBook> STREAM_CODEC = StreamCodec.composite(
            PlayerMove.STREAM_CODEC.apply(ByteBufCodecs.list()), MoveBook::moves,
            ByteBufCodecs.INT.apply(ByteBufCodecs.list()), MoveBook::slots,
            ByteBufCodecs.VAR_INT, MoveBook::selected,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), MoveBook::granted,
            ByteBufCodecs.VAR_INT, MoveBook::nextKey,
            MoveBook::new);

    public MoveBook {
        moves = List.copyOf(moves);
        granted = List.copyOf(granted);
        var filled = new ArrayList<Integer>();
        for (int i = 0; i < SLOTS; i++) {
            filled.add(i < slots.size() ? slots.get(i) : EMPTY_SLOT);
        }
        slots = List.copyOf(filled);
        selected = Math.clamp(selected, 0, SLOTS - 1);
        // Never hand out a key that is taken, even if the saved counter is wrong.
        for (PlayerMove move : moves) {
            nextKey = Math.max(nextKey, move.key() + 1);
        }
    }

    public Optional<PlayerMove> find(int key) {
        return moves.stream().filter(move -> move.key() == key).findFirst();
    }

    public Optional<PlayerMove> inSlot(int slot) {
        return slot < 0 || slot >= SLOTS ? Optional.empty() : find(slots.get(slot));
    }

    public Optional<PlayerMove> current() {
        return inSlot(selected);
    }

    /** The slot a move is in, or -1. */
    public int slotOf(int key) {
        return slots.indexOf(key);
    }

    /** Adds a move and puts it in the first empty slot, if there is one. */
    MoveBook with(PlayerMove move) {
        var list = new ArrayList<>(moves);
        list.add(move);
        var ready = new ArrayList<>(slots);
        for (int i = 0; i < SLOTS; i++) {
            if (inSlot(i).isEmpty()) {
                ready.set(i, move.key());
                break;
            }
        }
        return new MoveBook(list, ready, selected, granted, nextKey);
    }

    MoveBook replace(PlayerMove changed) {
        return new MoveBook(moves.stream().map(move -> move.key() == changed.key() ? changed : move).toList(),
                slots, selected, granted, nextKey);
    }

    MoveBook without(int key) {
        return new MoveBook(moves.stream().filter(move -> move.key() != key).toList(),
                slots.stream().map(slot -> slot == key ? EMPTY_SLOT : slot).toList(), selected, granted, nextKey);
    }

    MoveBook withoutKind(Identifier kind) {
        MoveBook book = this;
        for (PlayerMove move : moves) {
            if (move.move().equals(kind)) {
                book = book.without(move.key());
            }
        }
        return new MoveBook(book.moves, book.slots, book.selected,
                granted.stream().filter(id -> !id.equals(kind)).toList(), book.nextKey);
    }

    /** Puts a move in a slot. If it was in another, the two swap. Choosing the slot it is in takes it out. */
    MoveBook equip(int key, int slot) {
        var ready = new ArrayList<>(slots);
        int previous = slotOf(key);
        int replaced = ready.get(slot);
        ready.set(slot, previous == slot ? EMPTY_SLOT : key);
        if (previous >= 0 && previous != slot) {
            ready.set(previous, replaced);
        }
        return new MoveBook(moves, ready, selected, granted, nextKey);
    }

    MoveBook select(int slot) {
        return new MoveBook(moves, slots, slot, granted, nextKey);
    }

    MoveBook grant(Identifier kind) {
        if (granted.contains(kind)) {
            return this;
        }
        var list = new ArrayList<>(granted);
        list.add(kind);
        var marked = new MoveBook(moves, slots, selected, list, nextKey);
        return moves.size() >= MAX_MOVES ? marked : marked.with(PlayerMove.basic(nextKey, kind));
    }
}
