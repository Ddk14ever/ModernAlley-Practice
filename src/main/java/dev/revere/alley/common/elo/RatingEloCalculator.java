package dev.revere.alley.common.elo;

import org.bukkit.configuration.ConfigurationSection;

/** Calculates both players from their pre-match Elo and independently weighted match ratings. */
public final class RatingEloCalculator {
    private RatingEloCalculator() {
    }

    public record Settings(double kFactor, double expectationDivisor, double minimumRatingWeight,
                           double maximumRatingWeight, double fullConfidenceHits, int maximumChange) {
        public Settings {
            kFactor = finite(kFactor, 24.0D, 0.0D, Integer.MAX_VALUE);
            expectationDivisor = finite(expectationDivisor, 400.0D, 1.0D, Double.MAX_VALUE);
            minimumRatingWeight = finite(minimumRatingWeight, 0.45D, 0.0D, 1.0D);
            maximumRatingWeight = finite(maximumRatingWeight, 0.70D, minimumRatingWeight, 1.0D);
            fullConfidenceHits = finite(fullConfidenceHits, 40.0D, 1.0D, Double.MAX_VALUE);
            maximumChange = Math.max(0, maximumChange);
        }

        public static Settings fromConfig(ConfigurationSection config) {
            String root = "rating-elo.";
            return new Settings(config.getDouble(root + "k-factor", 24.0D),
                    config.getDouble(root + "expectation-divisor", 400.0D),
                    config.getDouble(root + "minimum-rating-weight", 0.45D),
                    config.getDouble(root + "maximum-rating-weight", 0.70D),
                    config.getDouble(root + "full-confidence-hits", 40.0D),
                    (int) finite(config.getDouble(root + "maximum-change", 30.0D),
                            30.0D, 0.0D, Integer.MAX_VALUE));
        }
    }

    public static EloResult calculate(int oldWinnerElo, int oldLoserElo, double winnerRating,
                                      double loserRating, long combatHits, Settings settings) {
        double confidence = Math.min(1.0D, Math.max(0L, combatHits) / settings.fullConfidenceHits());
        double ratingWeight = settings.minimumRatingWeight()
                + (settings.maximumRatingWeight() - settings.minimumRatingWeight()) * confidence;
        int newWinnerElo = calculatePlayer(oldWinnerElo, oldLoserElo, 1.0D, winnerRating, ratingWeight, settings);
        int newLoserElo = calculatePlayer(oldLoserElo, oldWinnerElo, 0.0D, loserRating, ratingWeight, settings);
        return new EloResult(newWinnerElo, newLoserElo);
    }

    private static int calculatePlayer(int playerElo, int opponentElo, double resultScore,
                                       double rating, double ratingWeight, Settings settings) {
        double expected = 1.0D / (1.0D + Math.pow(10.0D,
                ((double) opponentElo - playerElo) / settings.expectationDivisor()));
        double ratingScore = finite(rating, 1.0D, 0.0D, 2.0D) / 2.0D;
        double actual = (1.0D - ratingWeight) * resultScore + ratingWeight * ratingScore;
        double change = Math.max(-settings.maximumChange(),
                Math.min(settings.maximumChange(), settings.kFactor() * (actual - expected)));
        // Round magnitudes symmetrically so +0.5 and -0.5 have the same strength.
        long roundedChange = (long) Math.copySign(Math.floor(Math.abs(change) + 0.5D), change);
        long updated = (long) playerElo + roundedChange;
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, updated));
    }

    private static double finite(double value, double fallback, double minimum, double maximum) {
        double usable = Double.isFinite(value) ? value : fallback;
        return Math.max(minimum, Math.min(maximum, usable));
    }
}
