package com.example.utilitypack.core;

/** Maps a log's registry path to the sapling that regrows it. */
public final class Saplings {
    private Saplings() {}

    /** e.g. "oak_log" -> "oak_sapling", "mangrove_log" -> "mangrove_propagule", "oak_planks" -> null. */
    public static String saplingPathFor(String logPath) {
        String base = logPath;
        if (base.startsWith("stripped_")) base = base.substring("stripped_".length());
        if (base.endsWith("_log")) base = base.substring(0, base.length() - 4);
        else if (base.endsWith("_wood")) base = base.substring(0, base.length() - 5);
        else return null;
        if (base.isEmpty()) return null;
        if (base.equals("mangrove")) return "mangrove_propagule";
        return base + "_sapling";
    }
}
