package dev.revere.alley.feature.match.listener.types;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.utility.MatchResultFlight;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.enums.ProfileState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Match disconnect listener for handling player disconnects during matches.
 * 比赛断线监听器，用于处理玩家在比赛中断开连接的情况。
 * @author Emmy
 * @project Alley
 * @since 08/02/2025
 */
public class MatchDisconnectListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH)
    private void onPlayerQuit(PlayerQuitEvent event) {
        this.handleDisconnect(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    private void onPlayerKick(PlayerKickEvent event) {
        this.handleDisconnect(event.getPlayer());
    }

    private void handleDisconnect(Player player) {
        MatchResultFlight.clear(player);
        ProfileService profileService = AlleyPlugin.getInstance().getService(ProfileService.class);
        Profile profile = profileService.getProfiles().get(player.getUniqueId());
        if (profile == null || (profile.getState() != ProfileState.PLAYING
                && profile.getState() != ProfileState.SPECTATING)) return;

        Match match = profile.getMatch();
        if (match == null) return;
        if (match.getFromAllGamePlayers(player) != null) match.handleDisconnect(player);
        else if (match.getSpectators().contains(player.getUniqueId())) match.removeSpectator(player, true);
    }
}
