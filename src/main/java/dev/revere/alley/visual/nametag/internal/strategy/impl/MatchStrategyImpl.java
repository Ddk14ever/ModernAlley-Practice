package dev.revere.alley.visual.nametag.internal.strategy.impl;

import dev.revere.alley.feature.ffa.FFAMatch;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingHideAndSeek;
import dev.revere.alley.feature.kit.setting.types.visual.KitSettingEnemyNametag;
import dev.revere.alley.visual.nametag.model.NametagContext;
import dev.revere.alley.visual.nametag.NametagView;
import dev.revere.alley.visual.nametag.NametagVisibility;
import dev.revere.alley.visual.nametag.internal.strategy.NametagStrategy;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.internal.types.DefaultMatch;
import dev.revere.alley.feature.match.internal.types.HideAndSeekMatch;
import dev.revere.alley.feature.match.model.GameParticipant;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.common.text.CC;
import org.bukkit.ChatColor;

/**
 * 比赛名字标签策略实现，根据比赛中的队伍关系和游戏模式设置名字标签颜色和可见性。
 * @author Remi
 * @project alley-practice
 * @date 27/06/2025
 */
public class MatchStrategyImpl implements NametagStrategy {
    @Override
    public NametagView createNametagView(NametagContext context) {
        if (context.getViewerProfile().getState() == ProfileState.FFA) {
            FFAMatch ffa = context.getViewerProfile().getFfaMatch();
            if (ffa != null && context.getTargetProfile().getState() == ProfileState.FFA
                    && context.getTargetProfile().getFfaMatch() == ffa
                    && !context.getViewer().equals(context.getTarget())
                    && !KitSettingEnemyNametag.isVisible(ffa.getKit())) {
                return new NametagView(context.getTargetProfile().getNameColor().toString(), "", NametagVisibility.NEVER);
            }
            return null;
        }
        if (context.getViewerProfile().getState() != ProfileState.PLAYING) {
            return null;
        }

        Match match = context.getViewerProfile().getMatch();
        if (match == null) {
            return null;
        }

        if (context.getTargetProfile().getMatch() == null || !context.getTargetProfile().getMatch().equals(match)) {
            return null;
        }

        GameParticipant<MatchGamePlayer> viewerParticipant = match.getParticipant(context.getViewer());
        GameParticipant<MatchGamePlayer> targetParticipant = match.getParticipant(context.getTarget());
        boolean enemy = context.getTargetProfile().getState() == ProfileState.PLAYING
                && !context.getViewer().equals(context.getTarget())
                && viewerParticipant != null && targetParticipant != null
                && !match.isInSameTeam(context.getViewer(), context.getTarget());
        NametagVisibility visibility = enemy && !KitSettingEnemyNametag.isVisible(match.getKit())
                ? NametagVisibility.NEVER : NametagVisibility.ALWAYS;

        if (match.getKit().isSettingEnabled(KitSettingHideAndSeek.class)) {
            HideAndSeekMatch hideAndSeekMatch = (HideAndSeekMatch) match;
            GameParticipant<?> seekers = hideAndSeekMatch.getParticipantA();

            boolean viewerIsSeeker = seekers.containsPlayer(context.getViewer().getUniqueId());
            boolean targetIsSeeker = seekers.containsPlayer(context.getTarget().getUniqueId());

            if (viewerIsSeeker) {
                if (targetIsSeeker) {
                    return new NametagView(CC.translate("&a"), "", visibility);
                } else {
                    return new NametagView(CC.translate("&c"), "", NametagVisibility.NEVER);
                }
            } else {
                if (targetIsSeeker) {
                    return new NametagView(CC.translate("&c"), "", visibility);
                } else {
                    return new NametagView(CC.translate("&a"), "", visibility);
                }
            }
        }

        // Color the target by its own team (blue for participant A, red for participant B),
        // independent of who is viewing, so the in-world nametag and the tablist both show it.
        if (match.isTeamMatch() && match instanceof DefaultMatch defaultMatch) {
            if (targetParticipant != null) {
                ChatColor teamColor = defaultMatch.getTeamColor(targetParticipant);
                return new NametagView(teamColor.toString(), "", visibility);
            }
        }
        return visibility == NametagVisibility.NEVER
                ? new NametagView(context.getTargetProfile().getNameColor().toString(), "", visibility) : null;
    }
}
