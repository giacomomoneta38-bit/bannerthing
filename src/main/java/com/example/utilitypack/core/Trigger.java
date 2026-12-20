package com.example.utilitypack.core;

import java.util.Locale;

/** How a player switches the implant on. */
public enum Trigger {
    SWAP("swap", "Swap-hands key (F)"),
    SNEAK("sneak", "Double-tap sneak"),
    COMMAND("command", "Command only (/sandy toggle)");

    public final String id;
    public final String description;

    Trigger(String id, String description) {
        this.id = id;
        this.description = description;
    }

    /** Accepts a few spellings; returns null if unknown. */
    public static Trigger parse(String s) {
        if (s == null) return null;
        switch (s.trim().toLowerCase(Locale.ROOT)) {
            case "swap": case "f": case "swaphands": case "swap_hands": case "offhand":
                return SWAP;
            case "sneak": case "sneak2": case "doublesneak": case "double_sneak": case "shift":
                return SNEAK;
            case "command": case "none": case "off": case "cmd":
                return COMMAND;
            default:
                return null;
        }
    }
}
