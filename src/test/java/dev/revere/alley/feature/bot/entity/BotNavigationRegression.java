package dev.revere.alley.feature.bot.entity;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/** Geometry regressions with initialized Paper registries, without spawning a Bot or loading chunks. */
public final class BotNavigationRegression {
    public static void main(String[] args) {
        Grid grid = new Grid();
        Location start = new Location(grid.world, 0.5D, 64.0D, 0.5D);
        Location target = new Location(grid.world, 5.5D, 64.0D, 0.5D);
        check(new BotNavigation().next(start, target, 0) == target, "Open ground lost direct movement");

        for (int x = 2; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                grid.put(x, 64, z, Material.STONE);
                grid.put(x, 65, z, Material.STONE);
            }
        }
        BotNavigation navigation = new BotNavigation();
        Location current = start;
        boolean detoured = false;
        for (int tick = 0; tick < 40 && current != target; tick++) {
            Location next = navigation.next(current, target, tick);
            check(next != null, "A reachable wall detour stopped");
            check(!grid.type(next.getBlockX(), next.getBlockY(), next.getBlockZ()).isSolid(),
                    "Waypoint entered the wall");
            if (next != target && Math.abs(next.getZ() - start.getZ()) >= 3.0D) detoured = true;
            current = next;
        }
        check(detoured && current == target, "Two-block wall was not routed around");
        grid.blocks.clear();
        check(navigation.next(start, target, 50) == target, "Removed wall retained a stale detour");

        grid.put(0, 64, 0, Material.STONE_SLAB);
        check(new BotNavigation().next(new Location(grid.world, 0.5D, 64.5D, 0.5D), target, 0) == target,
                "A fractional starting surface froze native movement");
        grid.blocks.clear();

        grid.put(2, 64, 0, Material.STONE);
        check(new BotNavigation().next(start, target, 0) == target, "A one-block jump became impassable");
        grid.blocks.clear();
        for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int y = 64; y <= 66; y++) grid.put(side[0], y, side[1], Material.STONE);
        }
        check(new BotNavigation().next(start, target, 0) == null, "Enclosed Bot walked into a wall");

        for (Material danger : new Material[]{Material.LAVA, Material.FIRE, Material.POWDER_SNOW}) {
            grid.blocks.clear();
            grid.put(2, 64, 0, danger);
            Location next = new BotNavigation().next(start, target, 0);
            check(next != target, "Direct route entered " + danger);
        }
        grid.blocks.clear();
        for (int z = -12; z <= 12; z++) grid.put(2, 63, z, Material.AIR);
        navigation = new BotNavigation();
        current = start;
        for (int tick = 0; tick < 30; tick++) {
            Location next = navigation.next(current, target, tick);
            if (next != null) {
                check(next.getBlockX() < 2, "Route crossed an unsupported void strip");
                current = next;
            }
        }

        grid.blocks.clear();
        grid.loaded = false;
        check(new BotNavigation().next(start, target, 0) == null, "Route entered an unloaded chunk");
        System.out.println("PASS: direct movement, two-block wall detours, jump, enclosure, hazards, void and unloaded chunks");
    }

    private static final class Grid {
        final Map<String, Material> blocks = new HashMap<>();
        boolean loaded = true;
        final World world = (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "getMinHeight" -> -64;
                    case "getMaxHeight" -> 320;
                    case "isChunkLoaded" -> loaded;
                    case "getBlockAt" -> block((int) args[0], (int) args[1], (int) args[2]);
                    default -> throw new AssertionError("Unexpected world call: " + method.getName());
                });

        void put(int x, int y, int z, Material material) {
            blocks.put(x + ":" + y + ":" + z, material);
        }

        Material type(int x, int y, int z) {
            return blocks.getOrDefault(x + ":" + y + ":" + z, y == 63 ? Material.STONE : Material.AIR);
        }

        Block block(int x, int y, int z) {
            check(loaded, "Navigation loaded a chunk");
            return (Block) Proxy.newProxyInstance(Block.class.getClassLoader(), new Class<?>[]{Block.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getType" -> type(x, y, z);
                        case "isPassable" -> !type(x, y, z).isSolid();
                        case "isLiquid" -> type(x, y, z) == Material.LAVA || type(x, y, z) == Material.WATER;
                        case "getBoundingBox" -> new BoundingBox(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D);
                        default -> throw new AssertionError("Unexpected block call: " + method.getName());
                    });
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
