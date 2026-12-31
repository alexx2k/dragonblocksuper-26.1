package com.alex2k.dragonblocksuper.player.data;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * The hair styles and clothes in the character creator, in the order it shows them. Addons add theirs with
 * {@link #registerHair} and {@link #registerOutfit}; ADDONS.md lists the files each one needs.
 *
 * <p>Characters save a part by name: just {@code vegeta} for the mod's own and {@code myaddon:afro} for an addon's. A name
 * that is not registered stays saved and is shown as the first style until its addon is back.
 */
public final class CharacterParts {
    public static final String BALD = "bald";
    /** Longest name, which also has to fit in packets and character codes. */
    static final int MAX_NAME = 64;

    // Saved with characters: never rename one. Meshes and pictures come from tools/hair.
    private static final List<String> HAIR = new ArrayList<>(List.of("spiky", "vegeta", "raditz", "gohan", "vegito",
            "broly", "caulifla", "kale", "trunks", "android_18", "videl", BALD));
    private static final List<String> OUTFITS = new ArrayList<>(List.of("gi", "saiyan", "street"));

    private CharacterParts() {
    }

    /** Register the same style on both sides during common mod construction. */
    public static synchronized Identifier registerHair(Identifier id) {
        return register(HAIR, id);
    }

    /** Register the same clothes on both sides during common mod construction. */
    public static synchronized Identifier registerOutfit(Identifier id) {
        return register(OUTFITS, id);
    }

    private static Identifier register(List<String> parts, Identifier id) {
        String name = id.toString();
        if (id.getNamespace().equals(DragonBlockSuper.MODID) || name.length() > MAX_NAME) {
            throw new IllegalArgumentException("Use your own namespace and at most " + MAX_NAME + " characters: " + id);
        }
        if (parts.contains(name)) {
            throw new IllegalArgumentException("Duplicate character part: " + id);
        }
        parts.add(name);
        return id;
    }

    public static synchronized List<String> hairStyles() {
        return List.copyOf(HAIR);
    }

    public static synchronized List<String> outfits() {
        return List.copyOf(OUTFITS);
    }

    public static synchronized boolean isHair(String name) {
        return HAIR.contains(name);
    }

    public static synchronized boolean isOutfit(String name) {
        return OUTFITS.contains(name);
    }

    /** The full ID of a registered part, whose namespace holds its files. */
    public static Identifier id(String name) {
        return name.contains(":") ? Identifier.parse(name)
                : Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, name);
    }
}
