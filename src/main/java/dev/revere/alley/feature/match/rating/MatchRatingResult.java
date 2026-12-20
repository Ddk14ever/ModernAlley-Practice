package dev.revere.alley.feature.match.rating;

import lombok.Getter;

import java.util.UUID;
import java.util.Map;
import java.util.LinkedHashMap;

/** Both independent ratings and each player's metric contributions for one match. */
@Getter
public final class MatchRatingResult {
    private final UUID participantA;
    private final UUID participantB;
    private final double ratingA;
    private final double ratingB;
    private final long durationMillis;
    private final MatchRatingEndReason endReason;
    private final MatchRatingStats statsA;
    private final MatchRatingStats statsB;
    private final Map<String, Double> contributions;
    private final Map<String, Double> contributionsB;
    private final Map<UUID, Double> playerRatings;
    private final Map<UUID, MatchRatingStats> playerStats;
    private final Map<UUID, Map<String, Double>> playerContributions;

    public MatchRatingResult(UUID participantA, UUID participantB, double ratingA, double ratingB,
                             long durationMillis, MatchRatingEndReason endReason,
                             MatchRatingStats statsA, MatchRatingStats statsB, Map<String, Double> contributions) {
        this(participantA, participantB, ratingA, ratingB, durationMillis, endReason, statsA, statsB,
                contributions, oppositeContributions(contributions));
    }

    public MatchRatingResult(UUID participantA, UUID participantB, double ratingA, double ratingB,
                             long durationMillis, MatchRatingEndReason endReason,
                             MatchRatingStats statsA, MatchRatingStats statsB,
                             Map<String, Double> contributions, Map<String, Double> contributionsB) {
        this.participantA = participantA;
        this.participantB = participantB;
        this.ratingA = ratingA;
        this.ratingB = ratingB;
        this.durationMillis = durationMillis;
        this.endReason = endReason;
        this.statsA = statsA;
        this.statsB = statsB;
        this.contributions = Map.copyOf(contributions);
        this.contributionsB = Map.copyOf(contributionsB);
        this.playerRatings = Map.of(participantA, ratingA, participantB, ratingB);
        this.playerStats = Map.of(participantA, statsA, participantB, statsB);
        this.playerContributions = Map.of(participantA, Map.copyOf(contributions), participantB, Map.copyOf(contributionsB));
    }

    public MatchRatingResult(Map<UUID, Double> ratings, Map<UUID, MatchRatingStats> stats,
                             Map<UUID, Map<String, Double>> contributions,
                             long durationMillis, MatchRatingEndReason endReason) {
        if (ratings.size() < 2 || !ratings.keySet().equals(stats.keySet())) {
            throw new IllegalArgumentException("A match rating requires matching data for at least two players");
        }
        this.participantA = ratings.keySet().iterator().next();
        this.participantB = ratings.keySet().stream().skip(1).findFirst().orElseThrow();
        this.ratingA = ratings.get(this.participantA);
        this.ratingB = ratings.get(this.participantB);
        this.durationMillis = durationMillis;
        this.endReason = endReason;
        this.statsA = stats.get(this.participantA);
        this.statsB = stats.get(this.participantB);
        this.contributions = Map.copyOf(contributions.getOrDefault(this.participantA, Map.of()));
        this.contributionsB = Map.copyOf(contributions.getOrDefault(this.participantB, Map.of()));
        this.playerRatings = Map.copyOf(ratings);
        this.playerStats = Map.copyOf(stats);
        Map<UUID, Map<String, Double>> copiedContributions = new LinkedHashMap<>();
        contributions.forEach((uuid, values) -> copiedContributions.put(uuid, Map.copyOf(values)));
        this.playerContributions = Map.copyOf(copiedContributions);
    }

    private static Map<String, Double> oppositeContributions(Map<String, Double> contributions) {
        Map<String, Double> opposite = new LinkedHashMap<>();
        contributions.forEach((metric, value) -> opposite.put(metric, -value));
        return opposite;
    }

    public double getRating(UUID participant) {
        Double rating = this.playerRatings.get(participant);
        if (rating == null) throw new IllegalArgumentException("Player did not participate in this rated match: " + participant);
        return rating;
    }
}
