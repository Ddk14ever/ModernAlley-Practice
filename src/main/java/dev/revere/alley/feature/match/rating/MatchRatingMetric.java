package dev.revere.alley.feature.match.rating;

import java.util.function.ToIntFunction;

/** Metric defaults and transformations shared by every kit profile. */
public enum MatchRatingMetric {
    DAMAGE_PER_MINUTE("damage-per-minute", 0.18D, 35.0D,
            (s, minutes, prior) -> s.damageDealt() / minutes),
    MELEE_HITS_PER_MINUTE("melee-hits-per-minute", 0.12D, 12.0D,
            (s, minutes, prior) -> s.meleeHits() / minutes),
    BLOCKED_HITS_PER_MINUTE("blocked-hits-per-minute", 0.06D, 3.0D,
            (s, minutes, prior) -> s.blockedHits() / minutes),
    FINAL_HEALTH("final-health", 0.18D, 20.0D,
            (s, minutes, prior) -> s.finalHealth() + s.finalAbsorption()),
    HEALING_POTIONS_REMAINING("healing-potions-remaining", 0.07D, 8.0D,
            (s, minutes, prior) -> s.healingPotionsRemaining()),
    GOLDEN_APPLES_REMAINING("golden-apples-remaining", 0.07D, 4.0D,
            (s, minutes, prior) -> s.goldenApplesRemaining()),
    KILLS("kills", 0.03D, 1.0D, (s, minutes, prior) -> s.kills()),
    DEATHS("deaths", 0.03D, 1.0D, (s, minutes, prior) -> -s.deaths()),
    LONGEST_COMBO("longest-combo", 0.08D, 10.0D, (s, minutes, prior) -> s.longestCombo()),
    W_TAP_RATE("w-tap-rate", 0.08D, 1.0D,
            (s, minutes, prior) -> smoothedRate(s.wTapSuccesses(), s.wTapAttempts(), prior),
            MatchRatingStats::wTapAttempts),
    SPLASH_POTION_ACCURACY("splash-potion-accuracy", 0.05D, 1.0D,
            (s, minutes, prior) -> smoothedRate(s.resolvedPotions() - s.missedPotions(), s.resolvedPotions(), prior),
            MatchRatingStats::resolvedPotions),
    BOW_ACCURACY("bow-accuracy", 0.05D, 1.0D,
            (s, minutes, prior) -> smoothedRate(s.bowHits(), s.bowShots(), prior),
            MatchRatingStats::bowShots);

    @FunctionalInterface
    private interface Value {
        double calculate(MatchRatingStats stats, double effectiveMinutes, double priorAttempts);
    }

    private final String key;
    private final double defaultWeight;
    private final double defaultScale;
    private final Value value;
    private final ToIntFunction<MatchRatingStats> attempts;

    MatchRatingMetric(String key, double defaultWeight, double defaultScale, Value value) {
        this(key, defaultWeight, defaultScale, value, stats -> 1);
    }

    MatchRatingMetric(String key, double defaultWeight, double defaultScale, Value value,
                      ToIntFunction<MatchRatingStats> attempts) {
        this.key = key;
        this.defaultWeight = defaultWeight;
        this.defaultScale = defaultScale;
        this.value = value;
        this.attempts = attempts;
    }

    public String getKey() { return this.key; }

    public double getDefaultWeight() { return this.defaultWeight; }

    public double getDefaultScale() { return this.defaultScale; }

    public boolean hasSamples(MatchRatingStats a, MatchRatingStats b) {
        return this.attempts.applyAsInt(a) > 0 || this.attempts.applyAsInt(b) > 0;
    }

    public double getValue(MatchRatingStats stats, double effectiveMinutes, double priorAttempts) {
        return this.value.calculate(stats, effectiveMinutes, priorAttempts);
    }

    private static double smoothedRate(int successes, int attempts, double priorAttempts) {
        double safeAttempts = Math.max(0, attempts);
        double safeSuccesses = Math.max(0.0D, Math.min(safeAttempts, successes));
        double denominator = safeAttempts + priorAttempts;
        return denominator == 0.0D ? 0.5D : (safeSuccesses + priorAttempts * 0.5D) / denominator;
    }
}
