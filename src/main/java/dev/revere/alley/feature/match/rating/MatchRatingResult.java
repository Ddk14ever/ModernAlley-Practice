package dev.revere.alley.feature.match.rating;

import lombok.Getter;

import java.util.UUID;
import java.util.Map;

/** The two relative performance ratings calculated for one match. */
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

    public MatchRatingResult(UUID participantA, UUID participantB, double ratingA, double ratingB,
                             long durationMillis, MatchRatingEndReason endReason,
                             MatchRatingStats statsA, MatchRatingStats statsB, Map<String, Double> contributions) {
        this.participantA = participantA;
        this.participantB = participantB;
        this.ratingA = ratingA;
        this.ratingB = ratingB;
        this.durationMillis = durationMillis;
        this.endReason = endReason;
        this.statsA = statsA;
        this.statsB = statsB;
        this.contributions = Map.copyOf(contributions);
    }

    public double getRating(UUID participant) {
        if (this.participantA.equals(participant)) return this.ratingA;
        if (this.participantB.equals(participant)) return this.ratingB;
        throw new IllegalArgumentException("Player did not participate in this rated match: " + participant);
    }
}
