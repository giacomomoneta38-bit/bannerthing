package com.example.bannerimages;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Server-side image storage: &lt;world&gt;/banner_images/&lt;id&gt;.png, where id is the first
 * 32 hex characters of the PNG's SHA-256 (identical images share one file).
 * Because it lives in the world folder it is backed up and moved with the world.
 */
public final class ImageStore {
    public static final int ID_LENGTH = 32;
    private static final Pattern ID_PATTERN = Pattern.compile("[0-9a-f]{" + ID_LENGTH + "}");
    private static final int MAX_FILE_BYTES = 1_000_000;

    private static volatile Path dir;

    private ImageStore() {}

    public static void init(MinecraftServer server) {
        Path d = server.getWorldPath(LevelResource.ROOT).resolve("banner_images").normalize();
        try {
            Files.createDirectories(d);
            dir = d;
            BannerImages.LOGGER.info("Banner images are stored in {}", d.toAbsolutePath());
        } catch (IOException e) {
            BannerImages.LOGGER.error("Could not create banner image folder {}", d, e);
        }
    }

    public static void close() {
        dir = null;
    }

    public static boolean isReady() {
        return dir != null;
    }

    public static boolean isValidId(String id) {
        return id != null && ID_PATTERN.matcher(id).matches();
    }

    /** Saves a (already normalised) PNG and returns its id. */
    public static synchronized String save(byte[] png, String sourceUrl, String uploaderName) throws IOException {
        Path d = requireDir();
        String id = hash(png);
        Path file = d.resolve(id + ".png");
        if (!Files.exists(file)) {
            Path tmp = d.resolve(id + ".tmp");
            Files.write(tmp, png);
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        // Small human-readable log so you can see who added what and where it came from.
        String line = Instant.now() + "\t" + id + "\t" + clean(uploaderName) + "\t" + clean(sourceUrl) + "\n";
        Files.writeString(d.resolve("index.tsv"), line, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        return id;
    }

    public static Optional<byte[]> load(String id) {
        Path d = dir;
        if (d == null || !isValidId(id)) return Optional.empty();
        Path file = d.resolve(id + ".png");
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > MAX_FILE_BYTES) return Optional.empty();
            return Optional.of(Files.readAllBytes(file));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /** All stored ids, newest first. */
    public static List<String> list() {
        Path d = dir;
        List<String> ids = new ArrayList<>();
        if (d == null) return ids;
        try (Stream<Path> files = Files.list(d)) {
            files.filter(p -> p.getFileName().toString().endsWith(".png"))
                    .sorted(Comparator.comparingLong(ImageStore::modified).reversed())
                    .forEach(p -> {
                        String n = p.getFileName().toString();
                        String id = n.substring(0, n.length() - 4);
                        if (isValidId(id)) ids.add(id);
                    });
        } catch (IOException ignored) {
        }
        return ids;
    }

    /** Accepts a full id or a unique prefix of at least 4 characters. */
    public static Optional<String> resolve(String idOrPrefix) {
        String q = idOrPrefix.toLowerCase();
        if (q.length() < 4) return Optional.empty();
        List<String> matches = list().stream().filter(i -> i.startsWith(q)).toList();
        return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
    }

    private static long modified(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    private static Path requireDir() throws IOException {
        Path d = dir;
        if (d == null) throw new IOException("Image storage is not ready");
        return d;
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("[\\t\\r\\n]", " ");
    }

    private static String hash(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < ID_LENGTH / 2; i++) sb.append(String.format("%02x", digest[i]));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
