package dev.revere.alley.feature.event;

import dev.revere.alley.feature.arena.Arena;
import dev.revere.alley.feature.arena.internal.types.StandAloneArena;
import dev.revere.alley.feature.kit.Kit;
import org.bukkit.Location;
import org.bukkit.World;

/** Sumo uses the selected kit's arena assignments; other event types use their own pools. */
public final class EventArenaSelection {
    private EventArenaSelection() {
    }

    public static boolean isInPool(EventType type, Kit kit, Arena arena) {
        if (arena == null || arena instanceof StandAloneArena standalone && standalone.isTemporaryCopy()) {
            return false;
        }
        if (type == EventType.SUMO) {
            return kit != null && arena.getKits().contains(kit.getName());
        }
        return type != EventType.SKYWARS
                || arena instanceof StandAloneArena standalone && standalone.isSkyWarsArena();
    }

    /** Returns null if the map can be selected, otherwise a user-facing reason. */
    public static String getUnavailableReason(EventType type, Kit kit, Arena arena) {
        if (!isInPool(type, kit, arena)) {
            return type == EventType.SUMO
                    ? "Select an arena assigned to this Sumo kit in Arena Manager."
                    : "This arena is not in the event's arena pool.";
        }
        if (!arena.isEnabled()) return "This arena is disabled.";

        Location minimum = arena.getMinimum();
        World world = minimum == null ? null : minimum.getWorld();
        if (world == null || !isInWorld(arena.getMaximum(), world)) {
            return "The arena bounds are not configured in a loaded world.";
        }
        if (!isInWorld(arena.getPos1(), world) || !isInWorld(arena.getPos2(), world)
                || !isInWorld(arena.getCenter(), world)) {
            return "The arena spawns and center must be configured in the same world.";
        }
        if (type == EventType.SKYWARS && arena instanceof StandAloneArena standalone) {
            if (standalone.getSkyWarsSpawns().size() < 4) {
                return "SkyWars requires at least 4 configured spawns.";
            }
            if (standalone.getSkyWarsSpawns().stream().anyMatch(spawn -> !isInWorld(spawn, world))) {
                return "All SkyWars spawns must be in the arena's world.";
            }
        }
        return null;
    }

    private static boolean isInWorld(Location location, World world) {
        return location != null && world.equals(location.getWorld());
    }
}
