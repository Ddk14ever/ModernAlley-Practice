package dev.revere.alley.feature.match.rating;

/** The event that ended a match for rating eligibility and diagnostics. */
public enum MatchRatingEndReason {
    ELIMINATION,
    FORFEIT,
    ENVIRONMENT,
    CANCELLED,
    TIMEOUT,
    OTHER
}
