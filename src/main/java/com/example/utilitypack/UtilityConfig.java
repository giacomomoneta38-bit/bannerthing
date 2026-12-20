package com.example.utilitypack;

import com.example.utilitypack.core.Trigger;
import net.minecraftforge.common.ForgeConfigSpec;

/** config/utilitypack-common.toml */
public final class UtilityConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.BooleanValue CHOPPER_ENABLED;
    private static final ForgeConfigSpec.BooleanValue REQUIRE_AXE;
    private static final ForgeConfigSpec.IntValue MAX_LOGS;
    private static final ForgeConfigSpec.IntValue MAX_RADIUS;
    private static final ForgeConfigSpec.IntValue MIN_LEAVES;
    private static final ForgeConfigSpec.IntValue MAX_SECONDS;
    private static final ForgeConfigSpec.BooleanValue SHOW_PROGRESS;
    private static final ForgeConfigSpec.BooleanValue REPLANT;
    private static final ForgeConfigSpec.BooleanValue REPLANT_NEEDS_SAPLING;

    private static final ForgeConfigSpec.BooleanValue OVERCLOCK_ENABLED;
    private static final ForgeConfigSpec.ConfigValue<String> DEFAULT_TRIGGER;
    private static final ForgeConfigSpec.IntValue GIVE_LEVEL;
    private static final ForgeConfigSpec.BooleanValue SLOW_OTHER_PLAYERS;
    private static final ForgeConfigSpec.IntValue SYRINGE_SECONDS;
    private static final ForgeConfigSpec.IntValue COMEDOWN_SECONDS;
    private static final ForgeConfigSpec.BooleanValue AFTERIMAGES;
    private static final ForgeConfigSpec.BooleanValue ECHO_HITS;

    private static final ForgeConfigSpec.BooleanValue SMELT_ENABLED;
    private static final ForgeConfigSpec.BooleanValue SMELT_EVERYTHING;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("treeChopper");
        CHOPPER_ENABLED = b.comment("Hold sneak while mining a log to chop the whole tree.")
                .define("enabled", true);
        REQUIRE_AXE = b.comment("Only chop trees when holding an axe.")
                .define("requireAxe", false);
        MAX_LOGS = b.comment("Most logs one chop can take down.")
                .defineInRange("maxLogs", 256, 2, 2048);
        MAX_RADIUS = b.comment("How far (in blocks, sideways) from the log you hit to look for more of the tree.")
                .defineInRange("maxRadius", 12, 2, 32);
        MIN_LEAVES = b.comment("A log pile only counts as a tree if it touches at least this many naturally grown leaves.",
                        "This keeps player-built log structures safe.")
                .defineInRange("minNaturalLeaves", 3, 0, 64);
        MAX_SECONDS = b.comment("Longest a single chop may take, in seconds. 0 = no limit (exactly the time of mining every log).")
                .defineInRange("maxSeconds", 0, 0, 3600);
        SHOW_PROGRESS = b.comment("Show a progress readout above the hotbar while chopping.")
                .define("showProgress", true);
        REPLANT = b.comment("Plant a sapling where the tree stood.")
                .define("replant", true);
        REPLANT_NEEDS_SAPLING = b.comment("If true, a sapling is taken from the player's inventory to replant. If false, replanting is free.")
                .define("replantNeedsSapling", false);
        b.pop();

        b.push("overclock");
        OVERCLOCK_ENABLED = b.comment("Turns the whole /sandy module on or off.")
                .define("enabled", true);
        DEFAULT_TRIGGER = b.comment("Trigger new players start with: swap (F key), sneak (double-tap sneak) or command.",
                        "Each player can change theirs with /sandy trigger <type>.")
                .define("defaultTrigger", "swap", o -> o instanceof String str && Trigger.parse(str) != null);
        GIVE_LEVEL = b.comment("Permission level needed for /sandy give and /sandy syringe.")
                .defineInRange("giveLevel", 2, 0, 4);
        SLOW_OTHER_PLAYERS = b.comment("Also slow other players inside the field (mobs are always slowed).")
                .define("slowOtherPlayers", false);
        SYRINGE_SECONDS = b.comment("How long one syringe lasts.")
                .defineInRange("syringeSeconds", 5, 1, 120);
        COMEDOWN_SECONDS = b.comment("Slowness and weakness after a syringe wears off. 0 = none.")
                .defineInRange("comedownSeconds", 5, 0, 120);
        AFTERIMAGES = b.comment("Leave glowing afterimages behind while running.")
                .define("afterimages", true);
        ECHO_HITS = b.comment("Melee hits are followed by delayed echo hits.")
                .define("echoHits", true);
        b.pop();

        b.push("autoSmelt");
        SMELT_ENABLED = b.comment("Enable the Auto Smelt enchantment's effect.",
                        "(The enchantment itself is always registered so existing books keep working.)")
                .define("enabled", true);
        SMELT_EVERYTHING = b.comment("false = only ores and raw metals get smelted (iron ore, raw copper, ancient debris...).",
                        "true = anything with a furnace recipe that the block drops (logs become charcoal, cobblestone becomes stone...).")
                .define("smeltEverything", false);
        b.pop();
        SPEC = b.build();
    }

    private UtilityConfig() {}

    public static boolean chopperEnabled() { return CHOPPER_ENABLED.get(); }
    public static boolean requireAxe() { return REQUIRE_AXE.get(); }
    public static int maxLogs() { return MAX_LOGS.get(); }
    public static int maxRadius() { return MAX_RADIUS.get(); }
    public static int minNaturalLeaves() { return MIN_LEAVES.get(); }
    public static int maxTicks() { return MAX_SECONDS.get() * 20; }
    public static boolean showProgress() { return SHOW_PROGRESS.get(); }
    public static boolean replant() { return REPLANT.get(); }
    public static boolean replantNeedsSapling() { return REPLANT_NEEDS_SAPLING.get(); }

    public static boolean overclockEnabled() { return OVERCLOCK_ENABLED.get(); }
    public static Trigger defaultTrigger() {
        Trigger t = Trigger.parse(DEFAULT_TRIGGER.get());
        return t != null ? t : Trigger.SWAP;
    }
    public static int giveLevel() { return GIVE_LEVEL.get(); }
    public static boolean slowOtherPlayers() { return SLOW_OTHER_PLAYERS.get(); }
    public static int syringeTicks() { return SYRINGE_SECONDS.get() * 20; }
    public static int comedownTicks() { return COMEDOWN_SECONDS.get() * 20; }
    public static boolean afterimages() { return AFTERIMAGES.get(); }
    public static boolean echoHits() { return ECHO_HITS.get(); }

    public static boolean autoSmeltEnabled() { return SMELT_ENABLED.get(); }
    public static boolean smeltEverything() { return SMELT_EVERYTHING.get(); }
}
