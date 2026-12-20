package dev.revere.alley.visual.scoreboard.internal;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.core.config.ConfigService;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.feature.event.HostedEvent;
import dev.revere.alley.visual.scoreboard.Scoreboard;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;

public class EventScoreboardImpl implements Scoreboard {
    private final LobbyScoreboardImpl lobby = new LobbyScoreboardImpl();

    @Override
    public List<String> getLines(Profile profile) {
        HostedEvent event = profile.getGameEvent();
        if (event == null) return Collections.emptyList();

        String phase = switch (event.getState()) {
            case STARTING -> "starting";
            case RUNNING -> "running";
            default -> "waiting";
        };
        ConfigService config = AlleyPlugin.getInstance().getService(ConfigService.class);
        List<String> template = config.getScoreboardConfig().getStringList("scoreboard.lines.event." + phase);
        return this.lobby.getLines(profile, template).stream()
                .map(line -> line.replace("{event_type}", event.getDisplayName())
                        .replace("{event_kit}", event.getKit().getDisplayName())
                        .replace("{event_host}", event.getHostName())
                        .replace("{event_players}", String.valueOf(event.getParticipants().size()))
                        .replace("{event_max_players}", String.valueOf(event.getMaxPlayers()))
                        .replace("{event_remaining}", String.valueOf(event.getRemainingPlayers().size()))
                        .replace("{event_round}", String.valueOf(Math.max(1, event.getRound())))
                        .replace("{event_state}", event.getState().getDisplayName())
                        .replace("{countdown}", String.valueOf(Math.max(0, event.getCountdown())))
                        .replace("{dot-animation}", this.getDotAnimation().getCurrentFrame()))
                .map(CC::translate)
                .toList();
    }

    @Override
    public List<String> getLines(Profile profile, Player player) {
        return this.getLines(profile);
    }
}
