package dev.revere.alley.feature.bot.entity;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/** Bounded, synchronous detours for a standing player; never changes entity motion. */
final class BotNavigation {
    private static final int SEARCH_RADIUS = 12;
    private static final int MAX_VISITED = 256;
    private static final int[][] DIRECTIONS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
    private final ArrayDeque<Cell> path = new ArrayDeque<>();
    private Location destination;
    private int nextSearchTick;
    private int expiresAt;

    Location next(Location from, Location target, int tick) {
        if (from.getWorld() != target.getWorld()) return null;
        World world = from.getWorld();
        if (!world.isChunkLoaded(from.getBlockX() >> 4, from.getBlockZ() >> 4)) return null;
        // Fractional surfaces (slabs/stairs) are left to native stepping rather
        // than stopping a Bot just because it cannot fit this full-block grid.
        if (!standable(world, new Cell(from.getBlockX(), from.getBlockY(), from.getBlockZ()))) {
            path.clear();
            return target;
        }
        if (destination == null || destination.getWorld() != world
                || destination.distanceSquared(target) > 4.0D || tick >= expiresAt) {
            path.clear();
            destination = target.clone();
            nextSearchTick = tick;
        }
        if (clearRoute(from, target)) {
            path.clear();
            return target;
        }
        while (!path.isEmpty()) {
            Cell first = path.peekFirst();
            double dx = from.getX() - (first.x() + 0.5D);
            double dz = from.getZ() - (first.z() + 0.5D);
            if (dx * dx + dz * dz > 0.09D || Math.abs(from.getY() - first.y()) > 0.5D) break;
            path.removeFirst();
        }
        if (!path.isEmpty() && (from.distanceSquared(path.peekFirst().location(world)) > 9.0D
                || !standable(world, path.peekFirst())
                || !clearRoute(from, path.peekFirst().location(world)))) {
            path.clear();
        }
        if (path.isEmpty() && tick >= nextSearchTick) {
            nextSearchTick = tick + 10;
            expiresAt = tick + 40;
            search(from, target);
        }
        return path.isEmpty() ? null : path.peekFirst().location(world);
    }

