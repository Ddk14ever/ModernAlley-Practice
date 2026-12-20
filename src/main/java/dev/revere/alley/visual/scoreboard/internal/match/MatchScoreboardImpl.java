package dev.revere.alley.visual.scoreboard.internal.match;

import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.MatchState;
import dev.revere.alley.feature.match.internal.types.HideAndSeekMatch;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.feature.match.model.GameParticipant;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.feature.cps.CPSManager;
import dev.revere.alley.visual.scoreboard.Scoreboard;
import dev.revere.alley.visual.scoreboard.internal.match.types.state.MatchScoreboardEndingImpl;
import dev.revere.alley.visual.scoreboard.internal.match.types.state.MatchScoreboardStartingImpl;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Collections;
import java.util.List;

/**
 * @author Emmy
 * @project Alley
 * @since 30/04/2025
 */
public class MatchScoreboardImpl implements Scoreboard, Listener {
    static final CPSManager cpsMgr = dev.revere.alley.feature.cps.CPSListener.getCpsManager();
    private final MatchScoreboardRegistry registry;

    private final MatchScoreboardStartingImpl matchScoreboardStarting;
    private final MatchScoreboardEndingImpl matchScoreboardEnding;

    public MatchScoreboardImpl() {
        this.registry = new MatchScoreboardRegistry();
        this.registry.initialize();

        this.matchScoreboardStarting = new MatchScoreboardStartingImpl();
        this.matchScoreboardEnding = new MatchScoreboardEndingImpl();

        AlleyPlugin.getInstance().getServer().getPluginManager().registerEvents(this, AlleyPlugin.getInstance());
    }

    @Override
    public List<String> getLines(Profile profile) {
        return Collections.emptyList();
    }

    @Override
    public List<String> getLines(Profile profile, Player player) {
        Match match = profile.getMatch();
        if (match == null) return Collections.emptyList();

        GameParticipant<MatchGamePlayer> you = match.getParticipant(player);
        GameParticipant<MatchGamePlayer> opponent = match.getOpponent(player);
        if (you == null || opponent == null) {
            return Collections.emptyList();
        }

        MatchScoreboard scoreboardImpl = registry.getScoreboard(match);
        if (match instanceof HideAndSeekMatch hideAndSeek
                && (hideAndSeek.isIntermissionPhase() || hideAndSeek.isSelectingRoles())) {
            return scoreboardImpl == null ? Collections.emptyList()
                    : scoreboardImpl.getLines(profile, player, you, opponent);
        }

        if (match.getState() == MatchState.STARTING) {
            return matchScoreboardStarting.getLines(profile, player, you, opponent);
        }
        if (match.getState() == MatchState.ENDING_MATCH) {
            return matchScoreboardEnding.getLines(profile, player, you, opponent);
        }

        if (scoreboardImpl == null) {
            return Collections.emptyList();
        }

        return scoreboardImpl.getLines(profile, player, you, opponent);
    }
}
