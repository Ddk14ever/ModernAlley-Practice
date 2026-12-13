package dev.revere.alley.feature.match.combat.legacy;

import org.bukkit.util.Vector;

/** Adapts 1.21.11's air tick to EntityFishHook#onUpdate's 1.8.8 move order. */
final class LegacyFishingHookFlight {
    private static final double NATIVE_GRAVITY = 0.03D;
    private static final double NATIVE_DRAG = 0.92D;
    private static final double LEGACY_GRAVITY = 0.03999999910593033D;
    private static final double LEGACY_DRAG = 0.92F;

    private LegacyFishingHookFlight() {
    }

    static Vector beforeFirstTick(Vector launch) {
        // Modern gravity runs before move; the first 1.8 move uses launch as-is.
        return launch.clone().setY(launch.getY() + NATIVE_GRAVITY);
    }

    static Vector beforeNextTick(Vector afterNativeTick) {
        // Native just moved with v, then stored v * 0.92. The next legacy move
        // needs (v - 0.04F) * 0.92F. Undo native drag and cancel its next gravity.
        Vector next = afterNativeTick.clone().multiply(LEGACY_DRAG / NATIVE_DRAG);
        next.setY(next.getY() - LEGACY_GRAVITY * LEGACY_DRAG + NATIVE_GRAVITY);
        return next;
    }
}
