package com.alex2k.dragonblocksuper.entity.character;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * What a character can look like and do. Actions are only movement: playing one never hits, costs or changes anything.
 * Each form uses the model of the same name.
 */
public record CharacterKind(String id, List<Form> forms) {
    /** @param width hitbox width in blocks. 0 keeps the size of the entity type. */
    public record Form(String name, float width, float height, float eyes, Map<String, Integer> actions) {
        /** @param actions names with their length in ticks, as in {@code tools/chapter_1/moves.py} */
        static Form of(String name, float width, float height, float eyes, Object... actions) {
            var lengths = new LinkedHashMap<String, Integer>();
            for (int i = 0; i < actions.length; i += 2) {
                lengths.put((String) actions[i], (Integer) actions[i + 1]);
            }
            return new Form(name, width, height, eyes, lengths);
        }
    }

    public static final String PUNCH = "punch";

    private static final Map<String, CharacterKind> ALL = new LinkedHashMap<>();

    public static final CharacterKind BULMA = kind("bulma", Form.of("bulma", 0, 0, 0, PUNCH, 11));
    public static final CharacterKind CHILD_GOKU = kind("child_goku",
            Form.of("child_goku", 0, 0, 0, PUNCH, 11, "eat", 54, "hop_back", 17),
            Form.of("child_goku_no_tail", 0, 0, 0, PUNCH, 11, "eat", 54, "hop_back", 17),
            Form.of("child_goku_training", 0, 0, 0,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "eat", 54, "hop_back", 17,
                    "spin", 46, "kamehameha_charge", 66, "kamehameha", 98, "double_kick", 28),
            Form.of("child_goku_training_tail", 0, 0, 0,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "eat", 54, "hop_back", 17,
                    "spin", 46, "kamehameha_charge", 66, "kamehameha", 98, "double_kick", 28));
    public static final CharacterKind BEAR_THIEF = kind("bear_thief",
            Form.of("bear_thief", 0, 0, 0, PUNCH, 12, "chop", 74));
    public static final CharacterKind MASTER_ROSHI = kind("master_roshi",
            Form.of("roshi", 0.6F, 1.7F, 1.45F, PUNCH, 11, "kamehameha_charge", 66,
                    "show_blast", 34, "show_wave", 96, "show_bomb", 72, "show_burst", 62, "show_barrage", 66,
                    "show_flash", 56, "show_disc", 58, "show_heavy_blow", 46, "show_focus", 90),
            Form.of("roshi_bulk", 0.9F, 2.2F, 1.95F, PUNCH, 11, "kamehameha", 98),
            Form.of("teacher", 0.6F, 1.7F, 1.45F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "throw_left", 27, "teach", 42));
    public static final CharacterKind FLYING_NIMBUS = kind("flying_nimbus",
            Form.of("flying_nimbus", 1.9F, 0.65F, 0.4F));
    public static final CharacterKind OOLONG = kind("oolong",
            Form.of("oolong_pig", 0.8F, 1.05F, 0.75F, PUNCH, 11, "caught", 48),
            Form.of("oolong_demon", 1.4F, 2.9F, 2.4F, PUNCH, 11, "swipe", 32));
    public static final CharacterKind YAMCHA = kind("yamcha",
            Form.of("yamcha", 0.6F, 1.85F, 1.6F, PUNCH, 11, "wolf_fang", 46));
    public static final CharacterKind PUAR = kind("puar",
            Form.of("puar", 0.6F, 0.95F, 0.6F, "cheer", 36, "scared", 34, "look", 44),
            Form.of("puar_scissors", 0.7F, 1.1F, 0.6F, "snip", 34, "cut", 42));
    public static final CharacterKind OX_KING = kind("ox_king",
            Form.of("ox_king", 1.5F, 3.0F, 2.5F, PUNCH, 11));
    public static final CharacterKind CHILD_CHI_CHI = kind("child_chi_chi",
            Form.of("chi_chi", 0.6F, 1.25F, 0.95F, PUNCH, 11));
    public static final CharacterKind PILAF = kind("pilaf",
            Form.of("pilaf", 0.7F, 1.15F, 0.65F, PUNCH, 11, "tantrum", 50));
    public static final CharacterKind SHU = kind("shu", Form.of("shu", 0.6F, 1.05F, 0.75F, PUNCH, 11));
    public static final CharacterKind MAI = kind("mai", Form.of("mai", 0.6F, 1.75F, 1.55F, PUNCH, 11));
    public static final CharacterKind PILAF_MACHINE = kind("pilaf_machine",
            Form.of("pilaf_machine", 2.0F, 3.9F, 3.4F, "stomp", 42, "rocket_fist", 64, "claws", 50));
    public static final CharacterKind GREAT_APE = kind("great_ape",
            Form.of("great_ape", 3.4F, 6.8F, 5.8F, "roar", 66, "stomp", 52, "throw", 64, "off_balance", 72,
                    "tail_cut", 80));
    public static final CharacterKind SHENRON = kind("shenron",
            Form.of("shenron", 5.0F, 12.0F, 9.5F, "speak", 74));

