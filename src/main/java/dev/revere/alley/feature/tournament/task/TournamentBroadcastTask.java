package dev.revere.alley.feature.tournament.task;

import dev.revere.alley.common.text.CC;
import dev.revere.alley.common.text.HostedGameAnnouncement;
import dev.revere.alley.feature.tournament.model.Tournament;
import dev.revere.alley.feature.tournament.model.TournamentParticipant;
import dev.revere.alley.feature.tournament.model.TournamentState;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @author Remi
 * @project alley-practice
 * @date 6/08/2025
 */
public class TournamentBroadcastTask implements Runnable {
    private final Tournament tournament;
    private long lastProgressBroadcast = 0L;

    /**
     * Creates a new broadcast task for the given tournament.
     * 为给定的锦标赛创建一个新的广播任务。
     *
     * @param tournament The tournament to broadcast.
     *                   要广播的锦标赛。
     */
    public TournamentBroadcastTask(Tournament tournament) {
        this.tournament = tournament;
    }

    /**
     * Renders the broadcast card for all players across tournament phases.
     * Cancels only when the tournament ends. After starting, broadcasts are
     * throttled to once every 30 seconds to avoid spam.
     * 在所有锦标赛阶段为所有玩家渲染广播卡片。
     * 仅在锦标赛结束时取消。开始后，广播被限制为每 30 秒一次以避免刷屏。
     */
    @Override
    public void run() {
        TournamentState state = tournament.getState();

        if (state == TournamentState.ENDED) {
            if (tournament.getBroadcastTask() != null) {
                tournament.getBroadcastTask().cancel();
            }
            return;
        }

        if (state == TournamentState.IN_PROGRESS || state == TournamentState.INTERMISSION) {
            long now = System.currentTimeMillis();
            if ((now - lastProgressBroadcast) < 30_000L) {
                return;
            }
            lastProgressBroadcast = now;
        }

        int currentPlayers =
                (state == TournamentState.WAITING || state == TournamentState.STARTING)
                        ? tournament.getWaitingPool().stream()
                        .mapToInt(TournamentParticipant::getSize)
                        .sum()
                        : tournament.getRoundParticipants().stream()
                        .mapToInt(TournamentParticipant::getSize)
                        .sum();

        int maxPlayers = tournament.getMaxTeams() * tournament.getTeamSize();
        String status;
        switch (state) {
            case STARTING:
                status = " &7Starting...";
                break;
            case IN_PROGRESS:
                status = " &7In Progress...";
                break;
            case INTERMISSION:
                status = " &7Waiting for next round...";
                break;
            default:
                status = " &7Waiting for players...";
        }
        List<String> playerNames = tournament.getWaitingPool().stream()
                .flatMap(participant -> participant.getOnlinePlayers().stream())
                .map(Player::getName)
                .collect(Collectors.toList());

        HostedGameAnnouncement card = new HostedGameAnnouncement(
                "&6&lTournament &7(" + tournament.getDisplayName() + ")",
                tournament.getKit().getDisplayName(), tournament.getHostName(),
                currentPlayers, maxPlayers, status, playerNames);

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            boolean alreadyJoined = tournament.getWaitingPool().stream()
                    .anyMatch(participant -> participant.containsPlayer(viewer.getUniqueId()));

            TextComponent actionComponent;
            if (state == TournamentState.WAITING || state == TournamentState.STARTING) {
                actionComponent = HostedGameAnnouncement.joinAction(alreadyJoined, "tournament",
                        "/tournament join " + tournament.getNumericId());
            } else {
                actionComponent = new TextComponent(CC.translate(" &a&l(Click to View)"));
                actionComponent.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new BaseComponent[]{
                        new TextComponent(CC.translate("&aClick to view the tournament status"))
                }));
                actionComponent.setClickEvent(new ClickEvent(
                        ClickEvent.Action.RUN_COMMAND, "/tournament info " + tournament.getNumericId()));
            }

            card.sendTo(viewer, actionComponent);
        }
    }
}
