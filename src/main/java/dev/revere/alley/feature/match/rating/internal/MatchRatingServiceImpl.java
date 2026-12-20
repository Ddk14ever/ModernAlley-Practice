package dev.revere.alley.feature.match.rating.internal;

import dev.revere.alley.bootstrap.annotation.Service;
import dev.revere.alley.core.config.ConfigService;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingNoDamageImpl;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingBoxing;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingSpleef;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingSumo;
import dev.revere.alley.feature.knockback.KnockbackManager;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.model.GameParticipant;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.feature.match.rating.*;
import dev.revere.alley.feature.match.snapshot.Snapshot;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.function.Predicate;

@Service(provides = MatchRatingService.class, priority = 285)
public class MatchRatingServiceImpl implements MatchRatingService {
    private static final String ROOT = "match-rating";
    private final ConfigService configService;
    private final KnockbackManager knockbackManager;

    public MatchRatingServiceImpl(ConfigService configService, KnockbackManager knockbackManager) {
        this.configService = configService;
        this.knockbackManager = knockbackManager;
    }

    @Override
    public MatchRatingResult calculate(Match match) {
        FileConfiguration config = this.configService.getRatingConfig();
        if (!config.getBoolean(ROOT + ".enabled", true) || !match.supportsMatchRating()
                || match.getParticipants().size() < 2
                || !config.getStringList(ROOT + ".eligible-end-reasons").stream()
                .anyMatch(value -> value.equalsIgnoreCase(match.getRatingEndReason().name()))) {
            return null;
        }

        if (match.getStartTime() <= 0L) return null;
        Map<UUID, MatchRatingStats> playerStats = new LinkedHashMap<>();
        Map<UUID, List<MatchRatingStats>> opponents = new LinkedHashMap<>();
        Map<GameParticipant<MatchGamePlayer>, List<Map.Entry<UUID, MatchRatingStats>>> participantStats = new LinkedHashMap<>();
        for (GameParticipant<MatchGamePlayer> participant : match.getParticipants()) {
            List<Map.Entry<UUID, MatchRatingStats>> statsForParticipant = new ArrayList<>();
            for (MatchGamePlayer gamePlayer : participant.getAllPlayers()) {
                Snapshot snapshot = this.getFinalSnapshot(gamePlayer);
                if (snapshot == null) continue;
                MatchRatingStats stats = MatchRatingStats.capture(gamePlayer.getData(), snapshot);
                Map.Entry<UUID, MatchRatingStats> entry = Map.entry(gamePlayer.getUuid(), stats);
                statsForParticipant.add(entry);
                playerStats.put(gamePlayer.getUuid(), stats);
            }
            participantStats.put(participant, statsForParticipant);
        }
        if (playerStats.size() < 2) return null;
        participantStats.forEach((participant, ownStats) -> ownStats.forEach(player -> {
            List<MatchRatingStats> opposingStats = participantStats.entrySet().stream()
                    .filter(entry -> entry.getKey() != participant)
                    .flatMap(entry -> entry.getValue().stream())
                    .map(Map.Entry::getValue)
                    .toList();
            opponents.put(player.getKey(), opposingStats);
        }));

        Kit kit = match.getKit();
        boolean legacyCombat = this.knockbackManager.usesLegacyCombat(kit);
        List<ConfigurationSection> profiles = this.getProfiles(config, kit, legacyCombat);
        if (!this.getBoolean(profiles, "enabled", true)) return null;
        Map<MatchRatingMetric, MatchRatingCalculator.MetricSettings> metrics = new EnumMap<>(MatchRatingMetric.class);
        for (MatchRatingMetric metric : this.getAvailableMetrics(kit, legacyCombat)) {
            String path = "metrics." + metric.getKey();
            if (!this.getBoolean(profiles, path + ".enabled", true)) continue;
            metrics.put(metric, new MatchRatingCalculator.MetricSettings(
                    this.getDouble(profiles, path + ".weight", metric.getDefaultWeight()),
                    this.getDouble(profiles, path + ".scale", metric.getDefaultScale()),
                    this.getDouble(profiles, path + ".reference", metric.getDefaultReference())));
        }

        long endTime = match.getEndTime() > 0L ? match.getEndTime() : System.currentTimeMillis();
        return MatchRatingCalculator.calculate(playerStats, opponents,
                Math.max(0L, endTime - match.getStartTime()), match.getRatingEndReason(), metrics,
                this.finiteSetting(config, "rate-smoothing-seconds", 10.0D, 0.0D),
                this.finiteSetting(config, "rate-prior-attempts", 5.0D, 0.0D),
                this.finiteSetting(config, "mapping.upper-limit", 1.8D, 1.01D),
                this.finiteSetting(config, "mapping.sensitivity", 1.5D, 0.0D));
    }

