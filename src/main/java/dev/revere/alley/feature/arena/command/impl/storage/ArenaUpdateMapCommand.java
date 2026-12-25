package dev.revere.alley.feature.arena.command.impl.storage;

import dev.revere.alley.core.locale.internal.impl.message.GlobalMessagesLocaleImpl;
import dev.revere.alley.feature.arena.Arena;
import dev.revere.alley.feature.arena.ArenaService;
import dev.revere.alley.feature.arena.internal.types.StandAloneArena;
import dev.revere.alley.feature.arena.schematic.ArenaSchematicService;
import dev.revere.alley.library.command.BaseCommand;
import dev.revere.alley.library.command.CommandArgs;
import dev.revere.alley.library.command.annotation.CommandData;
import dev.revere.alley.library.command.annotation.CompleterData;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

public class ArenaUpdateMapCommand extends BaseCommand {
    @CompleterData(name = "arena.updatemap")
    public List<String> arenaUpdateMapCompleter(CommandArgs command) {
        List<String> completion = new ArrayList<>();
        if (command.getArgs().length == 1 && command.getSender().hasPermission(this.getAdminPermission())) {
            for (Arena arena : this.plugin.getService(ArenaService.class).getArenas()) {
                if (arena instanceof StandAloneArena standalone && !standalone.isTemporaryCopy()) {
                    completion.add(arena.getName());
                }
            }
        }
        return completion;
    }

    @CommandData(
            name = "arena.updatemap",
            isAdminOnly = true,
            inGameOnly = false,
            usage = "arena updatemap <arena>",
            description = "Update a standalone arena schematic from its original map."
    )
    @Override
    public void onCommand(CommandArgs command) {
        CommandSender sender = command.getSender();
        String[] args = command.getArgs();
        if (args.length != 1) {
            command.sendUsage();
            return;
        }

        Arena arena = this.plugin.getService(ArenaService.class).getArenaByName(args[0]);
        if (arena == null) {
            sender.sendMessage(this.getString(GlobalMessagesLocaleImpl.ARENA_NOT_FOUND)
                    .replace("{arena-name}", args[0]));
            return;
        }
        if (!(arena instanceof StandAloneArena standalone) || standalone.isTemporaryCopy()) {
            sender.sendMessage(this.getString(GlobalMessagesLocaleImpl.ARENA_MUST_BE_STANDALONE)
                    .replace("{arena-name}", arena.getName()));
            return;
        }

        boolean updated = this.plugin.getService(ArenaSchematicService.class).updateSchematic(arena);
        sender.sendMessage(this.getString(updated
                        ? GlobalMessagesLocaleImpl.ARENA_MAP_UPDATED
                        : GlobalMessagesLocaleImpl.ARENA_MAP_UPDATE_FAILED)
                .replace("{arena-name}", arena.getName()));
    }
}
