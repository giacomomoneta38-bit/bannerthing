package com.example.bannerimages;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/bannerimages-common.toml */
public final class BannerConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.IntValue PERMISSION_LEVEL;
    private static final ForgeConfigSpec.IntValue MAX_DOWNLOAD_MB;
    private static final ForgeConfigSpec.IntValue MAX_MAP_GRID;
    private static final ForgeConfigSpec.BooleanValue ALLOW_PRIVATE_ADDRESSES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        PERMISSION_LEVEL = b
                .comment("Command permission level needed for /banner.",
                        "0 = everyone, 2 = operators (default), 4 = owner only.")
                .defineInRange("permissionLevel", 2, 0, 4);
        MAX_DOWNLOAD_MB = b
                .comment("Largest file (in MB) the server will download for one /banner.")
                .defineInRange("maxDownloadMb", 10, 1, 50);
        MAX_MAP_GRID = b
                .comment("Biggest grid /map may make, per side (4 = up to 4x4 = 16 maps at once).")
                .defineInRange("maxMapGrid", 4, 1, 8);
        ALLOW_PRIVATE_ADDRESSES = b
                .comment("Allow links that point at localhost / LAN addresses.",
                        "Leave false on a public server; it stops players probing your network.")
                .define("allowPrivateAddresses", false);
        SPEC = b.build();
    }

    private BannerConfig() {}

    public static int permissionLevel() {
        return PERMISSION_LEVEL.get();
    }

    public static long maxDownloadBytes() {
        return MAX_DOWNLOAD_MB.get() * 1024L * 1024L;
    }

    public static int maxMapGrid() {
        return MAX_MAP_GRID.get();
    }

    public static boolean allowPrivateAddresses() {
        return ALLOW_PRIVATE_ADDRESSES.get();
    }
}
