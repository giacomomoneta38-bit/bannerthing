package com.example.trickshot.client;

import com.example.trickshot.Shot;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Your picks, kept between sessions in config/trickshot-client.properties. */
public final class Settings {
    public static Shot shot = Shot.DEFAULT;
    public static boolean preview = true, scoreHud = true;

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("trickshot-client.properties");
    }

    private Settings() {}

    private static int num(Properties p, String k, int def) {
        try {
            return Integer.parseInt(p.getProperty(k, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static void load() {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
        } catch (Exception ignored) {
            return;
        }
        Shot.Curve curve;
        try {
            curve = Shot.Curve.valueOf(p.getProperty("curve", "NONE"));
        } catch (IllegalArgumentException e) {
            curve = Shot.Curve.NONE;
        }
        Shot d = Shot.DEFAULT;
        shot = new Shot(curve, num(p, "strength", d.strength()), num(p, "start", d.start()), num(p, "range", d.range()),
                num(p, "power", d.power()), "true".equals(p.getProperty("homing")), num(p, "bounces", 0));
        preview = !"false".equals(p.getProperty("preview"));
        scoreHud = !"false".equals(p.getProperty("scoreHud"));
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("curve", shot.curve().name());
        p.setProperty("strength", String.valueOf(shot.strength()));
        p.setProperty("start", String.valueOf(shot.start()));
        p.setProperty("range", String.valueOf(shot.range()));
        p.setProperty("power", String.valueOf(shot.power()));
        p.setProperty("homing", String.valueOf(shot.homing()));
        p.setProperty("bounces", String.valueOf(shot.bounces()));
        p.setProperty("preview", String.valueOf(preview));
        p.setProperty("scoreHud", String.valueOf(scoreHud));
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Trickshot");
        } catch (Exception ignored) {
        }
    }

    /** One-line summary for the HUD. */
    public static String summary() {
        Shot s = Aim.activeShot();
        StringBuilder b = new StringBuilder();
        if (s.bounces() > 0) b.append("Ricochet x").append(s.bounces());
        else if (s.homing()) b.append("Homing");
        if (s.curve() != Shot.Curve.NONE && s.strength() > 0 && !s.seeks()) {
            b.append(s.curve().label).append(' ').append(s.strength());
            if (s.start() > 0) b.append(" after ").append(s.start()).append('m');
        }
        if (s.range() > 0 && !s.seeks()) b.append(b.length() > 0 ? " · " : "").append("straight ").append(s.range()).append('m');
        if (s.power() != 100) b.append(b.length() > 0 ? " · " : "").append(s.power()).append('%');
        return b.length() == 0 ? "Normal shot" : b.toString();
    }
}
