package dev.revere.alley.feature.match.combat.legacy;

import dev.revere.alley.AlleyPlugin;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * 1.8.8 launch math shared by fishing hooks and throwables.
 * <p>
 * EntityFishHook(World, EntityPlayer) and EntityThrowable(World, EntityLivingBase)
 * use the same origin offsets and the same heading calculation; ClubSpigot's
 * EntityFishingHook / EntityProjectile keep them unchanged (its rod motion
 * multiplier defaults to 1). The modern spawn origin, triangular spread and
 * inherited shooter movement are therefore replaced outright instead of being
 * compensated after the fact.
 */
final class LegacyProjectileLaunch {
    /** 1.8 spawns the projectile 0.16 blocks to the thrower's right-hand side. */
    private static final float SIDE_OFFSET = 0.16F;
    private static final double ORIGIN_DROP = 0.10000000149011612D;
    /** EntityPlayer#getEyeHeight in 1.8; modern sneaking eye height is different. */
    private static final float STANDING_EYE_HEIGHT = 1.62F;
    private static final float SNEAKING_EYE_HEIGHT = STANDING_EYE_HEIGHT - 0.08F;
    private static final float BASE_SPEED = 0.4F;
    private static final double SPREAD = 0.007499999832361937D;
    private static final double LAUNCH_SPEED = 1.5F;

    private final Map<Class<?>, Method> getHandleMethods = new HashMap<>();
    private final Map<Class<?>, Method> snapToMethods = new HashMap<>();
    private boolean positionWarningLogged;

    /**
     * Applies the 1.8 origin and initial velocity exactly once, at launch.
     * Must not be repeated by a second listener: the Gaussian spread would be
     * applied twice even though the absolute position looks idempotent.
     */
    void apply(Projectile projectile, Player thrower, Random random) {
        Location feet = thrower.getLocation();
        Location origin = origin(feet.getWorld(), feet.getX(), feet.getY(), feet.getZ(),
                feet.getYaw(), thrower.isSneaking());
        Vector velocity = velocity(feet.getYaw(), feet.getPitch(), random);

        // handleHookCasting/setThrowableHeading also derive the entity rotation
        // from the final motion, so keep the rendered orientation consistent.
        origin.setYaw((float) Math.toDegrees(Math.atan2(velocity.getX(), velocity.getZ())));
        origin.setPitch((float) Math.toDegrees(Math.atan2(velocity.getY(),
                Math.hypot(velocity.getX(), velocity.getZ()))));

        if (!setPosition(projectile, origin)) {
            AlleyPlugin plugin = AlleyPlugin.getInstance();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (projectile.isValid()) projectile.teleport(origin);
            });
        }
        projectile.setVelocity(velocity);
    }

    /** 1.8 origin: eye position, right-hand offset, then the fixed 0.1 drop. */
    static Location origin(World world, double x, double y, double z, float yawDegrees, boolean sneaking) {
        float yaw = yawDegrees / 180.0F * (float) Math.PI;
        double eyeHeight = sneaking ? SNEAKING_EYE_HEIGHT : STANDING_EYE_HEIGHT;
        return new Location(world,
                x - (double) (cos(yaw) * SIDE_OFFSET),
                y + eyeHeight - ORIGIN_DROP,
                z - (double) (sin(yaw) * SIDE_OFFSET));
    }

    /**
     * 1.8 handleHookCasting / setThrowableHeading with velocity 1.5 and
     * inaccuracy 1.0: normalize the 0.4-scaled look vector, add independent
     * Gaussian noise per axis, then scale. No shooter-motion inheritance.
     */
    static Vector velocity(float yawDegrees, float pitchDegrees, Random random) {
        float yaw = yawDegrees / 180.0F * (float) Math.PI;
        float pitch = pitchDegrees / 180.0F * (float) Math.PI;
        double x = -sin(yaw) * cos(pitch) * BASE_SPEED;
        double y = -sin(pitch) * BASE_SPEED;
        double z = cos(yaw) * cos(pitch) * BASE_SPEED;

        double length = (float) Math.sqrt(x * x + y * y + z * z);
        x = x / length + random.nextGaussian() * SPREAD;
        y = y / length + random.nextGaussian() * SPREAD;
        z = z / length + random.nextGaussian() * SPREAD;
        return new Vector(x * LAUNCH_SPEED, y * LAUNCH_SPEED, z * LAUNCH_SPEED);
    }

    // MathHelper's float-indexed sine table, evaluated only at the needed entries.
    private static float sin(float radians) {
        int index = (int) (radians * 10430.378F) & 65535;
        return (float) Math.sin(index * Math.PI * 2.0D / 65536.0D);
    }

    private static float cos(float radians) {
        int index = (int) (radians * 10430.378F + 16384.0F) & 65535;
        return (float) Math.sin(index * Math.PI * 2.0D / 65536.0D);
    }

    private boolean setPosition(Projectile projectile, Location origin) {
        try {
            Method getHandle = this.getHandleMethods.get(projectile.getClass());
            if (getHandle == null || !getHandle.getDeclaringClass().isInstance(projectile)) {
                getHandle = projectile.getClass().getMethod("getHandle");
                this.getHandleMethods.put(projectile.getClass(), getHandle);
            }
            Object handle = getHandle.invoke(projectile);

            Method snapTo = this.snapToMethods.get(handle.getClass());
            if (snapTo == null || !snapTo.getDeclaringClass().isInstance(handle)) {
                snapTo = handle.getClass().getMethod("snapTo", double.class, double.class, double.class,
                        float.class, float.class);
                this.snapToMethods.put(handle.getClass(), snapTo);
            }
            // Unlike setPos, snapTo also resets the modern constructor's old
            // position/rotation, avoiding interpolation from its 0.3-block origin.
            snapTo.invoke(handle, origin.getX(), origin.getY(), origin.getZ(), origin.getYaw(), origin.getPitch());
            return true;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            if (!this.positionWarningLogged) {
                this.positionWarningLogged = true;
                AlleyPlugin.getInstance().getLogger().warning(
                        "Unable to set the legacy projectile origin through NMS; using Bukkit teleport fallback: "
                                + exception.getClass().getSimpleName());
            }
            return false;
        }
    }
}
