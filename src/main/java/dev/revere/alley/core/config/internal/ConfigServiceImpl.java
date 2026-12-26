package dev.revere.alley.core.config.internal;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.bootstrap.AlleyContext;
import dev.revere.alley.bootstrap.annotation.Service;
import dev.revere.alley.common.TaskUtil;
import dev.revere.alley.common.logger.Logger;
import dev.revere.alley.core.config.ConfigService;
import lombok.Getter;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.InvalidConfigurationException;
import java.io.IOException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * @author Emmy
 * @project Alley
 * @date 19/04/2024 - 17:39
 *
 * 配置服务的实现类，负责加载、重载和保存所有 YAML 配置文件。
 * Implementation of the config service, responsible for loading, reloading and saving all YAML config files.
 */
@Getter
@Service(provides = ConfigService.class, priority = 20)
public class ConfigServiceImpl implements ConfigService {
    private final AlleyPlugin plugin;

    private final Map<String, FileConfiguration> fileConfigurations = new HashMap<>();
    private final Map<String, File> configFiles = new HashMap<>();

    private FileConfiguration settingsConfig, globalMessagesConfig, gameMessagesConfig, databaseConfig, kitsConfig, arenasConfig,
            scoreboardConfig, tabListConfig, divisionsConfig, menusConfig, titlesConfig, levelsConfig,
            pearlConfig, abilityConfig, visualsConfig, saltyMessagesConfig, yeetMessagesConfig,
            nerdMessagesConfig, spigotCommunityMessagesConfig, texturesConfig, hotbarConfig, botConfig,
            challengesConfig, customItemsConfig, autoClickConfig, ratingConfig;

    private final String[] configFileNames = {
            "database/database.yml",

            "messages/global-messages.yml", "messages/game-messages.yml",
            "settings.yml", "menus.yml", "challenges.yml",

            "storage/kits.yml", "storage/arenas.yml", "storage/divisions.yml", "storage/titles.yml", "storage/levels.yml",

            "providers/scoreboard.yml", "providers/tab-list.yml", "providers/textures.yml", "storage/hotbar.yml",
            "providers/pearls.yml", "providers/abilities.yml", "providers/visuals.yml", "providers/bots.yml",
            "providers/custom-items.yml", "autoclick.yml", "rating.yml",

            "cosmetics/messages/salty_messages.yml", "cosmetics/messages/yeet_messages.yml",
            "cosmetics/messages/nerd_messages.yml", "cosmetics/messages/spigot_community_messages.yml",
    };

