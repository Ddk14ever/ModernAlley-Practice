package dev.revere.alley.common.elo;

import org.bukkit.configuration.file.YamlConfiguration;

/** Regression cases for loser gains, confidence, independent updates and configuration boundaries. */
public final class RatingEloRegression {
    private static final RatingEloCalculator.Settings DEFAULTS =
            new RatingEloCalculator.Settings(24.0D, 400.0D, 0.45D, 0.70D, 40.0D, 30);

    public static void main(String[] args) {
        equalPerformanceAndConfidence();
        loserGainsAndIndependentUpdates();
        roundingAndLimits();
        configuration();
        System.out.println("PASS: rating Elo confidence, loser gains, pre-match inputs, limits and configuration");
    }

    private static void equalPerformanceAndConfidence() {
        EloResult full = RatingEloCalculator.calculate(1000, 1000, 1.0D, 1.0D, 40L, DEFAULTS);
        check(full.getNewWinnerElo() == 1004 && full.getNewLoserElo() == 996,
                "Equal full-confidence performance changed");
        EloResult sparse = RatingEloCalculator.calculate(1000, 1000, 1.0D, 1.0D, 0L, DEFAULTS);
        check(sparse.getNewWinnerElo() == 1007 && sparse.getNewLoserElo() == 993,
                "Low confidence did not favor the win/loss result");
        EloResult moreHits = RatingEloCalculator.calculate(1000, 1000, 1.0D, 1.0D, Long.MAX_VALUE, DEFAULTS);
        check(moreHits.getNewWinnerElo() == full.getNewWinnerElo()
                        && moreHits.getNewLoserElo() == full.getNewLoserElo(),
                "Confidence exceeded its upper bound");
    }

    private static void loserGainsAndIndependentUpdates() {
        EloResult bothGain = RatingEloCalculator.calculate(1000, 1000, 1.0D / 1.55D, 1.55D, 40L, DEFAULTS);
        check(bothGain.getNewWinnerElo() == 1001 && bothGain.getNewLoserElo() == 1001,
                "A high-performing loser could not gain independently");
        EloResult sparse = RatingEloCalculator.calculate(1000, 1000, 1.0D / 1.55D, 1.55D, 0L, DEFAULTS);
        check(sparse.getNewLoserElo() < 1000, "Sparse samples received full rating influence");
        EloResult favored = RatingEloCalculator.calculate(2000, 1000, 1.0D, 1.0D, 40L, DEFAULTS);
        check(favored.getNewWinnerElo() == 1992 && favored.getNewLoserElo() == 1008,
                "Expected scores were not calculated independently from pre-match Elo");
    }

    private static void roundingAndLimits() {
        RatingEloCalculator.Settings half = new RatingEloCalculator.Settings(1.0D, 400.0D, 0.0D, 0.0D, 40.0D, 30);
        EloResult rounded = RatingEloCalculator.calculate(1000, 1000, 1.0D, 1.0D, 40L, half);
        check(rounded.getNewWinnerElo() == 1001 && rounded.getNewLoserElo() == 999,
                "Half-point changes were rounded asymmetrically");
        RatingEloCalculator.Settings capped = new RatingEloCalculator.Settings(10000.0D, 400.0D, 0.0D, 0.0D, 40.0D, 30);
        EloResult limited = RatingEloCalculator.calculate(1000, 1000, 1.0D, 1.0D, 40L, capped);
        check(limited.getNewWinnerElo() == 1030 && limited.getNewLoserElo() == 970,
                "Configured change limit was ignored");
        RatingEloCalculator.Settings zero = new RatingEloCalculator.Settings(24.0D, 400.0D, 0.45D, 0.70D, 40.0D, 0);
        EloResult stationary = RatingEloCalculator.calculate(1000, 1000, 1.8D, 0.6D, 40L, zero);
        check(stationary.getNewWinnerElo() == 1000 && stationary.getNewLoserElo() == 1000,
                "Zero change limit still moved Elo");
        EloResult extreme = RatingEloCalculator.calculate(
                Integer.MAX_VALUE, Integer.MIN_VALUE, 2.0D, 0.0D, Long.MAX_VALUE, capped);
        check(extreme.getNewWinnerElo() == Integer.MAX_VALUE && extreme.getNewLoserElo() == Integer.MIN_VALUE,
                "Extreme Elo inputs overflowed");
        EloResult atMaximum = RatingEloCalculator.calculate(
                Integer.MAX_VALUE, Integer.MAX_VALUE, 1.0D, 1.0D, 40L, capped);
        EloResult atMinimum = RatingEloCalculator.calculate(
                Integer.MIN_VALUE, Integer.MIN_VALUE, 1.0D, 1.0D, 40L, capped);
        check(atMaximum.getNewWinnerElo() == Integer.MAX_VALUE
                        && atMinimum.getNewLoserElo() == Integer.MIN_VALUE,
                "An Elo update overflowed at the integer boundary");
    }

    private static void configuration() {
        YamlConfiguration config = new YamlConfiguration();
        check(RatingEloCalculator.Settings.fromConfig(config).equals(DEFAULTS), "Defaults are inconsistent");
        config.set("rating-elo.k-factor", Double.NaN);
        config.set("rating-elo.expectation-divisor", 0.0D);
        config.set("rating-elo.minimum-rating-weight", 0.9D);
        config.set("rating-elo.maximum-rating-weight", 0.2D);
        config.set("rating-elo.full-confidence-hits", Double.POSITIVE_INFINITY);
        config.set("rating-elo.maximum-change", -100);
        RatingEloCalculator.Settings corrected = RatingEloCalculator.Settings.fromConfig(config);
        check(corrected.kFactor() == 24.0D && corrected.expectationDivisor() == 1.0D,
                "Invalid factors were not bounded");
        check(corrected.maximumRatingWeight() == corrected.minimumRatingWeight(),
                "Weight bounds were inverted");
        check(corrected.fullConfidenceHits() == 40.0D && corrected.maximumChange() == 0,
                "Invalid confidence or change limit was accepted");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
