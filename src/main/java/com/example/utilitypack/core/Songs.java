package com.example.utilitypack.core;

import java.util.List;

/** Every song that can be picked in-game: all of this mod's music plus the vanilla music discs. */
public final class Songs {
    public record Entry(String label, String id) {}

    public static final List<Entry> ALL = List.of(
            new Entry("None", ""),
            new Entry("Omega Flowery theme", "utilitypack:omega_theme"),
            new Entry("Final Ride", "utilitypack:final_ride"),
            new Entry("Bully: Rage theme", "utilitypack:bully_rage_theme"),
            new Entry("Bully: Ambience", "utilitypack:bully_ambience"),
            new Entry("Bully: Enraged", "utilitypack:bully_enraged"),
            new Entry("Genius theme", "utilitypack:genius_theme"),
            new Entry("Genius theme 2", "utilitypack:genius_theme_2"),
            new Entry("Salesman theme", "utilitypack:salesman_theme"),
            new Entry("Salesman [BIG] theme", "utilitypack:salesman_big_theme"),
            new Entry("Sandevistan loop", "utilitypack:sandevistan_loop"),
            new Entry("Last Jarona clash loop", "utilitypack:last_jarona_clash_loop"),
            new Entry("Spider-Man", "utilitypack:spiderman"),
            new Entry("jackmew", "utilitypack:jack_mew"),
            new Entry("mewjack", "utilitypack:mew_jack"),
            new Entry("Raise Up Your Bat!", "utilitypack:raise_up_your_bat"),
            new Entry("Lost Girl", "utilitypack:lost_girl"),
            new Entry("idk what to name this", "utilitypack:idk_what_to_name_this"),
            new Entry("Distance Between House", "utilitypack:distance_between_house"),
            new Entry("How Cute", "utilitypack:how_cute"),
            new Entry("Where It Rained", "utilitypack:where_it_rained"),
            new Entry("Who Might You Be", "utilitypack:who_might_you_be"),
            new Entry("Fireplace", "utilitypack:fireplace"),
            new Entry("Scarlet Forest", "utilitypack:scarlet_forest"),
            new Entry("Hometown", "utilitypack:hometown"),
            new Entry("Thrash Machine", "utilitypack:thrash_machine"),
            new Entry("Disc: 13", "minecraft:music_disc.13"),
            new Entry("Disc: cat", "minecraft:music_disc.cat"),
            new Entry("Disc: blocks", "minecraft:music_disc.blocks"),
            new Entry("Disc: chirp", "minecraft:music_disc.chirp"),
            new Entry("Disc: far", "minecraft:music_disc.far"),
            new Entry("Disc: mall", "minecraft:music_disc.mall"),
            new Entry("Disc: mellohi", "minecraft:music_disc.mellohi"),
            new Entry("Disc: stal", "minecraft:music_disc.stal"),
            new Entry("Disc: strad", "minecraft:music_disc.strad"),
            new Entry("Disc: ward", "minecraft:music_disc.ward"),
            new Entry("Disc: 11", "minecraft:music_disc.11"),
            new Entry("Disc: wait", "minecraft:music_disc.wait"),
            new Entry("Disc: Pigstep", "minecraft:music_disc.pigstep"),
            new Entry("Disc: otherside", "minecraft:music_disc.otherside"),
            new Entry("Disc: 5", "minecraft:music_disc.5"),
            new Entry("Disc: Relic", "minecraft:music_disc.relic"));

    private Songs() {}

    public static int indexOf(String id) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id().equals(id)) return i;
        return 0;
    }

    public static boolean valid(String id) {
        for (Entry e : ALL) if (e.id().equals(id)) return true;
        return false;
    }
}
