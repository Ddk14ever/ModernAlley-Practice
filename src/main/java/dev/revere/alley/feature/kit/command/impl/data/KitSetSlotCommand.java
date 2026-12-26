package dev.revere.alley.feature.kit.command.impl.data;

import dev.revere.alley.common.text.CC;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.kit.KitCategory;
import dev.revere.alley.feature.kit.KitMenuSlots;
import dev.revere.alley.feature.kit.KitService;
import dev.revere.alley.library.command.BaseCommand;
import dev.revere.alley.library.command.CommandArgs;
import dev.revere.alley.library.command.annotation.CommandData;
import org.bukkit.command.CommandSender;

import java.util.Locale;

public class KitSetSlotCommand extends BaseCommand {
    @CommandData(
            name = "kit.setslot",
            isAdminOnly = true,
            inGameOnly = false,
            usage = "kit setslot <kitName> <duel|unranked|ranked|editor> <slot|-1>",
            description = "Set a kit's position in a selection menu."
    )
    @Override
    public void onCommand(CommandArgs command) {
        CommandSender sender = command.getSender();
        String[] args = command.getArgs();
        if (args.length < 3) {
            command.sendUsage();
            return;
        }

        KitService kitService = this.plugin.getService(KitService.class);
        Kit kit = kitService.getKit(args[0]);
        if (kit == null) {
            sender.sendMessage(CC.translate("&cKit &f" + args[0] + " &cwas not found."));
            return;
        }

        String menu = args[1].toLowerCase(Locale.ROOT);
        if (!menu.equals("duel") && !menu.equals("unranked") && !menu.equals("ranked") && !menu.equals("editor")) {
            sender.sendMessage(CC.translate("&cMenu must be duel, unranked, ranked, or editor."));
            return;
        }

        int slot;
        try {
            slot = Integer.parseInt(args[2]);
        } catch (NumberFormatException exception) {
            sender.sendMessage(CC.translate("&cSlot must be a number. Use -1 for automatic placement."));
            return;
        }

        int menuSize = switch (menu) {
            case "duel" -> 54;
            case "ranked" -> 45;
            case "unranked" -> kit.getCategory() == KitCategory.EXTRA ? 36 : 45;
            case "editor" -> kit.getCategory() == KitCategory.EXTRA ? 36 : 45;
            default -> throw new IllegalStateException("Unexpected menu: " + menu);
        };
        if (slot != -1 && !KitMenuSlots.isContentSlot(slot, menuSize)) {
            sender.sendMessage(CC.translate("&cSlot must be an available content slot for the " + menu
                    + " menu, or -1 for automatic placement."));
            return;
        }

        kit.setMenuSlot(menu, slot);
        kitService.saveKit(kit);
        sender.sendMessage(CC.translate("&aSet &6" + kit.getName() + "&a's " + menu
                + " menu slot to &6" + (slot == -1 ? "automatic" : slot) + "&a."));
    }
}
