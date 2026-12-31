package com.alex2k.dragonblocksuper.client.look;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.screen.CharacterCreatorScreen;
import com.alex2k.dragonblocksuper.player.data.CharacterCode;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * {@code /dbslook export} and {@code /dbslook import [code]}. They run on the player's own game, so anyone may use them.
 * Importing opens the creator with the character in it: nothing changes until it is saved there.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class CharacterCodeCommand {
    private static final String KEY = "command.dragonblocksuper.look.";

    private CharacterCodeCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dbslook")
                .then(Commands.literal("export").executes(context -> export(context.getSource())))
                .then(Commands.literal("import")
                        .executes(context -> read(context.getSource(),
                                Minecraft.getInstance().keyboardHandler.getClipboard()))
                        .then(Commands.argument("code", StringArgumentType.greedyString())
                                .executes(context -> read(context.getSource(),
                                        StringArgumentType.getString(context, "code"))))));
    }

    private static int export(CommandSourceStack source) {
        var minecraft = Minecraft.getInstance();
        var appearance = minecraft.player.getData(ModAttachments.CHARACTER_APPEARANCE);
        String code = new CharacterCode(ClientPlayerData.getRace(), appearance).write();
        minecraft.keyboardHandler.setClipboard(code);
        source.sendSuccess(() -> Component.translatable(KEY + "exported", Component.literal(code).withStyle(style ->
                style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent.CopyToClipboard(code)))), false);
        return 1;
    }

    private static int read(CommandSourceStack source, String text) {
        var code = CharacterCode.read(text);
        if (code.isEmpty()) {
            source.sendFailure(Component.translatable(KEY + "invalid"));
            return 0;
        }
        CharacterCreatorScreen.openWith(code.get());
        return 1;
    }
}
