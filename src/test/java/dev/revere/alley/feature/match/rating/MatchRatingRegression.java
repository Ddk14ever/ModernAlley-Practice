package dev.revere.alley.feature.match.rating;

import dev.revere.alley.feature.match.data.types.MatchDataSolo;
import org.bson.Document;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** Regression cases for offset inflation, missing samples, bounded mapping and persisted rate denominators. */
public final class MatchRatingRegression {
    private static final UUID PLAYER_A = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PLAYER_B = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> DAMAGE_METRICS = Map.of(
            MatchRatingMetric.DAMAGE_PER_MINUTE, new MatchRatingCalculator.MetricSettings(1.0D, 35.0D));

    public static void main(String[] args) {
        equalAndHighCounts();
        durationAndBounds();
        missingSamplesAndInvalidWeights();
        persistedHistory();
        System.out.println("PASS: rating offsets, time normalization, bounds, sample confidence and history round trip");
    }

    private static void equalAndHighCounts() {
        MatchRatingResult equal = calculate(damageStats(1000000.0D), damageStats(1000000.0D), 60000L, DAMAGE_METRICS);
        near(equal.getRatingA(), 1.0D, "Equal large totals inflated player A");
        near(equal.getRatingB(), 1.0D, "Equal large totals inflated player B");

        MatchRatingResult ordinary = calculate(damageStats(100.0D), damageStats(80.0D), 60000L, DAMAGE_METRICS);
        MatchRatingResult large = calculate(damageStats(1000100.0D), damageStats(1000080.0D), 60000L, DAMAGE_METRICS);
        near(ordinary.getRatingA(), large.getRatingA(), "Adding the same total to both players changed their ratings");
        MatchRatingResult swapped = calculate(damageStats(80.0D), damageStats(100.0D), 60000L, DAMAGE_METRICS);
        near(ordinary.getRatingA(), swapped.getRatingB(), "Participant ordering changed the rating");
        check(ordinary.getRatingA() + ordinary.getRatingB() > 2.0D,
                "The pair's arithmetic mean was forced to one");
    }

    private static void durationAndBounds() {
        MatchRatingResult oneMinute = calculate(damageStats(20.0D), damageStats(10.0D), 60000L, DAMAGE_METRICS);
        MatchRatingResult twoMinutes = calculate(damageStats(40.0D), damageStats(20.0D), 120000L, DAMAGE_METRICS);
        near(oneMinute.getRatingA(), twoMinutes.getRatingA(), "Equal per-minute advantages produced different ratings");

        MatchRatingResult maximum = calculate(damageStats(10000.0D), damageStats(0.0D), 0L, DAMAGE_METRICS);
        near(maximum.getRatingA(), 1.8D, "Upper endpoint is unreachable");
        near(maximum.getRatingB(), 1.0D / 1.8D, "Lower endpoint changed");
        near(maximum.getRatingA() * maximum.getRatingB(), 1.0D, "Reciprocal mapping changed");
    }

