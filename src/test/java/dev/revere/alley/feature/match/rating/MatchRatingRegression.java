package dev.revere.alley.feature.match.rating;

import dev.revere.alley.feature.match.data.types.MatchDataSolo;
import org.bson.Document;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** Relative offsets, independent references, count bonuses, missing samples and persisted inputs. */
public final class MatchRatingRegression {
    private static final UUID PLAYER_A = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PLAYER_B = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> DAMAGE_METRICS = Map.of(
            MatchRatingMetric.DAMAGE_PER_MINUTE, new MatchRatingCalculator.MetricSettings(1.0D, 35.0D));

    public static void main(String[] args) {
        equalAndHighCounts();
        durationAndBounds();
        missingSamplesAndInvalidWeights();
        independentReferences();
        multiplayerOpposingAverages();
        referencePriorsAndOverrides();
        jumpCountBonuses();
        persistedHistory();
        System.out.println("PASS: independent ratings, references, count bonuses, bounds and history round trip");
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

    private static void independentReferences() {
        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> bow = Map.of(
                MatchRatingMetric.BOW_ACCURACY, new MatchRatingCalculator.MetricSettings(1.0D, 0.5D));
        MatchRatingResult strong = calculate(bowStats(18, 20), bowStats(16, 20), 60000L, bow);
        check(strong.getRatingA() > 1.0D && strong.getRatingB() > 1.0D,
                "Strong players were forced onto opposite sides of one");
        MatchRatingResult weak = calculate(bowStats(4, 20), bowStats(2, 20), 60000L, bow);
        check(weak.getRatingA() < 1.0D && weak.getRatingB() < 1.0D,
                "Weak players were forced onto opposite sides of one");
        MatchRatingResult baseline = calculate(bowStats(10, 20), bowStats(10, 20), 60000L, bow);
        near(baseline.getRatingA(), 1.0D, "Reference performance was not neutral");
        MatchRatingResult opponentChanged = calculate(bowStats(18, 20), bowStats(2, 20), 60000L, bow);
        near(opponentChanged.getRatingA(), strong.getRatingA(), "Opponent accuracy changed personal reference score");
        MatchRatingResult swapped = calculate(bowStats(16, 20), bowStats(18, 20), 60000L, bow);
        near(swapped.getRatingB(), strong.getRatingA(), "Reference ratings depend on participant order");
    }

    private static void multiplayerOpposingAverages() {
        UUID allyA = UUID.fromString("00000000-0000-0000-0000-000000000003");
        UUID enemyA = UUID.fromString("00000000-0000-0000-0000-000000000004");
        MatchRatingStats strongDamage = damageStats(60.0D);
        MatchRatingStats weakDamage = damageStats(20.0D);
        Map<UUID, MatchRatingStats> players = new java.util.LinkedHashMap<>();
        players.put(PLAYER_A, strongDamage);
        players.put(allyA, weakDamage);
        players.put(PLAYER_B, damageStats(40.0D));
        players.put(enemyA, damageStats(40.0D));
        Map<UUID, java.util.List<MatchRatingStats>> opponents = Map.of(
                PLAYER_A, java.util.List.of(players.get(PLAYER_B), players.get(enemyA)),
                allyA, java.util.List.of(players.get(PLAYER_B), players.get(enemyA)),
                PLAYER_B, java.util.List.of(strongDamage, weakDamage),
                enemyA, java.util.List.of(strongDamage, weakDamage));
        MatchRatingResult result = MatchRatingCalculator.calculate(players, opponents, 60000L,
                MatchRatingEndReason.ELIMINATION, DAMAGE_METRICS, 0.0D, 5.0D, 1.8D, 1.5D);
        check(result != null && result.getPlayerRatings().size() == 4,
                "Multiplayer rating did not retain every participant");
        check(result.getRating(PLAYER_A) > 1.0D && result.getRating(allyA) < 1.0D,
                "Players were not compared independently with the opposing-team average");
    }

    private static void referencePriorsAndOverrides() {
        double reference = 0.96D;
        near(MatchRatingMetric.SPLASH_POTION_ACCURACY.getValue(damageStats(0.0D), 1.0D, 5.0D, reference),
                reference, "Missing potion samples used a 50% prior");
        near(MatchRatingMetric.SPLASH_POTION_ACCURACY.getValue(damageStats(0.0D), 1.0D, 0.0D, reference),
                reference, "A zero-prior empty sample was not neutral");
        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> bow = Map.of(
                MatchRatingMetric.BOW_ACCURACY, new MatchRatingCalculator.MetricSettings(1.0D, 0.5D, 0.8D));
        MatchRatingResult configured = calculate(bowStats(8, 10), bowStats(0, 0), 60000L, bow);
        near(configured.getRatingA(), 1.0D, "Configured reference was ignored");
        near(configured.getRatingB(), 1.0D, "A player without samples was rewarded or penalized");
    }

    private static void jumpCountBonuses() {
        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> jumps = Map.of(
                MatchRatingMetric.JUMP_RESETS, new MatchRatingCalculator.MetricSettings(1.0D, 5.0D, 0.0D));
        MatchRatingStats threeJumps = mechanicStats(3);
        MatchRatingResult shortMatch = calculate(threeJumps, damageStats(0.0D), 10000L, jumps);
        MatchRatingResult longMatch = calculate(threeJumps, damageStats(0.0D), 600000L, jumps);
        near(shortMatch.getRatingA(), longMatch.getRatingA(), "Jump bonuses were divided by time");
        near(shortMatch.getRatingB(), 1.0D, "Opponent's jumps reduced the other player's rating");
        check(shortMatch.getRatingA() > 1.0D, "Jump resets provided no bonus");
        near(calculate(mechanicStats(10000), damageStats(0.0D), 60000L, jumps).getRatingA(), 1.8D,
                "Jump bonuses escaped their upper bound");
        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> threshold = Map.of(
                MatchRatingMetric.JUMP_RESETS, new MatchRatingCalculator.MetricSettings(1.0D, 5.0D, 5.0D));
        near(calculate(threeJumps, damageStats(0.0D), 60000L, threshold).getRatingA(), 1.0D,
                "A bonus-only metric penalized a player below its configured reference");
        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> disabled = new EnumMap<>(MatchRatingMetric.class);
        disabled.putAll(DAMAGE_METRICS);
        disabled.put(MatchRatingMetric.JUMP_RESETS, new MatchRatingCalculator.MetricSettings(0.0D, 5.0D));
        near(calculate(threeJumps, damageStats(0.0D), 60000L, disabled).getRatingA(),
                calculate(threeJumps, damageStats(0.0D), 60000L, DAMAGE_METRICS).getRatingA(),
                "Zero weight did not disable the new metric");
    }

    private static void persistedHistory() {
        MatchRatingStats stats = new MatchRatingStats(100.0D, 25, 3, 8.0D, 2.0D,
                4, 1, 1, 0, 8, 3, 5, 2, 12, 10, 4, 7, 6, 3, 10, 40);
        MatchRatingResult result = calculate(stats, bowStats(6, 8), 90000L, Map.of(
                MatchRatingMetric.BOW_ACCURACY, new MatchRatingCalculator.MetricSettings(1.0D, 0.5D)));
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
        check(loaded.getRatingDetails().getContributionsB().equals(result.getContributionsB()),
                "Player B's independent components changed on load");

        Document oldDocument = Document.parse(document.toJson());
        Document oldDetails = oldDocument.get("ratingDetails", Document.class);
        oldDetails.put("version", 1);
        oldDetails.remove("contributionsB");
        for (String player : new String[]{"statsA", "statsB"}) {
            Document oldStats = oldDetails.get(player, Document.class);
            for (String field : new String[]{"criticalHits", "jumpResets", "aimSuccesses", "aimAttempts"}) {
                oldStats.remove(field);
            }
        }
        MatchRatingResult oldResult = MatchRatingHistoryCodec.deserialize(oldDocument).getRatingDetails();
        check(oldResult.getStatsA().criticalHits() == 0 && oldResult.getStatsA().jumpResets() == 0
                        && oldResult.getStatsA().aimAttempts() == 0,
                "Old history fabricated additional mechanics inputs");
        result.getContributions().forEach((metric, value) ->
                near(oldResult.getContributionsB().get(metric), -value, "Old relative components were not restored"));

        document.remove("ratingDetails");
        document.remove("rating");
        document.remove("ratingEndReason");
        MatchDataSolo legacy = MatchRatingHistoryCodec.deserialize(document);
        check(legacy.getRating() == null && legacy.getRatingDetails() == null,
                "Old history was assigned a fabricated rating");
    }

    private static MatchRatingStats mechanicStats(int jumps) {
        return new MatchRatingStats(0.0D, 20, 0, 0.0D, 0.0D,
                0, 0, 0, 0, 4, 8, 20, 0, 0, 0, 0, 0, 5, jumps, 4, 20);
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
