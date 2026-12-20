package dev.revere.alley.feature.match.rating;

import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.LinkedHashMap;

/** Independent scores combining opponent advantages and configured performance references. */
public final class MatchRatingCalculator {
    private MatchRatingCalculator() {
    }

    public record MetricSettings(double weight, double scale, double reference) {
        public MetricSettings(double weight, double scale) {
            this(weight, scale, Double.NaN);
        }

        public boolean isValid() {
            return Double.isFinite(this.weight) && this.weight > 0.0D
                    && Double.isFinite(this.scale) && this.scale > 0.0D;
        }
    }

    public static MatchRatingResult calculate(UUID playerA, UUID playerB,
                                               MatchRatingStats statsA, MatchRatingStats statsB,
                                               long durationMillis, MatchRatingEndReason endReason,
                                               Map<MatchRatingMetric, MetricSettings> metrics,
                                               double smoothingSeconds, double priorAttempts,
                                               double upperLimit, double sensitivity) {
        Map<UUID, MatchRatingStats> players = new LinkedHashMap<>();
        players.put(playerA, statsA);
        players.put(playerB, statsB);
        Map<UUID, List<MatchRatingStats>> opponents = new LinkedHashMap<>();
        opponents.put(playerA, List.of(statsB));
        opponents.put(playerB, List.of(statsA));
        return calculate(players, opponents, durationMillis,
                endReason, metrics, smoothingSeconds, priorAttempts, upperLimit, sensitivity);
    }

    public static MatchRatingResult calculate(Map<UUID, MatchRatingStats> players,
                                               Map<UUID, List<MatchRatingStats>> opponents,
                                               long durationMillis, MatchRatingEndReason endReason,
                                               Map<MatchRatingMetric, MetricSettings> metrics,
                                               double smoothingSeconds, double priorAttempts,
                                               double upperLimit, double sensitivity) {
        double effectiveMinutes = Math.max(1.0D, durationMillis / 1000.0D + smoothingSeconds) / 60.0D;
        Map<UUID, Map<String, Double>> contributions = new LinkedHashMap<>();
        players.keySet().forEach(uuid -> contributions.put(uuid, new LinkedHashMap<>()));
        double totalWeight = 0.0D;
        double maximumWeight = metrics.entrySet().stream()
                .filter(entry -> entry.getValue().isValid() && players.values().stream()
                        .anyMatch(stats -> entry.getKey().hasSamples(stats, stats)))
                .mapToDouble(entry -> entry.getValue().weight()).max().orElse(0.0D);
        if (maximumWeight <= 0.0D) return null;

        for (Map.Entry<MatchRatingMetric, MetricSettings> entry : metrics.entrySet()) {
            MatchRatingMetric metric = entry.getKey();
            MetricSettings settings = entry.getValue();
            if (!settings.isValid() || players.values().stream()
                    .noneMatch(stats -> metric.hasSamples(stats, stats))) continue;
            double reference = metric.resolveReference(settings.reference());
            double weight = settings.weight() / maximumWeight;
            for (Map.Entry<UUID, MatchRatingStats> player : players.entrySet()) {
                double value = metric.getValue(player.getValue(), effectiveMinutes, priorAttempts, reference);
                List<MatchRatingStats> opposingStats = opponents.getOrDefault(player.getKey(), List.of());
                double opponentValue = opposingStats.stream()
                        .mapToDouble(stats -> metric.getValue(stats, effectiveMinutes, priorAttempts, reference))
                        .average().orElse(value);
                double score = metric.getScore(value, opponentValue, reference);
                contributions.get(player.getKey()).put(metric.getKey(), clamp(score / settings.scale()) * weight);
            }
            totalWeight += weight;
        }

        double weightSum = totalWeight;
        Map<UUID, Double> ratings = new LinkedHashMap<>();
        for (Map.Entry<UUID, Map<String, Double>> entry : contributions.entrySet()) {
            entry.getValue().replaceAll((metric, contribution) -> contribution / weightSum);
            ratings.put(entry.getKey(), mapRating(entry.getValue(), upperLimit, sensitivity));
        }
        return new MatchRatingResult(ratings, players, contributions, durationMillis, endReason);
    }

    private static double mapRating(Map<String, Double> contributions, double upperLimit, double sensitivity) {
        double score = clamp(contributions.values().stream().mapToDouble(Double::doubleValue).sum());
        // Normalize tanh so a maximum advantage can actually reach the configured endpoint.
        double mappedDifference = sensitivity > 1.0E-8D
                ? Math.tanh(score * sensitivity) / Math.tanh(sensitivity)
                : score;
        return Math.exp(Math.log(upperLimit) * mappedDifference);
    }

    private static double clamp(double value) {
        return Math.max(-1.0D, Math.min(1.0D, value));
    }
}
