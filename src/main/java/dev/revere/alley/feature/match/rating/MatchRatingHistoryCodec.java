package dev.revere.alley.feature.match.rating;

import dev.revere.alley.feature.match.data.types.MatchDataSolo;
import org.bson.Document;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** BSON representation of solo history with optional rating details for backwards compatibility. */
public final class MatchRatingHistoryCodec {
    private MatchRatingHistoryCodec() {
    }

    public static Document serialize(MatchDataSolo match) {
        Document document = new Document("kit", match.getKit())
                .append("arena", match.getArena())
                .append("winner", match.getWinner().toString())
                .append("loser", match.getLoser().toString())
                .append("winnerName", match.getWinnerName())
                .append("loserName", match.getLoserName())
                .append("botMatch", match.isBotMatch())
                .append("creationTime", match.getCreationTime())
                .append("ranked", match.isRanked())
                .append("rating", match.getRating())
                .append("ratingEndReason", match.getRatingEndReason());
        MatchRatingResult rating = match.getRatingDetails();
        if (rating != null) {
            document.append("ratingDetails", new Document("version", 2)
                    .append("participantA", rating.getParticipantA().toString())
                    .append("participantB", rating.getParticipantB().toString())
                    .append("ratingA", rating.getRatingA())
                    .append("ratingB", rating.getRatingB())
                    .append("durationMillis", rating.getDurationMillis())
                    .append("endReason", rating.getEndReason().name())
                    .append("statsA", serializeStats(rating.getStatsA()))
                    .append("statsB", serializeStats(rating.getStatsB()))
                    .append("contributions", new Document(rating.getContributions()))
                    .append("contributionsB", new Document(rating.getContributionsB())));
        }
        return document;
    }

    public static MatchDataSolo deserialize(Document document) {
        MatchDataSolo match = new MatchDataSolo(document.getString("kit"), document.getString("arena"),
                UUID.fromString(requiredString(document, "winner")), UUID.fromString(requiredString(document, "loser")),
                number(document, "creationTime", 0L).longValue());
        match.setRanked(document.getBoolean("ranked", false));
        match.setWinnerName(document.getString("winnerName"));
        match.setLoserName(document.getString("loserName"));
        match.setBotMatch(document.getBoolean("botMatch", false));
        match.setRatingEndReason(document.getString("ratingEndReason"));
        Object storedRating = document.get("rating");
        if (storedRating instanceof Number rating && Double.isFinite(rating.doubleValue())) {
            match.setRating(rating.doubleValue());
        }
        Document rating = document.get("ratingDetails", Document.class);
        if (rating == null) return match;
        int version = number(rating, "version", 1).intValue();
        if (version < 1 || version > 2) return match;

        Document components = rating.get("contributions", Document.class);
        Map<String, Double> contributions = new LinkedHashMap<>();
        if (components != null) {
            components.forEach((metric, value) -> contributions.put(metric, number(components, metric, 0.0D).doubleValue()));
        }
        Map<String, Double> contributionsB = new LinkedHashMap<>();
        Document componentsB = rating.get("contributionsB", Document.class);
        if (version == 1) {
            contributions.forEach((metric, value) -> contributionsB.put(metric, -value));
        } else if (componentsB != null) {
            componentsB.forEach((metric, value) ->
                    contributionsB.put(metric, number(componentsB, metric, 0.0D).doubleValue()));
        }
        match.setRatingDetails(new MatchRatingResult(
                UUID.fromString(requiredString(rating, "participantA")), UUID.fromString(requiredString(rating, "participantB")),
                number(rating, "ratingA", 1.0D).doubleValue(), number(rating, "ratingB", 1.0D).doubleValue(),
                number(rating, "durationMillis", 0L).longValue(),
                MatchRatingEndReason.valueOf(requiredString(rating, "endReason")),
                deserializeStats(rating.get("statsA", Document.class)),
                deserializeStats(rating.get("statsB", Document.class)), contributions, contributionsB));
        return match;
    }

    private static Document serializeStats(MatchRatingStats stats) {
        return new Document("damageDealt", stats.damageDealt())
                .append("meleeHits", stats.meleeHits())
                .append("blockedHits", stats.blockedHits())
                .append("finalHealth", stats.finalHealth())
                .append("finalAbsorption", stats.finalAbsorption())
                .append("healingPotionsRemaining", stats.healingPotionsRemaining())
                .append("goldenApplesRemaining", stats.goldenApplesRemaining())
                .append("kills", stats.kills())
                .append("deaths", stats.deaths())
                .append("longestCombo", stats.longestCombo())
                .append("wTapSuccesses", stats.wTapSuccesses())
                .append("wTapAttempts", stats.wTapAttempts())
                .append("missedPotions", stats.missedPotions())
                .append("thrownPotions", stats.thrownPotions())
                .append("resolvedPotions", stats.resolvedPotions())
                .append("bowHits", stats.bowHits())
                .append("bowShots", stats.bowShots())
                .append("criticalHits", stats.criticalHits())
                .append("jumpResets", stats.jumpResets())
                .append("aimSuccesses", stats.aimSuccesses())
                .append("aimAttempts", stats.aimAttempts());
    }

    private static MatchRatingStats deserializeStats(Document document) {
        Document stats = document == null ? new Document() : document;
        return new MatchRatingStats(number(stats, "damageDealt", 0.0D).doubleValue(),
                number(stats, "meleeHits", 0).intValue(), number(stats, "blockedHits", 0).intValue(),
                number(stats, "finalHealth", 0.0D).doubleValue(), number(stats, "finalAbsorption", 0.0D).doubleValue(),
                number(stats, "healingPotionsRemaining", 0).intValue(), number(stats, "goldenApplesRemaining", 0).intValue(),
                number(stats, "kills", 0).intValue(), number(stats, "deaths", 0).intValue(),
                number(stats, "longestCombo", 0).intValue(), number(stats, "wTapSuccesses", 0).intValue(),
                number(stats, "wTapAttempts", 0).intValue(), number(stats, "missedPotions", 0).intValue(),
                number(stats, "thrownPotions", 0).intValue(), number(stats, "resolvedPotions", 0).intValue(),
                number(stats, "bowHits", 0).intValue(), number(stats, "bowShots", 0).intValue(),
                number(stats, "criticalHits", 0).intValue(), number(stats, "jumpResets", 0).intValue(),
                number(stats, "aimSuccesses", 0).intValue(), number(stats, "aimAttempts", 0).intValue());
    }

    private static Number number(Document document, String key, Number fallback) {
        Object value = document.get(key);
        return value instanceof Number number && Double.isFinite(number.doubleValue()) ? number : fallback;
    }

    private static String requiredString(Document document, String key) {
        String value = document.getString(key);
        if (value == null) throw new IllegalArgumentException("Match history is missing " + key);
        return value;
    }
}
