package dev.revere.alley.feature.match.command.player;

import dev.revere.alley.core.locale.internal.impl.message.GlobalMessagesLocaleImpl;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.bot.BotService;
import dev.revere.alley.library.command.BaseCommand;
import dev.revere.alley.library.command.CommandArgs;
import dev.revere.alley.library.command.annotation.CommandData;
import org.bukkit.entity.Player;

/**
 * @author Remi
 * @project Alley
 * @date 5/26/2024
 */
public class LeaveMatchCommand extends BaseCommand {
    @CommandData(
            name = "leave",
            aliases = {"leavematch", "suicide"},
            usage = "leave",
            description = "Leave your current match."
    )
    @Override
    public void onCommand(CommandArgs command) {
        Player player = command.getPlayer();
        // Bot sessions own an AI task and native player outside Match itself.
        if (this.plugin.getService(BotService.class).leaveMatch(player)) return;
        ProfileService profileService = this.plugin.getService(ProfileService.class);
        Profile profile = profileService.getProfile(player.getUniqueId());

        if (profile == null || profile.getMatch() == null
                || (profile.getState() != ProfileState.PLAYING && profile.getState() != ProfileState.SPECTATING)
                || profile.getMatch().getFromAllGamePlayers(player) == null) {
            player.sendMessage(this.getString(GlobalMessagesLocaleImpl.ERROR_YOU_NOT_PLAYING_MATCH));
            return;
        }

        profile.getMatch().handleDisconnect(player);
    }
}
