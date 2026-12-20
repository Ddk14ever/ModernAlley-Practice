package dev.revere.alley.core.profile.menu.match.button;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.constants.MessageConstant;
import dev.revere.alley.common.item.ItemBuilder;
import dev.revere.alley.common.time.DateFormat;
import dev.revere.alley.common.time.DateFormatter;
import dev.revere.alley.feature.arena.Arena;
import dev.revere.alley.feature.arena.ArenaService;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.kit.KitService;
import dev.revere.alley.feature.match.data.MatchData;
import dev.revere.alley.feature.match.data.types.MatchDataSolo;
import dev.revere.alley.library.menu.Button;
import lombok.AllArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * @author Emmy
 * @project Alley
 * @since 04/06/2025
 */
@AllArgsConstructor
public class MatchHistoryViewButton extends Button {
    protected final MatchData matchData;

    @Override
    public ItemStack getButtonItem(Player player) {
        if (this.matchData instanceof MatchDataSolo) {
            MatchDataSolo matchDataSolo = (MatchDataSolo) this.matchData;

            UUID winnerUUID = matchDataSolo.getWinner();
            UUID loserUUID = matchDataSolo.getLoser();

            OfflinePlayer winner = winnerUUID == null ? null : Bukkit.getOfflinePlayer(winnerUUID);
            OfflinePlayer loser = loserUUID == null ? null : Bukkit.getOfflinePlayer(loserUUID);
            boolean botMatch = matchDataSolo.isBotHistory();
            String winnerFallback = winnerUUID.equals(player.getUniqueId())
                    ? player.getName() : botMatch ? "Bot" : null;
            String loserFallback = loserUUID.equals(player.getUniqueId())
                    ? player.getName() : botMatch ? "Bot" : null;
            String winnerName = participantName(matchDataSolo.getWinnerName(), winner, winnerFallback);
            String loserName = participantName(matchDataSolo.getLoserName(), loser, loserFallback);

            DateFormatter dateFormatter = new DateFormatter(DateFormat.DATE_PLUS_TIME, matchDataSolo.getCreationTime());
            String date = dateFormatter.getDateFormat().format(dateFormatter.getDate());

            String rankedStatus = matchDataSolo.isRanked() ? "&6Ranked" : "&9Unranked";

            Kit kit = AlleyPlugin.getInstance().getService(KitService.class).getKit(matchDataSolo.getKit());
            Arena arena = AlleyPlugin.getInstance().getService(ArenaService.class).getArenaByName(matchDataSolo.getArena());
            List<String> lore = new ArrayList<>(List.of(
                    "&7" + date,
                    "",
                    "&6&lParticipants",
                    " &6│ Winner: &a" + winnerName,
                    " &6│ Loser: &c" + loserName,
                    "",
                    "&6&lMatch Details",
                    " &6│ Kit: &6" + (kit == null ? matchDataSolo.getKit() : kit.getDisplayName()),
                    " &6│ Arena: &6" + (arena == null ? matchDataSolo.getArena() : arena.getDisplayName())
            ));
            if (matchDataSolo.getRating() != null) {
                lore.add(" &6│ Rating: &e" + String.format(Locale.US, "%.2f", matchDataSolo.getRating()));
            }
            lore.add("");
            lore.add("&aClick to view more details!");
            return new ItemBuilder(Material.PLAYER_HEAD)
                    .name("&a&l" + winnerName + " &7vs &c&l" + loserName + " &7(" + rankedStatus + "&7)")
                    .lore(lore)
                    .hideMeta()
                    .durability(3)
                    .build();
        } else {
            return new ItemBuilder(Material.BARRIER)
                    .name("&c&lNot implemented")
                    .lore(
                            "&fThis is not implemented for team matches yet."
                    )
                    .hideMeta()
                    .build();
        }
    }

    private static String participantName(String storedName, OfflinePlayer participant, String fallbackName) {
        if (storedName != null && !storedName.isBlank()) return storedName;
        if (participant == null) return fallbackName == null ? "Unknown" : fallbackName;

        String name = participant.getName();
        return name == null || name.isBlank()
                ? fallbackName == null ? participant.getUniqueId().toString() : fallbackName
                : name;
    }

    @Override
    public void clicked(Player player, ClickType clickType) {
        if (clickType != ClickType.LEFT) return;

        player.sendMessage(MessageConstant.IN_DEVELOPMENT);
        player.closeInventory();
    }
}
