package com.alex2k.dragonblocksuper.command;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.party.Duels;
import com.alex2k.dragonblocksuper.party.Parties;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.Ability;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatModifiers;
import com.alex2k.dragonblocksuper.story.Demonstration;
import com.alex2k.dragonblocksuper.story.DragonHunt;
import com.alex2k.dragonblocksuper.story.Quests;
import com.alex2k.dragonblocksuper.story.Story;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * <pre>
 * /dbs get
 * /dbs set|add stats &lt;stat|all&gt; &lt;number&gt; [players]
 * /dbs set|add tp|ki &lt;number&gt; [players]
 * /dbs set race &lt;race&gt; [players]
 * /dbs learn|forget moves|skills &lt;name|all&gt; [players]
 * /dbs balls add|remove &lt;1 to 7|all&gt; [players]
 * /dbs story get|reset [players]
 * /dbs story set &lt;quest&gt; &lt;step&gt; [players]
 * /dbs party invite|remove &lt;player&gt;, accept, decline, leave
 * /dbs duel challenge &lt;player&gt;, accept, decline, give_up
 * /dbs character play|form &lt;name&gt; &lt;characters&gt;
 * </pre>
 * Everything but get, party and duel changes progression, so it is for operators only, like /xp. Without players it means yourself.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class DBSCommands {
    /** Keeps the level, which is the sum of all stats, far from overflowing. */
    private static final int MAX_STAT = 1_000_000;

    private static final DynamicCommandExceptionType UNKNOWN_QUEST = new DynamicCommandExceptionType(
            id -> Component.translatable("command.dragonblocksuper.unknown_quest", id));

    private static final DynamicCommandExceptionType NO_CHARACTER = new DynamicCommandExceptionType(
            name -> Component.translatable("command.dragonblocksuper.no_character", name));

    /** Changes one player. Returns what to tell whoever ran the command. */
    @FunctionalInterface
    private interface Change {
        Component apply(ServerPlayer player, int number);
    }

    private DBSCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dbs")
                .then(Commands.literal("get").executes(DBSCommands::get))
                .then(numbers("set", false).then(races()))
                .then(numbers("add", true))
                // Stands in for story events until there is a story. It makes something available in the profile, where
                // it still costs Training Points.
                .then(abilities("learn", true))
                .then(abilities("forget", false))
                .then(balls())
                .then(story())
                .then(character())
                .then(party())
                .then(duel()));
    }

    /** Open to everyone, as the buttons of the party screen are. */
    private static LiteralArgumentBuilder<CommandSourceStack> party() {
        return Commands.literal("party")
                .then(Commands.literal("invite").then(withPlayer(Parties::invite)))
                .then(Commands.literal("accept").executes(alone(player -> Parties.answer(player, true))))
                .then(Commands.literal("decline").executes(alone(player -> Parties.answer(player, false))))
                .then(Commands.literal("remove").then(withPlayer((player, other) -> Parties.dismiss(player, other.getUUID()))))
                .then(Commands.literal("leave").executes(alone(Parties::leave)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> duel() {
        return Commands.literal("duel")
                .then(Commands.literal("challenge").then(withPlayer(Duels::challenge)))
                .then(Commands.literal("accept").executes(alone(player -> Duels.answer(player, true))))
                .then(Commands.literal("decline").executes(alone(player -> Duels.answer(player, false))))
                .then(Commands.literal("give_up").executes(alone(Duels::giveUp)));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> withPlayer(BiConsumer<ServerPlayer, ServerPlayer> action) {
        return Commands.argument("player", EntityArgument.player()).executes(context -> {
            action.accept(context.getSource().getPlayerOrException(), EntityArgument.getPlayer(context, "player"));
            return 1;
        });
    }

    private static Command<CommandSourceStack> alone(Consumer<ServerPlayer> action) {
        return context -> {
            action.accept(context.getSource().getPlayerOrException());
            return 1;
        };
    }

    private static LiteralArgumentBuilder<CommandSourceStack> operator(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> numbers(String name, boolean add) {
        var stats = Commands.literal("stats");
        for (var type : AttributeType.values()) {
            stats.then(Commands.literal(type.id())
                    .then(number(add, 1, MAX_STAT, (player, n) -> changeStats(player, List.of(type), n, add))));
        }
        stats.then(Commands.literal("all").then(number(add, 1, MAX_STAT,
                (player, n) -> changeStats(player, List.of(AttributeType.values()), n, add))));
        return operator(name)
                .then(stats)
                .then(Commands.literal("tp")
                        .then(number(add, 0, Integer.MAX_VALUE, (player, n) -> changeTrainingPoints(player, n, add))))
                .then(Commands.literal("ki")
                        .then(number(add, 0, Integer.MAX_VALUE, (player, n) -> changeKi(player, n, add))));
    }

    /** Adding takes a negative number too, to take some away, as /xp does. */
    private static ArgumentBuilder<CommandSourceStack, ?> number(boolean add, int min, int max, Change change) {
        var range = add ? IntegerArgumentType.integer() : IntegerArgumentType.integer(min, max);
        return forPlayers(Commands.argument("number", range), true, change);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> races() {
        var races = Commands.literal("race");
        for (var race : Race.values()) {
            races.then(forPlayers(Commands.literal(race.name().toLowerCase(Locale.ROOT)), false, (player, n) -> {
                PlayerDataHelper.get(player).setRace(race);
                refresh(player);
                return Component.translatable("command.dragonblocksuper.race", player.getDisplayName(), raceName(race));
            }));
        }
        return races;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> abilities(String name, boolean teach) {
        var command = operator(name);
        for (var kind : Ability.Kind.values()) {
            var ofKind = Abilities.registered().stream().filter(ability -> ability.kind() == kind).toList();
            var page = Commands.literal(kind == Ability.Kind.MOVE ? "moves" : "skills");
            for (var ability : ofKind) {
                page.then(forPlayers(Commands.literal(commandName(ability.id())), false,
                        (player, n) -> changeAbilities(player, List.of(ability), teach)));
            }
            page.then(forPlayers(Commands.literal("all"), false,
                    (player, n) -> changeAbilities(player, ofKind, teach)));
            command.then(page);
        }
        if (teach) {
            var page = Commands.literal("forms");
            for (var form : PlayerForms.all()) {
                page.then(forPlayers(Commands.literal(commandName(form.id())), false,
                        (player, n) -> unlockForm(player, form)));
            }
            command.then(page);
        }
        return command;
    }

    /** The Dragon Balls a player has, for the search after Chapter 1. They are not items. */
    private static LiteralArgumentBuilder<CommandSourceStack> balls() {
        var command = operator("balls");
        for (boolean add : new boolean[] {true, false}) {
            var page = Commands.literal(add ? "add" : "remove");
            for (int stars = 1; stars <= Journey.BALLS; stars++) {
                int ball = 1 << stars - 1;
                page.then(forPlayers(Commands.literal(Integer.toString(stars)), false, (player, n) -> changeBalls(player, ball, add)));
            }
            page.then(forPlayers(Commands.literal("all"), false, (player, n) -> changeBalls(player, Journey.ALL_BALLS, add)));
            command.then(page);
        }
        return command;
    }

    private static Component changeBalls(ServerPlayer player, int balls, boolean add) {
        int before = Journey.of(player).balls();
        if (!DragonHunt.set(player, add ? before | balls : before & ~balls)) {
            return Component.translatable("command.dragonblocksuper.unchanged", player.getDisplayName());
        }
        var have = IntStream.rangeClosed(1, Journey.BALLS).filter(Journey.of(player)::hasBall).mapToObj(Integer::toString)
                .collect(Collectors.joining(", "));
        return Component.translatable("command.dragonblocksuper.balls" + (DragonHunt.isOpen(player) ? "" : "_later"),
                player.getDisplayName(), have.isEmpty() ? "0" : have);
    }

    /** For trying a form out. It skips the training, but not who the form is meant for. */
    private static Component unlockForm(ServerPlayer player, PlayerForm form) {
        return PlayerForms.grant(player, form.id())
                ? Component.translatable("command.dragonblocksuper.unlocked", player.getDisplayName(),
                        Component.translatable(form.translationKey()))
                : Component.translatable("command.dragonblocksuper.unchanged", player.getDisplayName());
    }

    /** Addon entries keep their namespace, so two mods can use the same name. */
    private static String commandName(Identifier id) {
        return id.getNamespace().equals(DragonBlockSuper.MODID) ? id.getPath() : id.toString();
    }

    /** Steps count from 1, as in the tracker's text keys. One past the last finishes the quest. No rewards are given. */
    private static LiteralArgumentBuilder<CommandSourceStack> story() {
        return operator("story")
                .then(forPlayers(Commands.literal("get"), false, (player, n) -> describeStory(player)))
                .then(forPlayers(Commands.literal("reset"), false, (player, n) -> {
                    Story.reset(player);
                    return describeStory(player);
                }))
                .then(Commands.literal("set").then(Commands.argument("quest", IdentifierArgument.id())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                Quests.all().keySet(), builder))
                        .then(Commands.argument("step", IntegerArgumentType.integer(1))
                                .executes(context -> setStory(context,
                                        List.of(context.getSource().getPlayerOrException())))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(context -> setStory(context,
                                                EntityArgument.getPlayers(context, "players")))))));
    }

    /** Only for looking at them: it plays a movement or shows another form, and changes nothing in the game. */
    private static LiteralArgumentBuilder<CommandSourceStack> character() {
        var play = Commands.literal("play");
        CharacterKind.all().flatMap(kind -> kind.forms().stream()).flatMap(form -> form.actions().keySet().stream())
                .distinct().sorted().forEach(name -> play.then(forCharacters(name, entity -> entity.play(name))));
        var form = Commands.literal("form");
        CharacterKind.all().filter(kind -> kind.forms().size() > 1).flatMap(kind -> kind.forms().stream())
                .forEach(shape -> form.then(forCharacters(shape.name(), entity -> entity.setForm(shape.name()))));
        return operator("character").then(play).then(form);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> forCharacters(String name,
                                                                            Predicate<CharacterEntity> change) {
        return Commands.literal(name).then(Commands.argument("characters", EntityArgument.entities())
                .executes(context -> {
                    long changed = EntityArgument.getEntities(context, "characters").stream()
                            .filter(entity -> entity instanceof CharacterEntity character && change.test(character))
                            .count();
                    if (changed == 0) {
                        throw NO_CHARACTER.create(name);
                    }
                    context.getSource().sendSuccess(() ->
                            Component.translatable("command.dragonblocksuper.character", name, changed), false);
                    return (int) changed;
                }));
    }

    private static int setStory(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> players)
            throws CommandSyntaxException {
        var id = IdentifierArgument.getId(context, "quest");
        if (Quests.find(id).isEmpty()) {
            throw UNKNOWN_QUEST.create(id.toString());
        }
        int step = IntegerArgumentType.getInteger(context, "step") - 1;
        for (var player : players) {
            Story.set(player, id, step);
            Component result = describeStory(player);
            context.getSource().sendSuccess(() -> result, true);
        }
        return players.size();
    }

    private static Component describeStory(ServerPlayer player) {
        var progress = Story.progress(player);
        var completed = ComponentUtils.formatList(progress.completed(), id -> Component.literal(id.toString()));
        return progress.quest().map(id -> Component.translatable("command.dragonblocksuper.story",
                        player.getDisplayName(), id.toString(), progress.step() + 1, progress.count(), completed))
                .orElseGet(() -> Component.translatable("command.dragonblocksuper.story_none",
                        player.getDisplayName(), completed));
    }

    /** Ends a command: run as it stands for yourself, or with players named after it. */
    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T forPlayers(T last, boolean numbered,
                                                                                 Change change) {
        return last
                .executes(context -> run(context, List.of(context.getSource().getPlayerOrException()), numbered, change))
                .then(Commands.argument("players", EntityArgument.players())
                        .executes(context -> run(context, EntityArgument.getPlayers(context, "players"), numbered,
                                change)));
    }

    private static int run(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> players,
                           boolean numbered, Change change) {
        int number = numbered ? IntegerArgumentType.getInteger(context, "number") : 0;
        for (var player : players) {
            Component result = change.apply(player, number);
            context.getSource().sendSuccess(() -> result, true);
        }
        return players.size();
    }

    private static Component changeStats(ServerPlayer player, List<AttributeType> types, int number, boolean add) {
        var attributes = PlayerDataHelper.get(player).getAttributes();
        for (var type : types) {
            long value = add ? (long) type.get(attributes) + number : number;
            type.set(attributes, (int) Math.clamp(value, 1L, (long) MAX_STAT));
        }
        refresh(player);
        var list = ComponentUtils.formatList(types, type ->
                Component.translatable(type.translationKey()).append(" " + type.get(attributes)));
        return Component.translatable("command.dragonblocksuper.now", player.getDisplayName(), list);
    }

    private static Component changeTrainingPoints(ServerPlayer player, int number, boolean add) {
        var data = PlayerDataHelper.get(player);
        long value = add ? (long) data.getTrainingPoints() + number : number;
        data.setTrainingPoints((int) Math.clamp(value, 0L, (long) Integer.MAX_VALUE));
        PlayerDataSync.sync(player);
        return Component.translatable("command.dragonblocksuper.now", player.getDisplayName(),
                data.getTrainingPoints() + " TP");
    }

    private static Component changeKi(ServerPlayer player, int number, boolean add) {
        var data = PlayerDataHelper.get(player);
        if (add) {
            PlayerResourceManager.addKi(data, number);
        } else {
            PlayerResourceManager.setKi(data, number);
        }
        PlayerDataSync.sync(player);
        return Component.translatable("command.dragonblocksuper.now", player.getDisplayName(),
                data.getResources().getCurrentKi() + " / " + PlayerStatCalculator.getMaxKi(data.getAttributes())
                        + " Ki");
    }

    private static Component changeAbilities(ServerPlayer player, List<Ability> abilities, boolean teach) {
        var changed = abilities.stream()
                .filter(ability -> teach ? Abilities.teach(player, ability) : Abilities.forget(player, ability))
                .toList();
        if (changed.isEmpty()) {
            return Component.translatable("command.dragonblocksuper.unchanged", player.getDisplayName());
        }
        return Component.translatable("command.dragonblocksuper." + (teach ? "taught" : "forgot"),
                player.getDisplayName(),
                ComponentUtils.formatList(changed, ability -> Component.translatable(ability.translationKey())));
    }

    private static int get(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var data = PlayerDataHelper.get(player);
        var attributes = data.getAttributes();
        var text = Component.translatable("command.dragonblocksuper.get", data.getLevel(), raceName(data.getRace()),
                data.getTrainingPoints(), data.getResources().getCurrentKi(),
                PlayerStatCalculator.getMaxKi(attributes));
        Arrays.stream(AttributeType.values()).forEach(type -> text.append("\n")
                .append(Component.translatable(type.translationKey())).append(" " + type.get(attributes)));
        context.getSource().sendSuccess(() -> text, false);
        return data.getLevel();
    }

    private static Component raceName(Race race) {
        return Component.translatable("screen.dragonblocksuper.creator.race." + race.name().toLowerCase(Locale.ROOT));
    }

    private static void refresh(ServerPlayer player) {
        var data = PlayerDataHelper.get(player);
        PlayerResourceManager.setKi(data, data.getResources().getCurrentKi());
        PlayerStatModifiers.apply(player);
        PlayerForms.checkProgressionUnlocks(player);
        Abilities.checkLevel(player);
        Demonstration.levelReached(player);
        PlayerDataSync.sync(player);
    }
}
