package com.alex2k.dragonblocksuper.command;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class DBSCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {

        event.getDispatcher().register(
                Commands.literal("dbs")

                        .then(
                                Commands.literal("get")
                                        .executes(context -> {
                                            var player = context.getSource().getPlayerOrException();

                                            var data = PlayerDataHelper.get(player);
                                            var attributes = data.getAttributes();
                                            var resources = data.getResources();

                                            int maxKi =
                                                    PlayerStatCalculator.getMaxKi(attributes);

                                            player.sendSystemMessage(
                                                    Component.literal(
                                                            "DBS Level: " + data.getLevel()
                                                                    + "\nRace: " + data.getRace()
                                                                    + "\n\nStrength: " + attributes.getStrength()
                                                                    + "\nVitality: " + attributes.getVitality()
                                                                    + "\nSpirit: " + attributes.getSpirit()
                                                                    + "\nAgility: " + attributes.getAgility()
                                                                    + "\nControl: " + attributes.getControl()
                                                                    + "\nWillpower: " + attributes.getWillpower()
                                                                    + "\n\nKi: " + resources.getCurrentKi()
                                                                    + " / " + maxKi
                                                    )
                                            );

                                            return 1;
                                        })
                        )

                        .then(
                                Commands.literal("set")

                                        .then(
                                                Commands.literal("strength")
                                                        .then(
                                                                Commands.argument(
                                                                                "value",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        setAttribute(context, "strength")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("vitality")
                                                        .then(
                                                                Commands.argument(
                                                                                "value",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        setAttribute(context, "vitality")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("spirit")
                                                        .then(
                                                                Commands.argument(
                                                                                "value",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        setAttribute(context, "spirit")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("agility")
                                                        .then(
                                                                Commands.argument(
                                                                                "value",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        setAttribute(context, "agility")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("control")
                                                        .then(
                                                                Commands.argument(
                                                                                "value",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        setAttribute(context, "control")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("willpower")
                                                        .then(
                                                                Commands.argument(
                                                                                "value",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        setAttribute(context, "willpower")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("ki")
                                                        .then(
                                                                Commands.argument(
                                                                                "value",
                                                                                IntegerArgumentType.integer(0)
                                                                        )
                                                                        .executes(DBSCommands::setKi)
                                                        )
                                        )

                                        .then(
                                                Commands.literal("race")

                                                        .then(
                                                                Commands.literal("human")
                                                                        .executes(
                                                                                context ->
                                                                                        setRace(context, Race.HUMAN)
                                                                        )
                                                        )

                                                        .then(
                                                                Commands.literal("saiyan")
                                                                        .executes(
                                                                                context ->
                                                                                        setRace(context, Race.SAIYAN)
                                                                        )
                                                        )
                                        )
                        )

                        .then(
                                Commands.literal("add")

                                        .then(
                                                Commands.literal("strength")
                                                        .then(
                                                                Commands.argument(
                                                                                "amount",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        addAttribute(context, "strength")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("vitality")
                                                        .then(
                                                                Commands.argument(
                                                                                "amount",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        addAttribute(context, "vitality")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("spirit")
                                                        .then(
                                                                Commands.argument(
                                                                                "amount",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        addAttribute(context, "spirit")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("agility")
                                                        .then(
                                                                Commands.argument(
                                                                                "amount",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        addAttribute(context, "agility")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("control")
                                                        .then(
                                                                Commands.argument(
                                                                                "amount",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        addAttribute(context, "control")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("willpower")
                                                        .then(
                                                                Commands.argument(
                                                                                "amount",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(
                                                                                context ->
                                                                                        addAttribute(context, "willpower")
                                                                        )
                                                        )
                                        )

                                        .then(
                                                Commands.literal("ki")
                                                        .then(
                                                                Commands.argument(
                                                                                "amount",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(DBSCommands::addKi)
                                                        )
                                        )

                                        .then(
                                                Commands.literal("xp")

                                                        .then(
                                                                Commands.literal("strength")
                                                                        .then(
                                                                                Commands.argument(
                                                                                                "amount",
                                                                                                IntegerArgumentType.integer(1)
                                                                                        )
                                                                                        .executes(
                                                                                                context ->
                                                                                                        addAttributeXp(
                                                                                                                context,
                                                                                                                AttributeType.STRENGTH
                                                                                                        )
                                                                                        )
                                                                        )
                                                        )

                                                        .then(
                                                                Commands.literal("vitality")
                                                                        .then(
                                                                                Commands.argument(
                                                                                                "amount",
                                                                                                IntegerArgumentType.integer(1)
                                                                                        )
                                                                                        .executes(
                                                                                                context ->
                                                                                                        addAttributeXp(
                                                                                                                context,
                                                                                                                AttributeType.VITALITY
                                                                                                        )
                                                                                        )
                                                                        )
                                                        )

                                                        .then(
                                                                Commands.literal("spirit")
                                                                        .then(
                                                                                Commands.argument(
                                                                                                "amount",
                                                                                                IntegerArgumentType.integer(1)
                                                                                        )
                                                                                        .executes(
                                                                                                context ->
                                                                                                        addAttributeXp(
                                                                                                                context,
                                                                                                                AttributeType.SPIRIT
                                                                                                        )
                                                                                        )
                                                                        )
                                                        )

                                                        .then(
                                                                Commands.literal("agility")
                                                                        .then(
                                                                                Commands.argument(
                                                                                                "amount",
                                                                                                IntegerArgumentType.integer(1)
                                                                                        )
                                                                                        .executes(
                                                                                                context ->
                                                                                                        addAttributeXp(
                                                                                                                context,
                                                                                                                AttributeType.AGILITY
                                                                                                        )
                                                                                        )
                                                                        )
                                                        )

                                                        .then(
                                                                Commands.literal("control")
                                                                        .then(
                                                                                Commands.argument(
                                                                                                "amount",
                                                                                                IntegerArgumentType.integer(1)
                                                                                        )
                                                                                        .executes(
                                                                                                context ->
                                                                                                        addAttributeXp(
                                                                                                                context,
                                                                                                                AttributeType.CONTROL
                                                                                                        )
                                                                                        )
                                                                        )
                                                        )

                                                        .then(
                                                                Commands.literal("willpower")
                                                                        .then(
                                                                                Commands.argument(
                                                                                                "amount",
                                                                                                IntegerArgumentType.integer(1)
                                                                                        )
                                                                                        .executes(
                                                                                                context ->
                                                                                                        addAttributeXp(
                                                                                                                context,
                                                                                                                AttributeType.WILLPOWER
                                                                                                        )
                                                                                        )
                                                                        )
                                                        )
                                        )
                        )
        );
    }

    private static int setAttribute(
            CommandContext<CommandSourceStack> context,
            String attribute
    ) throws CommandSyntaxException {

        var player = context.getSource().getPlayerOrException();
        int value = IntegerArgumentType.getInteger(context, "value");

        var attributes = PlayerDataHelper.get(player).getAttributes();

        switch (attribute) {
            case "strength" -> attributes.setStrength(value);
            case "vitality" -> attributes.setVitality(value);
            case "spirit" -> attributes.setSpirit(value);
            case "agility" -> attributes.setAgility(value);
            case "control" -> attributes.setControl(value);
            case "willpower" -> attributes.setWillpower(value);
        }

        player.sendSystemMessage(
                Component.literal(attribute + " set to " + value)
        );

        return 1;
    }

    private static int addAttribute(
            CommandContext<CommandSourceStack> context,
            String attribute
    ) throws CommandSyntaxException {

        var player = context.getSource().getPlayerOrException();
        int amount = IntegerArgumentType.getInteger(context, "amount");

        var attributes = PlayerDataHelper.get(player).getAttributes();

        switch (attribute) {
            case "strength" ->
                    attributes.setStrength(attributes.getStrength() + amount);

            case "vitality" ->
                    attributes.setVitality(attributes.getVitality() + amount);

            case "spirit" ->
                    attributes.setSpirit(attributes.getSpirit() + amount);

            case "agility" ->
                    attributes.setAgility(attributes.getAgility() + amount);

            case "control" ->
                    attributes.setControl(attributes.getControl() + amount);

            case "willpower" ->
                    attributes.setWillpower(attributes.getWillpower() + amount);
        }

        player.sendSystemMessage(
                Component.literal(attribute + " increased by " + amount)
        );

        return 1;
    }

    private static int addAttributeXp(
            CommandContext<CommandSourceStack> context,
            AttributeType type
    ) throws CommandSyntaxException {

        var player = context.getSource().getPlayerOrException();
        int amount = IntegerArgumentType.getInteger(context, "amount");

        AttributeProgressionService.addXp(
                player,
                type,
                amount
        );

        PlayerDataSync.sync(player);

        player.sendSystemMessage(
                Component.literal(
                        "Added " + amount + " XP to " + type.name()
                )
        );

        return 1;
    }

    private static int setKi(
            CommandContext<CommandSourceStack> context
    ) throws CommandSyntaxException {

        var player = context.getSource().getPlayerOrException();
        int value = IntegerArgumentType.getInteger(context, "value");

        var data = PlayerDataHelper.get(player);

        PlayerResourceManager.setKi(data, value);

        player.sendSystemMessage(
                Component.literal("Ki set to " + data.getResources().getCurrentKi())
        );

        return 1;
    }

    private static int addKi(
            CommandContext<CommandSourceStack> context
    ) throws CommandSyntaxException {

        var player = context.getSource().getPlayerOrException();

        int amount = IntegerArgumentType.getInteger(context, "amount");

        var data = PlayerDataHelper.get(player);

        PlayerResourceManager.addKi(data, amount);

        player.sendSystemMessage(
                Component.literal(
                        "Ki: " + data.getResources().getCurrentKi()
                )
        );

        return 1;
    }

    private static int setRace(
            CommandContext<CommandSourceStack> context,
            Race race
    ) throws CommandSyntaxException {

        var player = context.getSource().getPlayerOrException();

        PlayerDataHelper.get(player).setRace(race);

        player.sendSystemMessage(
                Component.literal("Race set to " + race.name())
        );

        return 1;
    }
}