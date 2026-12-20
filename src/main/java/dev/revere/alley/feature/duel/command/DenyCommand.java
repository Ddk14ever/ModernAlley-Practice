package dev.revere.alley.feature.duel.command;

import dev.revere.alley.core.locale.internal.impl.message.GlobalMessagesLocaleImpl;
import dev.revere.alley.feature.duel.DuelRequest;
import dev.revere.alley.feature.duel.DuelRequestService;
import dev.revere.alley.library.command.BaseCommand;
import dev.revere.alley.library.command.CommandArgs;
import dev.revere.alley.library.command.annotation.CommandData;
import org.bukkit.entity.Player;

public class DenyCommand extends BaseCommand {
    @CommandData(
            name = "deny",
            aliases = {"decline"},
            usage = "deny <player>",
            description = "Deny a duel request"
    )
    @Override
    public void onCommand(CommandArgs command) {
        Player player = command.getPlayer();
        String[] args = command.getArgs();
        if (args.length < 1) {
            command.sendUsage();
            return;
        }

        Player sender = player.getServer().getPlayer(args[0]);
        if (sender == null) {
            player.sendMessage(this.getString(GlobalMessagesLocaleImpl.ERROR_INVALID_PLAYER)
                    .replace("{input}", args[0]));
            return;
        }

        DuelRequestService service = this.plugin.getService(DuelRequestService.class);
        DuelRequest request = service.getOutgoingDuelRequest(sender, player);
        if (request == null || !request.getTarget().equals(player)) {
            player.sendMessage(this.getString(GlobalMessagesLocaleImpl.ERROR_DUEL_REQUESTS_INVALID_FROM_PLAYER));
            return;
        }
        service.denyPendingRequest(request);
    }
}
