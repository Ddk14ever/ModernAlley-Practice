package dev.revere.alley.common;

import dev.revere.alley.AlleyPlugin;
import org.bukkit.Location;
import org.bukkit.entity.Projectile;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/** Initializes a projectile before tracking, including its previous position and rotation. */
public final class ProjectileLaunchPosition {
    private static final Map<Class<?>, Method> HANDLE_METHODS = new HashMap<>();
    private static final Map<Class<?>, Method> POSITION_METHODS = new HashMap<>();
    private static boolean warningLogged;

    private ProjectileLaunchPosition() {
    }

    public static void move(Projectile projectile, Location origin) {
        try {
            Method getHandle = HANDLE_METHODS.get(projectile.getClass());
            if (getHandle == null) {
                getHandle = projectile.getClass().getMethod("getHandle");
                HANDLE_METHODS.put(projectile.getClass(), getHandle);
            }
            Object handle = getHandle.invoke(projectile);
            Method position = POSITION_METHODS.get(handle.getClass());
            if (position == null) {
                position = handle.getClass().getMethod("absSnapTo", double.class, double.class, double.class,
                        float.class, float.class);
                POSITION_METHODS.put(handle.getClass(), position);
            }
            position.invoke(handle, origin.getX(), origin.getY(), origin.getZ(), origin.getYaw(), origin.getPitch());
        } catch (ReflectiveOperationException | RuntimeException exception) {
            // A pre-spawn Bukkit entity cannot be teleported. Deferring until the next
            // tick would expose the original origin and visibly move it after spawning.
            if (projectile.isValid() && projectile.teleport(origin)) return;
            if (!warningLogged) {
                warningLogged = true;
                AlleyPlugin.getInstance().getLogger().warning(
                        "Unable to initialize the projectile spawn offset; retaining its native origin: "
                                + exception.getClass().getSimpleName());
            }
        }
    }
}