    private void search(Location from, Location target) {
        World world = from.getWorld();
        Cell start = new Cell(from.getBlockX(), from.getBlockY(), from.getBlockZ());
        Cell goal = new Cell(target.getBlockX(), target.getBlockY(), target.getBlockZ());
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score)
                .thenComparingDouble(Node::remaining));
        Map<Cell, Double> costs = new HashMap<>();
        Node first = new Node(start, null, 0.0D, distance(start, goal));
        Node best = first;
        open.add(first);
        costs.put(start, 0.0D);
        int visited = 0;
        while (!open.isEmpty() && visited++ < MAX_VISITED) {
            Node current = open.poll();
            if (current.cost() > costs.getOrDefault(current.cell(), Double.POSITIVE_INFINITY)) continue;
            if (current.remaining() < best.remaining()) best = current;
            if (current.cell().equals(goal)) {
                best = current;
                break;
            }
            for (int[] direction : DIRECTIONS) {
                Cell next = step(world, current.cell(), current.cell().x() + direction[0],
                        current.cell().z() + direction[1]);
                if (next == null || Math.abs(next.x() - start.x()) > SEARCH_RADIUS
                        || Math.abs(next.z() - start.z()) > SEARCH_RADIUS
                        || Math.abs(next.y() - start.y()) > 3) continue;
                double cost = current.cost() + 1.0D + Math.abs(next.y() - current.cell().y()) * 0.5D;
                if (cost >= costs.getOrDefault(next, Double.POSITIVE_INFINITY)) continue;
                costs.put(next, cost);
                open.add(new Node(next, current, cost, distance(next, goal)));
            }
        }
        // A partial route is useful for distant targets, but not a dead end
        // that makes no progress towards the opponent.
        if (best.remaining() >= first.remaining()) return;
        for (Node node = best; node.parent() != null; node = node.parent()) path.addFirst(node.cell());
        // Centre in the starting cell before a turn, avoiding diagonal corner cuts.
        if (!path.isEmpty()) path.addFirst(start);
    }

    private static double distance(Cell from, Cell target) {
        return Math.abs(from.x() - target.x()) + Math.abs(from.z() - target.z())
                + Math.abs(from.y() - target.y()) * 1.5D;
    }

    private static Cell step(World world, Cell from, int x, int z) {
        Cell level = new Cell(x, from.y(), z);
        if (standable(world, level)) return level;
        Cell up = new Cell(x, from.y() + 1, z);
        if (clear(world, from.x(), from.y() + 2, from.z()) && standable(world, up)) return up;
        Cell down = new Cell(x, from.y() - 1, z);
        if (clear(world, x, from.y() + 1, z) && standable(world, down)) return down;
        return null;
    }

    private static boolean clearRoute(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double distance = Math.hypot(dx, dz);
        int samples = Math.max(1, (int) Math.ceil(Math.min(distance, 8.0D) / 0.25D));
        double fraction = distance > 8.0D ? 8.0D / distance : 1.0D;
        Cell previous = new Cell(from.getBlockX(), from.getBlockY(), from.getBlockZ());
        for (int i = 1; i <= samples; i++) {
            double x = from.getX() + dx * fraction * i / samples;
            double z = from.getZ() + dz * fraction * i / samples;
            Cell next = step(from.getWorld(), previous, (int) Math.floor(x), (int) Math.floor(z));
            if (next == null) return false;
            if (!clearWidth(from.getWorld(), x, next.y(), z)
                    && (!clearWidth(from.getWorld(), x, next.y() + 1, z)
                    || !clear(from.getWorld(), previous.x(), previous.y() + 2, previous.z()))) return false;
            // Also check the head swept through a step up/down.
            if (next.y() != previous.y() && !clearWidth(from.getWorld(), x, Math.max(next.y(), previous.y()), z)) {
                return false;
            }
            previous = next;
        }
        return true;
    }

    private static boolean clearWidth(World world, double x, int y, double z) {
        for (double ox : new double[]{-0.31D, 0.31D}) {
            for (double oz : new double[]{-0.31D, 0.31D}) {
                int bx = (int) Math.floor(x + ox);
                int bz = (int) Math.floor(z + oz);
                if (!clear(world, bx, y, bz) || !clear(world, bx, y + 1, bz)) return false;
            }
        }
        return true;
    }

    private static boolean standable(World world, Cell cell) {
        if (!clear(world, cell.x(), cell.y(), cell.z())
                || !clear(world, cell.x(), cell.y() + 1, cell.z())
                || cell.y() <= world.getMinHeight()) return false;
        Block floor = world.getBlockAt(cell.x(), cell.y() - 1, cell.z());
        return floor.getType().isSolid() && !hazard(floor.getType())
                && Math.abs(floor.getBoundingBox().getMaxY() - cell.y()) < 1.0E-6D;
    }

    private static boolean clear(World world, int x, int y, int z) {
        if (y < world.getMinHeight() || y >= world.getMaxHeight() || !world.isChunkLoaded(x >> 4, z >> 4)) return false;
        Block block = world.getBlockAt(x, y, z);
        return block.isPassable() && !block.isLiquid() && !hazard(block.getType());
    }

    private static boolean hazard(Material material) {
        return switch (material) {
            case LAVA, WATER, FIRE, SOUL_FIRE, MAGMA_BLOCK, CACTUS, CAMPFIRE, SOUL_CAMPFIRE,
                 POWDER_SNOW, SWEET_BERRY_BUSH, WITHER_ROSE, END_PORTAL, NETHER_PORTAL -> true;
            default -> false;
        };
    }

    private record Cell(int x, int y, int z) {
        Location location(World world) {
            return new Location(world, x + 0.5D, y, z + 0.5D);
        }
    }

    private record Node(Cell cell, Node parent, double cost, double remaining) {
        double score() {
            return cost + remaining;
        }
    }
}
