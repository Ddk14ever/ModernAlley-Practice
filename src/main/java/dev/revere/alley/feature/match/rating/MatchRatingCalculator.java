package dev.revere.alley.feature.match.rating;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Pure per-match calculation. Each included metric contributes a bounded relative advantage. */
public final class MatchRatingCalculator {
    private MatchRatingCalculator() {
    }

    public record MetricSettings(double weight, double scale) {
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
        double effectiveMinutes = Math.max(1.0D, durationMillis / 1000.0D + smoothingSeconds) / 60.0D;
        Map<String, Double> contributions = new LinkedHashMap<>();
        double totalWeight = 0.0D;
        double maximumWeight = metrics.entrySet().stream()
                .filter(entry -> entry.getValue().isValid() && entry.getKey().hasSamples(statsA, statsB))
                .mapToDouble(entry -> entry.getValue().weight()).max().orElse(0.0D);
        if (maximumWeight <= 0.0D) return null;

        for (Map.Entry<MatchRatingMetric, MetricSettings> entry : metrics.entrySet()) {
            MatchRatingMetric metric = entry.getKey();
            MetricSettings settings = entry.getValue();
            if (!settings.isValid() || !metric.hasSamples(statsA, statsB)) continue;

            double difference = metric.getValue(statsA, effectiveMinutes, priorAttempts)
                    - metric.getValue(statsB, effectiveMinutes, priorAttempts);
            double advantage = Math.max(-1.0D, Math.min(1.0D, difference / settings.scale()));
            double weight = settings.weight() / maximumWeight;
            contributions.put(metric.getKey(), advantage * weight);
            totalWeight += weight;
        }

        final double weightSum = totalWeight;
        contributions.replaceAll((metric, contribution) -> contribution / weightSum);
        double scoreDifference = Math.max(-1.0D, Math.min(1.0D,
                contributions.values().stream().mapToDouble(Double::doubleValue).sum()));
        // Normalize tanh so a maximum advantage can actually reach the configured endpoint.
        double mappedDifference = sensitivity > 1.0E-8D
                ? Math.tanh(scoreDifference * sensitivity) / Math.tanh(sensitivity)
                : scoreDifference;
        double ratingA = Math.exp(Math.log(upperLimit) * mappedDifference);
        double ratingB = 1.0D / ratingA;
        return new MatchRatingResult(playerA, playerB, ratingA, ratingB, durationMillis, endReason,
                statsA, statsB, contributions);
    }
}
