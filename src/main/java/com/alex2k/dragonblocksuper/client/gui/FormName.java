package com.alex2k.dragonblocksuper.client.gui;

import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/** The name of a form for places where there may not be room for all of it. */
public final class FormName {
    private FormName() {
    }

    /** The full name if it fits, otherwise the short one, if the language file has one. */
    public static Component fitting(Font font, PlayerForm form, int width) {
        var name = Component.translatable(form.translationKey());
        return font.width(name) > width && Language.getInstance().has(form.shortKey())
                ? Component.translatable(form.shortKey()) : name;
    }
}
