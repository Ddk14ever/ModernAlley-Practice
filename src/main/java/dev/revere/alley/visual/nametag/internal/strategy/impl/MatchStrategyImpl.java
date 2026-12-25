package dev.revere.alley.visual.nametag.internal.strategy.impl;

import dev.revere.alley.feature.ffa.FFAMatch;
import dev.revere.alley.feature.kit.setting.types.visual.KitSettingEnemyNametag;
import dev.revere.alley.visual.nametag.model.NametagContext;
import dev.revere.alley.visual.nametag.NametagView;
import dev.revere.alley.visual.nametag.NametagVisibility;
import dev.revere.alley.visual.nametag.internal.strategy.NametagStrategy;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.model.GameParticipant;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.core.profile.enums.ProfileState;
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
                    && context.getTargetProfile().getFfaMatch() == ffa) {
                boolean hiddenEnemy = !context.getViewer().equals(context.getTarget())
                        && !KitSettingEnemyNametag.isVisible(ffa.getKit());
                ChatColor color = context.getViewer().equals(context.getTarget())
                        ? ChatColor.GREEN : ChatColor.RED;
                return new NametagView(color.toString(), "",
                        hiddenEnemy ? NametagVisibility.NEVER : NametagVisibility.ALWAYS);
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
        boolean enemy = !context.getViewer().equals(context.getTarget())
                && viewerParticipant != null && targetParticipant != null
                && !match.isInSameTeam(context.getViewer(), context.getTarget());
        NametagVisibility visibility = enemy && !KitSettingEnemyNametag.isVisible(match.getKit())
                ? NametagVisibility.NEVER : NametagVisibility.ALWAYS;

        if (!match.isTeamMatch()) {
            boolean freeForAll = match instanceof dev.revere.alley.feature.match.internal.types.FFAMatch;
            ChatColor playerColor = freeForAll && !context.getViewer().equals(context.getTarget())
                    ? ChatColor.RED : ChatColor.GREEN;
            return new NametagView(playerColor.toString(), "", visibility);
        }

        ChatColor playerColor = enemy ? ChatColor.RED : ChatColor.GREEN;
        return new NametagView(playerColor.toString(), "", visibility);
    }
}