    /**
     * Constructor for DI. Receives the main bootstrap instance from the AlleyContext.
     *
     * 依赖注入构造函数，从 AlleyContext 接收主引导实例。
     */
    public ConfigServiceImpl(AlleyPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void setup(AlleyContext context) {
        for (String fileName : this.configFileNames) {
            this.loadConfig(fileName);
        }

        this.assignConfigs();
    }

    @Override
    public void reloadConfigs() {
        this.configFiles.clear();

        for (String fileName : this.configFileNames) {
            this.loadConfig(fileName);
        }

        this.assignConfigs();
    }

    /**
     * Reloads all configuration files with detailed debug output to the sender and console.
     *
     * 重新加载所有配置文件，并向发送者和控制台输出详细的调试信息。
     *
     * @param sender The command sender who initiated the reload.
     *               发起重载的命令发送者。
     */
    private void reloadConfigsAndDebug(CommandSender sender) {
        long timeTaken = System.nanoTime();

        try {
            Logger.sendMessageAndLog(sender, "");
            Logger.sendMessageAndLog(sender, "&fReload process &a&lSTARTING&f.");
            Logger.sendMessageAndLog(sender, "&fPlease wait...");
            Logger.sendMessageAndLog(sender, "");

            TaskUtil.runLaterAsync(() -> {
                long totalReloadTime = 0L;
                long delay = 0L;
                long delayIncrement = 5L;

                for (String fileName : this.configFileNames) {
                    long startTime = System.nanoTime();

                    this.loadConfig(fileName);

                    long endTime = System.nanoTime();
                    long timeTakenForFile = (endTime - startTime) / 1_000_000;

                    totalReloadTime += timeTakenForFile;

                    TaskUtil.runLaterAsync(() -> {
                        Logger.sendMessageAndLog(sender, "&a✔  &6" + fileName);
                    }, delay);

                    delay += delayIncrement;
                }

                long finalTotalReloadTime = totalReloadTime;

                TaskUtil.runLaterAsync(() -> {
                    this.assignConfigs();

                    Logger.sendMessageAndLog(sender, "");
                    Logger.sendMessageAndLog(sender, "&fConfig files &a&lRE&r-&a&lASSIGNED&f.");

                    long overallEndTime = System.nanoTime();
                    long overallTimeTaken = (overallEndTime - timeTaken) / 1_000_000;

                    Logger.sendMessageAndLog(sender, "&fReload process &a&lCOMPLETED&r in &6" + overallTimeTaken + "&f ms.");
                    Logger.sendMessageAndLog(sender, "&fIndividual file reloads took a total of &6" + finalTotalReloadTime + "&f ms.");
                }, delay + delayIncrement);
            }, 20L);
        } catch (Exception exception) {
            Logger.sendMessageAndLog(sender, "&c✘  &c&lFAILURE: " + exception.getMessage());
            Logger.logException("Error occurred while reloading configs.", exception);
        }
    }

    @Override
    public void saveConfig(File configFile, FileConfiguration fileConfiguration) {
        try {
            fileConfiguration.save(configFile);
        } catch (Exception exception) {
            Logger.logException("Error occurred while saving config: " + configFile.getName(), exception);
        }
    }

    @Override
    public FileConfiguration getConfig(String configName) {
        return this.fileConfigurations.get(configName);
    }

    @Override
    public File getConfigFile(String fileName) {
        return this.configFiles.get(fileName);
    }

    private void assignConfigs() {
        this.menusConfig = this.getConfig("menus.yml");
        this.pearlConfig = this.getConfig("providers/pearls.yml");
        this.abilityConfig = this.getConfig("providers/abilities.yml");
        this.visualsConfig = this.getConfig("providers/visuals.yml");
        this.settingsConfig = this.getConfig("settings.yml");
        this.globalMessagesConfig = this.getConfig("messages/global-messages.yml");
        this.gameMessagesConfig = this.getConfig("messages/game-messages.yml");
        this.databaseConfig = this.getConfig("database/database.yml");
        this.kitsConfig = this.getConfig("storage/kits.yml");
        this.arenasConfig = this.getConfig("storage/arenas.yml");
        this.titlesConfig = this.getConfig("storage/titles.yml");
        this.levelsConfig = this.getConfig("storage/levels.yml");
        this.divisionsConfig = this.getConfig("storage/divisions.yml");
        this.tabListConfig = this.getConfig("providers/tab-list.yml");
        this.texturesConfig = this.getConfig("providers/textures.yml");
        this.scoreboardConfig = this.getConfig("providers/scoreboard.yml");
        this.hotbarConfig = this.getConfig("storage/hotbar.yml");
        this.botConfig = this.getConfig("providers/bots.yml");
        this.challengesConfig = this.getConfig("challenges.yml");
        this.customItemsConfig = this.getConfig("providers/custom-items.yml");
        this.autoClickConfig = this.getConfig("autoclick.yml");
        this.ratingConfig = this.getConfig("rating.yml");
        this.saltyMessagesConfig = this.getConfig("cosmetics/messages/salty_messages.yml");
        this.yeetMessagesConfig = this.getConfig("cosmetics/messages/yeet_messages.yml");
        this.nerdMessagesConfig = this.getConfig("cosmetics/messages/nerd_messages.yml");
        this.spigotCommunityMessagesConfig = this.getConfig("cosmetics/messages/spigot_community_messages.yml");
    }

    @SuppressWarnings("ResultOfMethodCallIgnored")
    private void loadConfig(String fileName) {
        File configFile = new File(this.plugin.getDataFolder(), fileName);
        this.configFiles.put(fileName, configFile);

        if (!configFile.exists()) {
            configFile.getParentFile().mkdirs();
            this.plugin.saveResource(fileName, false);
        }

        // Keep existing references (menus and animations) attached to the reloaded values.
        FileConfiguration config = this.fileConfigurations.getOrDefault(fileName, new YamlConfiguration());
        if ("storage/kits.yml".equals(fileName) && config instanceof YamlConfiguration yamlConfiguration) {
            yamlConfiguration.options().parseComments(true);
        }
        try {
            config.load(configFile);
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException("Could not reload configuration: " + fileName, exception);
        }
        if ("settings.yml".equals(fileName)) this.migrateDebugSettings(configFile, config);
        if ("menus.yml".equals(fileName)) this.migrateSnapshotRatingLore(configFile, config);
        if ("messages/game-messages.yml".equals(fileName)) this.migrateMatchResultMessages(configFile, config);
        if ("rating.yml".equals(fileName)) this.migrateRatingSettings(configFile, config);
        if ("providers/scoreboard.yml".equals(fileName)) this.migrateEventScoreboard(configFile, config);
        this.fileConfigurations.put(fileName, config);
    }

    private void migrateDebugSettings(File configFile, FileConfiguration config) {
        try (InputStream resource = this.plugin.getResource("settings.yml")) {
            if (resource == null) return;
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(resource, StandardCharsets.UTF_8));
            boolean changed = false;
            for (String path : List.of(
                    "debug.minemenclub-hit-registration",
                    "debug.projectile-trace")) {
                if (config.contains(path)) continue;
                config.set(path, defaults.getBoolean(path, false));
                changed = true;
            }
            if (changed) this.saveConfig(configFile, config);
        } catch (java.io.IOException exception) {
            Logger.logException("Could not load missing debug settings.", exception);
        }
    }

