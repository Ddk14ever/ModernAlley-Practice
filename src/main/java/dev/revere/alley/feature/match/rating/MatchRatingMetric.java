package dev.revere.alley.feature.match.rating;

import java.util.function.ToIntFunction;

/** Metric defaults and transformations shared by every kit profile. */
public enum MatchRatingMetric {
    DAMAGE_PER_MINUTE("damage-per-minute", 0.18D, 35.0D,
            (stats, minutes) -> stats.damageDealt() / minutes),
    MELEE_HITS_PER_MINUTE("melee-hits-per-minute", 0.12D, 12.0D,
            (stats, minutes) -> stats.meleeHits() / minutes),
    BLOCKED_HITS_PER_MINUTE("blocked-hits-per-minute", 0.06D, 3.0D,
            (stats, minutes) -> stats.blockedHits() / minutes),
    FINAL_HEALTH("final-health", 0.18D, 20.0D,
            (stats, minutes) -> stats.finalHealth() + stats.finalAbsorption()),
    HEALING_POTIONS_REMAINING("healing-potions-remaining", 0.07D, 8.0D,
            (stats, minutes) -> stats.healingPotionsRemaining()),
    GOLDEN_APPLES_REMAINING("golden-apples-remaining", 0.07D, 4.0D,
            (stats, minutes) -> stats.goldenApplesRemaining()),
    KILLS("kills", 0.03D, 1.0D, (stats, minutes) -> stats.kills()),
    DEATHS("deaths", 0.03D, 1.0D, (stats, minutes) -> -stats.deaths()),
    LONGEST_COMBO("longest-combo", 0.08D, 4.0D, 4.0D,
            (stats, minutes) -> stats.longestCombo()),
    W_TAP_RATE("w-tap-rate", 0.08D, 0.40D, 0.40D,
            MatchRatingStats::wTapSuccesses, MatchRatingStats::wTapAttempts),
    SPLASH_POTION_ACCURACY("splash-potion-accuracy", 0.05D, 0.10D, 0.96D,
            stats -> stats.resolvedPotions() - stats.missedPotions(), MatchRatingStats::resolvedPotions),
    BOW_ACCURACY("bow-accuracy", 0.05D, 0.50D, 0.50D,
            MatchRatingStats::bowHits, MatchRatingStats::bowShots),
    JUMP_RESETS("jump-resets", 0.05D, 5.0D, 0.0D,
            (stats, minutes) -> stats.jumpResets()),
    CRITICAL_HIT_RATE("critical-hit-rate", 0.05D, 0.25D, 0.25D,
            MatchRatingStats::criticalHits, MatchRatingStats::meleeHits),
    AIM_ACCURACY("aim-accuracy", 0.10D, 0.20D, 0.20D,
            MatchRatingStats::aimSuccesses, MatchRatingStats::aimAttempts);

    @FunctionalInterface
    private interface Value {
        double calculate(MatchRatingStats stats, double effectiveMinutes);
    }

    private final String key;
    private final double defaultWeight;
    private final double defaultScale;
    private final double defaultReference;
    private final Value value;
    private final ToIntFunction<MatchRatingStats> successes;
    private final ToIntFunction<MatchRatingStats> attempts;

    MatchRatingMetric(String key, double weight, double scale, Value value) {
        this(key, weight, scale, Double.NaN, value);
    }

    MatchRatingMetric(String key, double weight, double scale, double reference, Value value) {
        this(key, weight, scale, reference, value, null, null);
    }

    MatchRatingMetric(String key, double weight, double scale, double reference,
                      ToIntFunction<MatchRatingStats> successes, ToIntFunction<MatchRatingStats> attempts) {
        this(key, weight, scale, reference, null, successes, attempts);
    }

    MatchRatingMetric(String key, double weight, double scale, double reference, Value value,
                      ToIntFunction<MatchRatingStats> successes, ToIntFunction<MatchRatingStats> attempts) {
        this.key = key;
        this.defaultWeight = weight;
        this.defaultScale = scale;
        this.defaultReference = reference;
        this.value = value;
        this.successes = successes;
        this.attempts = attempts;
    }

    public String getKey() { return this.key; }
    public double getDefaultWeight() { return this.defaultWeight; }
    public double getDefaultScale() { return this.defaultScale; }
    public double getDefaultReference() { return this.defaultReference; }
    public boolean usesReference() { return Double.isFinite(this.defaultReference); }

    public boolean hasSamples(MatchRatingStats a, MatchRatingStats b) {
        if (this == LONGEST_COMBO) return a.meleeHits() > 0 || b.meleeHits() > 0;
        return this.attempts == null || this.attempts.applyAsInt(a) > 0 || this.attempts.applyAsInt(b) > 0;
    }

    public double resolveReference(double configured) {
        if (!this.usesReference()) return 0.0D;
        double reference = Double.isFinite(configured) ? configured : this.defaultReference;
        if (this.attempts != null) return Math.max(0.0D, Math.min(1.0D, reference));
        return Math.max(0.0D, reference);
    }

    public double getScore(double value, double opponentValue, double reference) {
        if (!this.usesReference()) return value - opponentValue;
        double score = value - reference;
        return this == JUMP_RESETS ? Math.max(0.0D, score) : score;
    }

    public double getValue(MatchRatingStats stats, double minutes, double priorAttempts, double reference) {
        if (this.attempts == null) return this.value.calculate(stats, minutes);
        double count = Math.max(0, this.attempts.applyAsInt(stats));
        double successful = Math.max(0.0D, Math.min(count, this.successes.applyAsInt(stats)));
        double denominator = count + priorAttempts;
        return denominator == 0.0D ? reference : (successful + priorAttempts * reference) / denominator;
    }
}
