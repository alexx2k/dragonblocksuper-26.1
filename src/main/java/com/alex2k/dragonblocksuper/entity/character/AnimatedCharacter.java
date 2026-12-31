package com.alex2k.dragonblocksuper.entity.character;

/** Anything drawn with one of the character models. */
public interface AnimatedCharacter {
    CharacterKind kind();

    CharacterMotion motion();

    /** Whether it holds its weapon, for characters that have one. */
    default boolean isArmed() {
        return true;
    }
}