    private Snapshot getFinalSnapshot(MatchGamePlayer gamePlayer) {
        boolean alive = !gamePlayer.isDead() && !gamePlayer.isDisconnected();
        if (!alive && gamePlayer.getRatingSnapshot() != null) return gamePlayer.getRatingSnapshot();
        Player player = gamePlayer.getTeamPlayer();
        return player == null ? null : new Snapshot(player, alive);
    }

    private List<ConfigurationSection> getProfiles(FileConfiguration config, Kit kit, boolean legacyCombat) {
        ConfigurationSection kits = config.getConfigurationSection(ROOT + ".profiles.kits");
        Object kitProfile = kits == null ? null : kits.getValues(false).get(kit.getName());
        return Arrays.asList(kitProfile instanceof ConfigurationSection section ? section : null,
                config.getConfigurationSection(ROOT + ".profiles.mechanics." + (legacyCombat ? "legacy" : "modern")),
                config.getConfigurationSection(ROOT + ".profiles.default"));
    }

    private Set<MatchRatingMetric> getAvailableMetrics(Kit kit, boolean legacyCombat) {
        Set<MatchRatingMetric> available = EnumSet.allOf(MatchRatingMetric.class);
        boolean healthCombat = !(kit.isSettingEnabled(KitSettingBoxing.class)
                || kit.isSettingEnabled(KitSettingSumo.class) || kit.isSettingEnabled(KitSettingSpleef.class)
                || kit.isSettingEnabled(KitSettingNoDamageImpl.class));
        if (!healthCombat) {
            available.removeAll(EnumSet.of(MatchRatingMetric.DAMAGE_PER_MINUTE, MatchRatingMetric.FINAL_HEALTH));
        }
        boolean swordBlocking = legacyCombat && this.containsItem(kit,
                item -> item.getType().name().endsWith("_SWORD"));
        if (!swordBlocking && !this.containsItem(kit, item -> item.getType() == Material.SHIELD)) {
            available.remove(MatchRatingMetric.BLOCKED_HITS_PER_MINUTE);
        }
        if (!this.containsItem(kit, MatchRatingStats::isInstantHealingPotion)) {
            available.remove(MatchRatingMetric.HEALING_POTIONS_REMAINING);
        }
        if (!this.containsItem(kit, MatchRatingStats::isGoldenApple)) {
            available.remove(MatchRatingMetric.GOLDEN_APPLES_REMAINING);
        }
        if (!this.containsItem(kit, item -> item.getType() == Material.SPLASH_POTION
                && MatchRatingStats.isInstantHealingPotion(item))) {
            available.remove(MatchRatingMetric.SPLASH_POTION_ACCURACY);
        }
        boolean hasBow = this.containsItem(kit,
                item -> item.getType() == Material.BOW || item.getType() == Material.CROSSBOW);
        boolean hasArrow = this.containsItem(kit, item -> item.getType().name().endsWith("ARROW"));
        if (!hasBow || !hasArrow) available.remove(MatchRatingMetric.BOW_ACCURACY);
        return available;
    }

    private boolean containsItem(Kit kit, Predicate<ItemStack> predicate) {
        boolean inInventory = kit.getItems() != null && Arrays.stream(kit.getItems())
                .anyMatch(item -> item != null && item.getAmount() > 0 && predicate.test(item));
        ItemStack offhand = kit.getOffhand();
        return inInventory || offhand != null && offhand.getAmount() > 0 && predicate.test(offhand);
    }

    private boolean getBoolean(List<ConfigurationSection> profiles, String path, boolean fallback) {
        return profiles.stream().filter(section -> section != null && section.isBoolean(path))
                .findFirst().map(section -> section.getBoolean(path)).orElse(fallback);
    }

    private double getDouble(List<ConfigurationSection> profiles, String path, double fallback) {
        return profiles.stream().filter(section -> section != null && section.get(path) instanceof Number)
                .findFirst().map(section -> section.getDouble(path)).orElse(fallback);
    }

    private double finiteSetting(FileConfiguration config, String path, double fallback, double minimum) {
        double value = config.getDouble(ROOT + "." + path, fallback);
        return Double.isFinite(value) ? Math.max(minimum, value) : fallback;
    }
}
