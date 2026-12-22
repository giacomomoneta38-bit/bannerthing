package com.example.trickshot.client;

import com.example.trickshot.Style;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Your picks, kept between sessions in config/trickshot-client.properties. */
public final class Settings {
    public static Style style = Style.STRAIGHT;
    public static int strength = 3;
    public static boolean preview = true, scoreHud = true;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("trickshot-client.properties");
    }

    private Settings() {}

    public static void load() {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
        } catch (Exception ignored) {
            return;
        }
        try {
            style = Style.valueOf(p.getProperty("style", "STRAIGHT"));
        } catch (IllegalArgumentException e) {
            style = Style.STRAIGHT;
        }
        try {
            strength = Math.max(Style.MIN_STRENGTH, Math.min(Style.MAX_STRENGTH, Integer.parseInt(p.getProperty("strength", "3"))));
        } catch (NumberFormatException ignored) {
        }
        preview = !"false".equals(p.getProperty("preview"));
        scoreHud = !"false".equals(p.getProperty("scoreHud"));
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("style", style.name());
        p.setProperty("strength", String.valueOf(strength));
        p.setProperty("preview", String.valueOf(preview));
        p.setProperty("scoreHud", String.valueOf(scoreHud));
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Trickshot");
        } catch (Exception ignored) {
        }
    }
}
