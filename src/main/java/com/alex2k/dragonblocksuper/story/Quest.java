package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

/**
 * One quest, read from {@code data/<namespace>/quest/<path>.json}. The file says what happens and who speaks. All text
 * lives in the language file, under the keys built at the bottom.
 *
 * @param requires quests that must be finished first
 * @param reminder who says the reminder line when there is nothing else to say
 * @param radar    whether the way there is only shown to a player carrying the Dragon Radar
 */
public record Quest(List<Identifier> requires, Identifier reminder, boolean radar, List<Step> steps, Rewards rewards) {
    /** Names in quest files. This mod's own need no namespace. */
    public static final Codec<Identifier> NAME = Codec.STRING.comapFlatMap(
            text -> Identifier.read(text.indexOf(':') < 0 ? DragonBlockSuper.MODID + ":" + text : text),
            Identifier::toString);

    public static final Codec<Quest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            NAME.listOf().optionalFieldOf("requires", List.of()).forGetter(Quest::requires),
            NAME.fieldOf("reminder").forGetter(Quest::reminder),
            Codec.BOOL.optionalFieldOf("radar", false).forGetter(Quest::radar),
            ExtraCodecs.nonEmptyList(Step.CODEC.listOf()).fieldOf("steps").forGetter(Quest::steps),
            Rewards.CODEC.optionalFieldOf("rewards", Rewards.NONE).forGetter(Quest::rewards)
    ).apply(instance, Quest::new));

    public enum Type implements StringRepresentable {
        /** Hear a character out. */
        TALK,
        /** Use the site’s named object or mount. */
        INTERACT,
        /** Come within {@code radius} blocks of the site. */
        REACH,
        /** Hand a character {@code count} items from a tag. */
        DELIVER,
        /** Raise any attribute. */
        UPGRADE,
        /** Win a fight, or see a scene to its end. */
        ENCOUNTER;

        static final Codec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param intro who speaks before a hand-in
     * @param lines who speaks once the step is done, or while talking for {@link Type#TALK}
     */
    public record Step(Type type, Optional<Identifier> site, Optional<Identifier> npc, Optional<Identifier> encounter,
                       Optional<TagKey<Item>> item, int count, int radius, List<Identifier> intro,
                       List<Identifier> lines, Rewards rewards) {
        static final Codec<Step> CODEC = RecordCodecBuilder.<Step>create(instance -> instance.group(
                Type.CODEC.fieldOf("type").forGetter(Step::type),
                NAME.optionalFieldOf("site").forGetter(Step::site),
                NAME.optionalFieldOf("npc").forGetter(Step::npc),
                NAME.optionalFieldOf("encounter").forGetter(Step::encounter),
                TagKey.hashedCodec(Registries.ITEM).optionalFieldOf("item").forGetter(Step::item),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(Step::count),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("radius", 16).forGetter(Step::radius),
                NAME.listOf().optionalFieldOf("intro", List.of()).forGetter(Step::intro),
                NAME.listOf().optionalFieldOf("lines", List.of()).forGetter(Step::lines),
                Rewards.CODEC.optionalFieldOf("rewards", Rewards.NONE).forGetter(Step::rewards)
        ).apply(instance, Step::new)).validate(Step::check);

        private DataResult<Step> check() {
            String missing = switch (type) {
                case INTERACT -> site.isEmpty() ? "site" : npc.isEmpty() ? "npc" : null;
                case TALK -> npc.isEmpty() ? "npc" : lines.isEmpty() ? "lines" : null;
                case REACH -> site.isEmpty() ? "site" : null;
                case DELIVER -> npc.isEmpty() ? "npc" : item.isEmpty() ? "item" : null;
                case ENCOUNTER -> encounter.isEmpty() ? "encounter" : site.isEmpty() ? "site" : null;
                case UPGRADE -> null;
            };
            return missing == null ? DataResult.success(this)
                    : DataResult.error(() -> "A " + type.getSerializedName() + " step needs \"" + missing + "\"");
        }
    }

    /** @param dragonBalls story balls that light up in the profile, by number of stars. They are never items. */
    public record Rewards(int trainingPoints, List<Item> items, List<Integer> dragonBalls) {
        public static final Rewards NONE = new Rewards(0, List.of(), List.of());

        static final Codec<Rewards> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("training_points", 0).forGetter(Rewards::trainingPoints),
                BuiltInRegistries.ITEM.byNameCodec().listOf().optionalFieldOf("items", List.of())
                        .forGetter(Rewards::items),
                Codec.intRange(1, 7).listOf().optionalFieldOf("dragon_balls", List.of())
                        .forGetter(Rewards::dragonBalls)
        ).apply(instance, Rewards::new));
    }

    // Text keys. Steps and lines count from 1, as in docs/STORY_CHAPTER_1.md.

    public static String titleKey(Identifier quest) {
        return key(quest) + ".title";
    }

    public static String stepKey(Identifier quest, int step) {
        return key(quest) + ".step" + (step + 1);
    }

    public static String lineKey(Identifier quest, int step, int line) {
        return stepKey(quest, step) + ".line" + (line + 1);
    }

    public static String introKey(Identifier quest, int step, int line) {
        return stepKey(quest, step) + ".intro" + (line + 1);
    }

    public static String reminderKey(Identifier quest) {
        return key(quest) + ".reminder";
    }

    public static String speakerKey(Identifier npc) {
        return "npc." + npc.getNamespace() + "." + npc.getPath();
    }

    private static String key(Identifier quest) {
        return "quest." + quest.getNamespace() + "." + quest.getPath().replace('/', '.');
    }
}