    // Met between quests, see the package "wild".
    public static final CharacterKind TYRANNOSAUR = kind("tyrannosaur",
            Form.of("tyrannosaur", 2.2F, 4.5F, 4.4F, PUNCH, 18, "bite", 56, "roar", 56));
    public static final CharacterKind RAPTOR = kind("raptor",
            Form.of("raptor", 0.8F, 1.75F, 1.7F, PUNCH, 12, "pounce", 42, "call", 32));
    public static final CharacterKind GRAZER = kind("grazer",
            Form.of("grazer", 1.9F, 2.2F, 1.7F, PUNCH, 18, "charge", 60, "graze", 66));
    public static final CharacterKind BANDIT = kind("bandit",
            Form.of("bandit", 0.6F, 1.9F, 1.6F, PUNCH, 12, "smash", 46));
    public static final CharacterKind PATROL_ROBOT = kind("patrol_robot",
            Form.of("patrol_robot", 0.8F, 1.45F, 1.2F, PUNCH, 11, "blast", 42, "scan", 48));

    // Chapter 2. tools/chapter_2/install.py prints the actions.
    public static final CharacterKind KID_KRILLIN = kind("kid_krillin",
            Form.of("kid_krillin_gi", 0.6F, 1.2F, 0.95F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "hold_nose", 44, "surprised", 26),
            Form.of("kid_krillin_monk", 0.6F, 1.2F, 0.95F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "hold_nose", 44, "surprised", 26));
    public static final CharacterKind LAUNCH = kind("launch",
            Form.of("launch_blue", 0.6F, 1.75F, 1.5F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "sneeze", 40, "serve", 36),
            Form.of("launch_blonde", 0.6F, 1.75F, 1.5F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "sneeze", 40, "shoot", 52));
    public static final CharacterKind JACKIE_CHUN = kind("jackie_chun",
            Form.of("jackie_chun", 0.6F, 1.75F, 1.5F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "kamehameha_charge", 66,
                    "kamehameha", 98, "double_kick", 28, "gust", 40, "dance", 60, "explain", 42,
                    "step_aside", 20));
    public static final CharacterKind NAM = kind("nam",
            Form.of("nam", 0.6F, 1.8F, 1.55F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "cross_dive", 60, "pray", 42,
                    "step_aside", 20));
    public static final CharacterKind BACTERIAN = kind("bacterian",
            Form.of("bacterian", 1.3F, 2.2F, 1.8F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "breath", 58, "slam", 46));
    public static final CharacterKind GIRAN = kind("giran",
            Form.of("giran", 1.4F, 2.3F, 1.85F,
                    PUNCH, 15, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "flung", 26,
                    "down", 72, "asleep", 158, "spit_gum", 44, "tail_swipe", 44, "fly", 60));
    public static final CharacterKind ANNOUNCER = kind("announcer",
            Form.of("official", 0.6F, 1.8F, 1.6F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32, "talk", 30, "count", 28,
                    "declare", 46));
    public static final CharacterKind OFFICER = kind("officer",
            Form.of("officer", 0.6F, 1.8F, 1.6F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32));
    public static final CharacterKind JADE = kind("jade",
            Form.of("jade", 0.6F, 1.8F, 1.6F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32));
    public static final CharacterKind WINE = kind("wine",
            Form.of("wine", 0.6F, 1.8F, 1.6F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32));
    public static final CharacterKind IVORY = kind("ivory",
            Form.of("ivory", 0.6F, 1.75F, 1.55F,
                    PUNCH, 11, "combo", 42, "cheer", 38, "give_up", 42, "bow", 30, "push", 44, "sick", 70,
                    "flung", 26, "down", 72, "asleep", 158, "jump_kick", 32));
    public static final CharacterKind SHARK = kind("shark",
            Form.of("shark", 1.4F, 0.9F, 0.6F,
                    "swim", 20, "bite", 22));
    public static final CharacterKind BOULDER = kind("boulder",
            Form.of("boulder", 2.3F, 2.3F, 1.2F,
                    "roll", 40));
    public static final CharacterKind GUM = kind("gum",
            Form.of("gum", 0.6F, 0.6F, 0.3F));
    public static final CharacterKind MARKED_STONE = kind("marked_stone",
            Form.of("marked_stone", 0.3F, 0.2F, 0.1F));

    private static CharacterKind kind(String id, Form... forms) {
        var kind = new CharacterKind(id, List.of(forms));
        ALL.put(id, kind);
        return kind;
    }

    public static Stream<CharacterKind> all() {
        return ALL.values().stream();
    }

    public Form form(int index) {
        return forms.get(Math.clamp(index, 0, forms.size() - 1));
    }

    /** The form's index, or -1. */
    public int find(String form) {
        for (int i = 0; i < forms.size(); i++) {
            if (forms.get(i).name().equals(form)) {
                return i;
            }
        }
        return -1;
    }
}
