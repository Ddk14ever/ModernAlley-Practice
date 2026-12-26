package dev.revere.alley.feature.layout.menu;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.library.menu.Button;
import dev.revere.alley.library.menu.Menu;
import dev.revere.alley.feature.kit.KitCategory;
import dev.revere.alley.feature.kit.KitMenuSlots;
import dev.revere.alley.feature.queue.QueueService;
import dev.revere.alley.feature.queue.Queue;
import dev.revere.alley.feature.layout.menu.button.LayoutButton;
import dev.revere.alley.feature.layout.menu.button.LayoutModeSwitcherButton;
import lombok.AllArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;

/**
 * Main menu for the layout editor, listing available kits.
 * 布局编辑器的主菜单，列出可用的套件。
 * @author Emmy
 * @project Alley
 * @since 02/05/2025
 */
@AllArgsConstructor
public class LayoutMenu extends Menu {
    private KitCategory kitCategory;

    @Override
    public String getTitle(Player player) {
        return "&6&lLayout Editor";
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();

        java.util.List<Queue> queues = AlleyPlugin.getInstance().getService(QueueService.class).getQueues().stream()
                .filter(queue -> !queue.isRanked() && !queue.isDuos()
                        && queue.getKit().getCategory() == this.kitCategory && queue.getKit().isEditable())
                .toList();
        KitMenuSlots.assign(queues, Queue::getKit, "editor", this.getSize())
                .forEach((slot, queue) -> buttons.put(slot, new LayoutButton(queue.getKit())));

        if (this.kitCategory == KitCategory.NORMAL) {
            buttons.put(40, new LayoutModeSwitcherButton(KitCategory.EXTRA));
        } else {
            buttons.put(4, new LayoutModeSwitcherButton(KitCategory.NORMAL));
        }

        this.addGlass(buttons, Material.BLACK_STAINED_GLASS_PANE);

        return buttons;
    }

    @Override
    public int getSize() {
        if (this.kitCategory == KitCategory.EXTRA) {
            return 9 * 4;
        }

        return 9 * 5;
    }
}
