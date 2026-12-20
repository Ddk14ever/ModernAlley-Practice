package dev.revere.alley.feature.match.rating;

import dev.revere.alley.common.PotionUtil;
import dev.revere.alley.feature.match.model.MatchGamePlayerData;
import dev.revere.alley.feature.match.snapshot.Snapshot;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.function.Predicate;

/** Immutable inputs for one player's performance in one match, including every rate denominator. */
public record MatchRatingStats(
        double damageDealt,
        int meleeHits,
        int blockedHits,
        double finalHealth,
        double finalAbsorption,
        int healingPotionsRemaining,
        int goldenApplesRemaining,
        int kills,
        int deaths,
        int longestCombo,
        int wTapSuccesses,
        int wTapAttempts,
        int missedPotions,
        int thrownPotions,
        int resolvedPotions,
        int bowHits,
        int bowShots,
        int criticalHits,
        int jumpResets,
        int aimSuccesses,
        int aimAttempts
) {
    /** Older callers and stored inputs predate the additional mechanics counters. */
    public MatchRatingStats(double damageDealt, int meleeHits, int blockedHits,
                            double finalHealth, double finalAbsorption, int healingPotionsRemaining,
                            int goldenApplesRemaining, int kills, int deaths, int longestCombo,
                            int wTapSuccesses, int wTapAttempts, int missedPotions, int thrownPotions,
                            int resolvedPotions, int bowHits, int bowShots) {
        this(damageDealt, meleeHits, blockedHits, finalHealth, finalAbsorption, healingPotionsRemaining,
                goldenApplesRemaining, kills, deaths, longestCombo, wTapSuccesses, wTapAttempts,
                missedPotions, thrownPotions, resolvedPotions, bowHits, bowShots, 0, 0, 0, 0);
    }

    public static MatchRatingStats capture(MatchGamePlayerData data, Snapshot snapshot) {
        return new MatchRatingStats(data.getDamageDealt(), data.getHits(), data.getBlockedHits(),
                snapshot.getHealth(), snapshot.getHealth() > 0.0D ? snapshot.getAbsorption() : 0.0D,
                countItems(snapshot, MatchRatingStats::isInstantHealingPotion),
                countItems(snapshot, MatchRatingStats::isGoldenApple),
                data.getKills(), data.getDeaths(), data.getLongestCombo(),
                data.getWTapSuccesses(), data.getWTapAttempts(), data.getHealingPotionsMissed(),
                data.getHealingPotionsThrown(), data.getHealingPotionsResolved(),
                data.getBowHits(), data.getBowShots(), data.getCriticalHits(), data.getJumpResets(),
                data.getAimSuccesses(), data.getAimAttempts());
    }

    public static boolean isInstantHealingPotion(ItemStack item) {
        return item != null && (item.getType() == Material.POTION || item.getType() == Material.SPLASH_POTION)
                && PotionUtil.getPotionEffects(item).stream().anyMatch(effect ->
                effect.getType().equals(org.bukkit.potion.PotionEffectType.INSTANT_HEALTH));
    }

    public static boolean isGoldenApple(ItemStack item) {
        return item != null && (item.getType() == Material.GOLDEN_APPLE
                || item.getType() == Material.ENCHANTED_GOLDEN_APPLE);
    }

    private static int countItems(Snapshot snapshot, Predicate<ItemStack> predicate) {
        // Snapshot.inventory comes from PlayerInventory#getContents and already includes the offhand.
        return Arrays.stream(snapshot.getInventory())
                .filter(item -> item != null && predicate.test(item))
                .mapToInt(ItemStack::getAmount)
                .sum();
    }
}
