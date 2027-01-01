package com.alex2k.dragonblocksuper.player.ability;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/**
 * A change to one number in an edit file: a plain number replaces it, {@code {"multiply": 1.5}} and {@code {"add": 2}}
 * build on what it was, so edits from several mods can work together. With both, it multiplies first.
 */
public record NumberEdit(Optional<Double> set, double multiply, double add) {
    private static final Codec<Double> FINITE = Codec.DOUBLE.validate(value -> Double.isFinite(value)
            ? DataResult.success(value) : DataResult.error(() -> "Not a usable number: " + value));
    private static final Codec<NumberEdit> RELATIVE = RecordCodecBuilder.create(instance -> instance.group(
            FINITE.optionalFieldOf("multiply", 1.0).forGetter(NumberEdit::multiply),
            FINITE.optionalFieldOf("add", 0.0).forGetter(NumberEdit::add)
    ).apply(instance, (multiply, add) -> new NumberEdit(Optional.empty(), multiply, add)));

    public static final Codec<NumberEdit> CODEC = Codec.either(FINITE, RELATIVE).xmap(
            either -> either.map(value -> new NumberEdit(Optional.of(value), 1, 0), edit -> edit),
            edit -> edit.set().isPresent() ? Either.left(edit.set().get()) : Either.right(edit));

    public double apply(double value) {
        return set.orElse(value * multiply + add);
    }

    static double apply(Optional<NumberEdit> edit, double value) {
        return edit.map(change -> change.apply(value)).orElse(value);
    }
}