    private void migrateEventScoreboard(File configFile, FileConfiguration config) {
        try (InputStream resource = this.plugin.getResource("providers/scoreboard.yml")) {
            if (resource == null) return;
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(resource, StandardCharsets.UTF_8));
            boolean changed = false;
            for (String phase : List.of("waiting", "starting", "running")) {
                String path = "scoreboard.lines.event." + phase;
                if (config.contains(path)) continue;
                String tournamentPhase = "running".equals(phase) ? "waiting" : phase;
                List<String> template = config.getStringList("scoreboard.lines.tournament." + tournamentPhase);
                if (template.isEmpty()) template = defaults.getStringList(path);
                List<String> eventTemplate = template.stream()
                        .map(line -> line.replace("{tournament_", "{event_")
                                .replace("ᴛᴏᴜʀɴᴀᴍᴇɴᴛ", "ᴇᴠᴇɴᴛ")
                                .replace("TOURNAMENT", "EVENT").replace("Tournament", "Event"))
                        .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
                if ("running".equals(phase) && !eventTemplate.isEmpty()) {
                    eventTemplate.set(eventTemplate.size() - 1, "&fRound #{event_round}{dot-animation}");
                }
                config.set(path, eventTemplate);
                changed = true;
            }
            if (changed) this.saveConfig(configFile, config);
        } catch (java.io.IOException exception) {
            Logger.logException("Could not load event scoreboard templates.", exception);
        }
    }

    private void migrateRatingSettings(File configFile, FileConfiguration config) {
        try (InputStream resource = this.plugin.getResource("rating.yml")) {
            if (resource == null) return;
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(resource, StandardCharsets.UTF_8));
            boolean changed = false;
            for (String path : defaults.getKeys(true)) {
                if (defaults.isConfigurationSection(path) || config.contains(path)) continue;
                config.set(path, defaults.get(path));
                changed = true;
            }
            String suffixPath = "match-rating.display.result-suffix";
            if (" &f（{rating} Rating）".equals(config.getString(suffixPath))) {
                config.set(suffixPath, defaults.getString(suffixPath));
                changed = true;
            }
            if (changed) this.saveConfig(configFile, config);
        } catch (java.io.IOException exception) {
            Logger.logException("Could not load missing rating settings.", exception);
        }
    }

    private void migrateSnapshotRatingLore(File configFile, FileConfiguration config) {
        String path = "menus.snapshot-menu.buttons.hits.lore";
        List<String> lore = config.getStringList(path);
        if (lore.isEmpty()) return;

        int insertionIndex = IntStream.range(0, lore.size())
                .filter(index -> lore.get(index).contains("{highest_combat_cps}"))
                .findFirst().orElse(lore.size());
        boolean changed = false;
        if (lore.stream().noneMatch(line -> line.contains("{aim_accuracy}"))) {
            lore.add(insertionIndex++, " &fAim Accuracy: &6{aim_accuracy}%");
            changed = true;
        }
        if (lore.stream().noneMatch(line -> line.contains("{jump_resets}"))) {
            lore.add(insertionIndex++, " &fJump Resets: &6{jump_resets}");
            changed = true;
        }
        if (lore.stream().noneMatch(line -> line.contains("{rating}"))) {
            lore.add(insertionIndex, " &fRating: &6{rating} ※");
            changed = true;
        }
        if (changed) {
            config.set(path, lore);
            this.saveConfig(configFile, config);
        }
    }

    private void migrateMatchResultMessages(File configFile, FileConfiguration config) {
        String resultPath = "match.ended.match-result.regular.format";
        List<String> previousResults = config.getStringList(resultPath);
        List<String> results = previousResults.stream().flatMap(line -> {
            String updated = line;
            if (!line.contains("{winner-rating")) {
                updated = updated.replace("{winner}", "{winner}{winner-rating-display}");
            }
            if (!line.contains("{loser-rating")) {
                updated = updated.replace("{loser}", "{loser}{loser-rating-display}");
            }
            if (updated.equals("&aWinner: &f{winner}{winner-rating-display} &7| &cLoser: &f{loser}{loser-rating-display}")) {
                return Stream.of(
                        "&aWinner: &f{winner}{winner-rating-display}",
                        "&cLoser: &f{loser}{loser-rating-display}");
            }
            return Stream.of(updated);
        }).toList();

        String eloPath = "match.ended.elo-changes.format";
        List<String> previousElo = config.getStringList(eloPath);
        List<String> elo = previousElo.stream().map(line -> line
                .replace("+{math-winner-elo}", "{winner-elo-change}")
                .replace("-{math-winner-elo}", "{winner-elo-change}")
                .replace("+{math-loser-elo}", "{loser-elo-change}")
                .replace("-{math-loser-elo}", "{loser-elo-change}")).toList();
        if (results.equals(previousResults) && elo.equals(previousElo)) return;

        if (!results.equals(previousResults)) config.set(resultPath, results);
        if (!elo.equals(previousElo)) config.set(eloPath, elo);
        this.saveConfig(configFile, config);
    }
}
