package com.example.utilitypack.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Finds every log connected to a starting log (diagonals count, like real trees).
 * No Minecraft classes here, so it can be tested on its own.
 */
public final class TreeScan {
    /** Vertical search limit above/below the start log. */
    public static final int MAX_VERTICAL = 64;

    public interface Probe {
        /** True if this position holds the same kind of log as the starting one. */
        boolean isLog(int x, int y, int z);

        /** True if this position holds a leaf block that grew naturally (not player-placed). */
        boolean isNaturalLeaf(int x, int y, int z);
    }

    public record Pos(int x, int y, int z) {}

    public record Result(List<Pos> logs, int naturalLeaves, boolean truncated) {}

    private TreeScan() {}

    public static Result scan(int sx, int sy, int sz, Probe probe, int maxLogs, int maxRadius) {
        List<Pos> logs = new ArrayList<>();
        Set<Pos> seen = new HashSet<>();
        Set<Pos> leaves = new HashSet<>();
        ArrayDeque<Pos> queue = new ArrayDeque<>();
        boolean truncated = false;

        Pos start = new Pos(sx, sy, sz);
        if (!probe.isLog(sx, sy, sz)) return new Result(logs, 0, false);
        seen.add(start);
        queue.add(start);

        while (!queue.isEmpty()) {
            Pos p = queue.poll();
            if (logs.size() >= maxLogs) {
                truncated = true;
                break;
            }
            logs.add(p);

            // leaves touching this log (6 faces)
            int[][] faces = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            for (int[] f : faces) {
                int lx = p.x() + f[0], ly = p.y() + f[1], lz = p.z() + f[2];
                if (probe.isNaturalLeaf(lx, ly, lz)) leaves.add(new Pos(lx, ly, lz));
            }

            // connected logs (26 neighbours)
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        int nx = p.x() + dx, ny = p.y() + dy, nz = p.z() + dz;
                        if (Math.abs(nx - sx) > maxRadius || Math.abs(nz - sz) > maxRadius) continue;
                        if (Math.abs(ny - sy) > MAX_VERTICAL) continue;
                        Pos n = new Pos(nx, ny, nz);
                        if (seen.contains(n)) continue;
                        if (!probe.isLog(nx, ny, nz)) continue;
                        seen.add(n);
                        queue.add(n);
                    }
                }
            }
        }
        return new Result(logs, leaves.size(), truncated);
    }
}
