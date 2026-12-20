package com.example.utilitypack;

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
}
