package dev.revere.alley.feature.match.combat.legacy;

import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.Random;

/**
 * Deterministic checks for the 1.8.8 EntityFishHook / EntityThrowable launch math.
 * Standalone: java -cp target/test-classes;target/classes;<paper-api>
 * dev.revere.alley.feature.match.combat.legacy.LegacyProjectileLaunchRegression
 */
public final class LegacyProjectileLaunchRegression {
    private static final double EPSILON = 1.0E-9;

    public static void main(String[] args) {
        Random noSpread = new Random() {
            @Override
            public double nextGaussian() {
                return 0.0;
            }
        };

        Location standing = LegacyProjectileLaunch.origin(null, 10.0, 64.0, -3.0, 0.0F, false);
        close(standing.getX(), 10.0 - (double) 0.16F, "Standing yaw=0 must offset to the right-hand side");
        close(standing.getZ(), -3.0, "Standing yaw=0 must not move along Z");
        close(standing.getY(), 64.0 + (double) 1.62F - 0.10000000149011612D, "Standing eye height is 1.62F");

        Location sneaking = LegacyProjectileLaunch.origin(null, 10.0, 64.0, -3.0, 0.0F, true);
        close(sneaking.getY(), 64.0 + (double) (1.62F - 0.08F) - 0.10000000149011612D,
                "Sneaking eye height is 1.62F - 0.08F");
        close(sneaking.getX(), standing.getX(), "Sneaking must not change the side offset");

        Location rotated = LegacyProjectileLaunch.origin(null, 0.0, 0.0, 0.0, 90.0F, false);
        close(rotated.getX(), 0.0, "yaw=90 has no X offset");
        close(rotated.getZ(), -(double) 0.16F, "yaw=90 moves the offset onto Z");

        vector(LegacyProjectileLaunch.velocity(0.0F, 0.0F, noSpread), 0.0, 0.0, 1.5,
                "yaw=0 pitch=0 must fly towards +Z at speed 1.5");
        vector(LegacyProjectileLaunch.velocity(90.0F, 0.0F, noSpread), -1.5, 0.0, 0.0,
                "yaw=90 must fly towards -X");
        vector(LegacyProjectileLaunch.velocity(-90.0F, 0.0F, noSpread), 1.5, 0.0, 0.0,
                "yaw=-90 must fly towards +X");
        vector(LegacyProjectileLaunch.velocity(180.0F, 0.0F, noSpread), 0.0, 0.0, -1.5,
                "yaw=180 must fly towards -Z");
        vector(LegacyProjectileLaunch.velocity(0.0F, 90.0F, noSpread), 0.0, -1.5, 0.0,
                "pitch=90 must fly straight down");
        vector(LegacyProjectileLaunch.velocity(0.0F, -90.0F, noSpread), 0.0, 1.5, 0.0,
                "pitch=-90 must fly straight up");

        // Non-cardinal fixtures from 1.8.8's float MathHelper lookup and normalizer.
        // Double-precision sin/cos gives a measurably different direction here.
        vector(LegacyProjectileLaunch.velocity(35.0F, -12.0F, noSpread),
                -0.8415080276728901D, 0.3117986026312537D, 1.201934156295815D,
                "1.8.8 lookup-table heading");
        Location angled = LegacyProjectileLaunch.origin(null, 10.0D, 64.0D, -3.0D, 35.0F, false);
        vector(angled.toVector(), 9.868930786848068D, 65.52000000327826D, -3.091765247285366D,
                "1.8.8 float origin");

        for (float yaw = -180.0F; yaw <= 180.0F; yaw += 15.0F) {
            for (float pitch = -80.0F; pitch <= 80.0F; pitch += 10.0F) {
                Vector velocity = LegacyProjectileLaunch.velocity(yaw, pitch, noSpread);
                check(Math.abs(velocity.length() - 1.5D) < 1.0E-6D,
                        "Zero-spread speed must be 1.5 within the vanilla float normalizer's precision");
            }
        }

        Random seeded = new Random(1808L);
        Vector first = LegacyProjectileLaunch.velocity(35.0F, -12.0F, seeded);
        Random repeatedSeed = new Random(1808L);
        Vector second = LegacyProjectileLaunch.velocity(35.0F, -12.0F, repeatedSeed);
        check(first.equals(second), "A seeded Gaussian spread must be reproducible");
        check(Math.abs(first.length() - 1.5) > EPSILON,
                "Gaussian spread must actually change the launch vector");

        fishingFlight();
        System.out.println("PASS: 1.8 projectile origin, velocity, spread and fishing air trajectory checks");
    }

    private static void fishingFlight() {
        for (Vector launch : new Vector[]{new Vector(0.0D, 0.0D, 1.5D),
                new Vector(-0.8D, 0.6D, 0.9D), new Vector(0.2D, -1.5D, 0.3D)}) {
            Vector expectedMotion = launch.clone();
            Vector expectedPosition = new Vector();
            Vector nativeMotion = LegacyFishingHookFlight.beforeFirstTick(launch);
            Vector nativePosition = new Vector();
            for (int tick = 0; tick < 200; tick++) {
                // EntityFishHook#onUpdate: move, gravity, then float drag.
                expectedPosition.add(expectedMotion);
                expectedMotion.setY(expectedMotion.getY() - 0.03999999910593033D);
                expectedMotion.multiply((double) 0.92F);

                // Verified 1.21.11 FishingHook#tick: gravity, move, double drag.
                nativeMotion.setY(nativeMotion.getY() - 0.03D);
                nativePosition.add(nativeMotion);
                nativeMotion.multiply(0.92D);
                vector(nativePosition, expectedPosition.getX(), expectedPosition.getY(), expectedPosition.getZ(),
                        "Fishing air position at tick " + tick);
                nativeMotion = LegacyFishingHookFlight.beforeNextTick(nativeMotion);
            }
        }
    }

    private static void vector(Vector actual, double x, double y, double z, String message) {
        close(actual.getX(), x, message + " (X)");
        close(actual.getY(), y, message + " (Y)");
        close(actual.getZ(), z, message + " (Z)");
    }

    private static void close(double actual, double expected, String message) {
        if (Math.abs(actual - expected) > EPSILON) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