    private static void missingSamplesAndInvalidWeights() {
        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> metrics = new EnumMap<>(MatchRatingMetric.class);
        metrics.putAll(DAMAGE_METRICS);
        metrics.put(MatchRatingMetric.BOW_ACCURACY, new MatchRatingCalculator.MetricSettings(100.0D, 1.0D));
        MatchRatingResult withUnusedBow = calculate(damageStats(20.0D), damageStats(10.0D), 60000L, metrics);
        MatchRatingResult damageOnly = calculate(damageStats(20.0D), damageStats(10.0D), 60000L, DAMAGE_METRICS);
        near(withUnusedBow.getRatingA(), damageOnly.getRatingA(), "An unused rate diluted active metric weights");
        check(!withUnusedBow.getContributions().containsKey("bow-accuracy"), "A missing rate was scored as zero");

        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> bow = Map.of(
                MatchRatingMetric.BOW_ACCURACY, new MatchRatingCalculator.MetricSettings(1.0D, 1.0D));
        check(calculate(damageStats(0.0D), damageStats(0.0D), 60000L, bow) == null,
                "No applicable samples fabricated a rating");
        MatchRatingResult oneShot = calculate(bowStats(1, 1), bowStats(0, 0), 60000L, bow);
        MatchRatingResult manyShots = calculate(bowStats(20, 20), bowStats(0, 0), 60000L, bow);
        check(oneShot.getRatingA() < manyShots.getRatingA(), "A single success bypassed rate sample smoothing");

        metrics.put(MatchRatingMetric.BOW_ACCURACY, new MatchRatingCalculator.MetricSettings(Double.NaN, 1.0D));
        near(calculate(damageStats(20.0D), damageStats(10.0D), 60000L, metrics).getRatingA(),
                damageOnly.getRatingA(), "An invalid weight poisoned the calculation");
        metrics.put(MatchRatingMetric.DAMAGE_PER_MINUTE, new MatchRatingCalculator.MetricSettings(Double.MAX_VALUE, 35.0D));
        metrics.put(MatchRatingMetric.FINAL_HEALTH, new MatchRatingCalculator.MetricSettings(Double.MAX_VALUE, 20.0D));
        check(Double.isFinite(calculate(damageStats(20.0D), damageStats(10.0D), 60000L, metrics).getRatingA()),
                "Large finite weights overflowed the calculation");
    }

    private static void persistedHistory() {
        MatchRatingStats stats = new MatchRatingStats(100.0D, 25, 3, 8.0D, 2.0D,
                4, 1, 1, 0, 8, 3, 5, 2, 12, 10, 4, 7);
        MatchRatingResult result = calculate(stats, damageStats(50.0D), 90000L, DAMAGE_METRICS);
        MatchDataSolo match = new MatchDataSolo("NoDebuff", "Arena", PLAYER_A, PLAYER_B, 123456789L);
        match.setRanked(true);
        match.setRating(result.getRatingA());
        match.setRatingEndReason(MatchRatingEndReason.ELIMINATION.name());
        match.setRatingDetails(result);
        // JSON round trip also verifies that the document contains only BSON-compatible values.
        Document document = Document.parse(MatchRatingHistoryCodec.serialize(match).toJson());
        MatchDataSolo loaded = MatchRatingHistoryCodec.deserialize(document);
        check(loaded.getCreationTime() == match.getCreationTime(), "Loading changed the original match date");
        check(loaded.getRatingDetails().getStatsA().equals(stats), "Raw inputs or rate denominators were lost");
        near(loaded.getRating(), match.getRating(), "Stored rating changed on load");
        check(loaded.getRatingDetails().getContributions().equals(result.getContributions()), "Components changed on load");

        document.remove("ratingDetails");
        document.remove("rating");
        document.remove("ratingEndReason");
        MatchDataSolo legacy = MatchRatingHistoryCodec.deserialize(document);
        check(legacy.getRating() == null && legacy.getRatingDetails() == null,
                "Old history was assigned a fabricated rating");
    }

    private static MatchRatingStats damageStats(double damage) {
        return new MatchRatingStats(damage, 0, 0, 0.0D, 0.0D,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static MatchRatingStats bowStats(int hits, int shots) {
        return new MatchRatingStats(0.0D, 0, 0, 0.0D, 0.0D,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, hits, shots);
    }

    private static MatchRatingResult calculate(MatchRatingStats a, MatchRatingStats b, long durationMillis,
                                               Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> metrics) {
        return MatchRatingCalculator.calculate(PLAYER_A, PLAYER_B, a, b, durationMillis,
                MatchRatingEndReason.ELIMINATION, metrics, 0.0D, 5.0D, 1.8D, 1.5D);
    }

    private static void near(double actual, double expected, String message) {
        check(Double.isFinite(actual) && Math.abs(actual - expected) < 1.0E-9D, message);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
