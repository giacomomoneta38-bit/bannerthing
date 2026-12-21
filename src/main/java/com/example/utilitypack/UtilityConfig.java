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

    private static final ForgeConfigSpec.BooleanValue OVERCLOCK_ENABLED;
    private static final ForgeConfigSpec.BooleanValue SLOW_OTHER_PLAYERS;
    private static final ForgeConfigSpec.IntValue SYRINGE_SECONDS;
    private static final ForgeConfigSpec.IntValue COMEDOWN_SECONDS;
    private static final ForgeConfigSpec.IntValue PARRY_COOLDOWN;
    private static final ForgeConfigSpec.DoubleValue PARRY_HOMING;
    private static final ForgeConfigSpec.IntValue JARONA_PERCENT;
    private static final ForgeConfigSpec.ConfigValue<String> JARONA_BASIS;
    private static final ForgeConfigSpec.IntValue JARONA_COOLDOWN;

    private static final ForgeConfigSpec.BooleanValue BOSS_MUSIC_ON;
    private static final ForgeConfigSpec.ConfigValue<String> DRAGON_MUSIC;
    private static final ForgeConfigSpec.ConfigValue<String> WITHER_MUSIC;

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
        SLOW_OTHER_PLAYERS = b.comment("Also slow other players inside the field (mobs, projectiles and items are always slowed).",
                        "Players are slowed through their movement speed, everything else really runs at the slowed tick rate.")
                .define("slowOtherPlayers", true);
        SYRINGE_SECONDS = b.comment("How long one syringe lasts.")
                .defineInRange("syringeSeconds", 5, 1, 120);
        COMEDOWN_SECONDS = b.comment("Slowness and weakness after a syringe wears off. 0 = none.")
                .defineInRange("comedownSeconds", 5, 0, 120);
        b.pop();

        b.push("parry");
        PARRY_COOLDOWN = b.comment("Extra ticks (20 = 1 s) after a parry window ends before you can parry again. 0 = right away.")
                .defineInRange("cooldownTicks", 0, 0, 200);
        PARRY_HOMING = b.comment("How hard reflected projectiles steer toward their original shooter each tick (0 = none, 1 = instant).")
                .defineInRange("homing", 0.08, 0.0, 1.0);
        b.pop();

        b.push("jarona");
        JARONA_PERCENT = b.comment("Damage as a percent of someone's max health. Ignores armor and does not wear it down.")
                .defineInRange("damagePercent", 25, 1, 100);
        JARONA_BASIS = b.comment("Whose max health the percent is taken from: target (the one hit) or user (the one dashing).")
                .define("damageBasis", "target", o -> "target".equals(o) || "user".equals(o));
        JARONA_COOLDOWN = b.comment("Seconds before Jarona can be used again.")
                .defineInRange("cooldownSeconds", 2, 0, 600);
        b.pop();

        b.push("bossMusic");
        BOSS_MUSIC_ON = b.comment("Play music during Ender Dragon / Wither fights. Toggle in game with /bossmusic on|off.")
                .define("enabled", false);
        DRAGON_MUSIC = b.comment("Song during Ender Dragon fights (a sound id, or empty for none). Change in game with /bossmusic.")
                .define("dragon", "utilitypack:omega_theme");
        WITHER_MUSIC = b.comment("Song during Wither fights.")
                .define("wither", "utilitypack:bully_rage_theme");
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
    public static boolean slowOtherPlayers() { return SLOW_OTHER_PLAYERS.get(); }
    public static int syringeTicks() { return SYRINGE_SECONDS.get() * 20; }
    public static int comedownTicks() { return COMEDOWN_SECONDS.get() * 20; }
    public static int parryCooldown() { return PARRY_COOLDOWN.get(); }
    public static double parryHoming() { return PARRY_HOMING.get(); }
    public static double jaronaFraction() { return JARONA_PERCENT.get() / 100.0; }
    public static boolean jaronaFromUser() { return "user".equals(JARONA_BASIS.get()); }
    public static int jaronaCooldownTicks() { return JARONA_COOLDOWN.get() * 20; }

    public static boolean bossMusicOn() { return BOSS_MUSIC_ON.get(); }
    public static void setBossMusicOn(boolean on) { BOSS_MUSIC_ON.set(on); BOSS_MUSIC_ON.save(); }
    public static String dragonMusic() { return DRAGON_MUSIC.get(); }
    public static String witherMusic() { return WITHER_MUSIC.get(); }
    public static void setDragonMusic(String id) { DRAGON_MUSIC.set(id); DRAGON_MUSIC.save(); }
    public static void setWitherMusic(String id) { WITHER_MUSIC.set(id); WITHER_MUSIC.save(); }

    public static boolean autoSmeltEnabled() { return SMELT_ENABLED.get(); }
    public static boolean smeltEverything() { return SMELT_EVERYTHING.get(); }
}
