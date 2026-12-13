package dev.revere.alley.visual.scoreboard.internal;

import dev.revere.alley.common.text.CC;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.feature.event.EventState;
import dev.revere.alley.feature.event.HostedEvent;
import dev.revere.alley.visual.scoreboard.Scoreboard;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class EventScoreboardImpl implements Scoreboard {
    @Override
    public List<String> getLines(Profile profile) {
        HostedEvent event = profile.getGameEvent();
        if (event == null) {
            return Collections.emptyList();
        }

        List<String> lines = new ArrayList<>();
        boolean showScoreboardLines = profile.getProfileData().getSettingData().isShowScoreboardLines();
        if (showScoreboardLines) {
            lines.add(CC.translate("&7&m-----------------------"));
        }
        lines.add(CC.translate("&6&lᴇᴠᴇɴᴛ"));
        lines.add(CC.translate("&6&l│ &rType: &6" + event.getDisplayName()));
        lines.add(CC.translate("&6&l│ &rKit: &6" + event.getKit().getDisplayName()));
        lines.add(CC.translate("&6&l│ &rHost: &6" + event.getHostName()));
        lines.add("");
        lines.add(CC.translate("&6&l│ &rState: &6" + event.getState().getDisplayName()));

        if (event.getState() == EventState.STARTING) {
            lines.add(CC.translate("&6&l│ &rPlayers: &6" + event.getParticipants().size() + "&f/&6" + event.getMaxPlayers()));
            lines.add(CC.translate("&6&l│ &rStarting in: &6" + Math.max(0, event.getCountdown()) + "s"));
        } else if (event.getState() == EventState.RUNNING) {
            lines.add(CC.translate("&6&l│ &rRound: &6" + Math.max(1, event.getRound())));
            lines.add(CC.translate("&6&l│ &rRemaining: &6" + event.getRemainingPlayers().size()));
        }

        if (showScoreboardLines) {
            lines.add(CC.translate("&7&m-----------------------"));
        }
        return lines;
    }

    @Override
    public List<String> getLines(Profile profile, Player player) {
        return getLines(profile);
    }
}
