package dev.revere.alley.feature.queue.menu.sub;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.library.menu.Button;
import dev.revere.alley.library.menu.Menu;
import dev.revere.alley.feature.queue.QueueService;
import dev.revere.alley.feature.queue.Queue;
import dev.revere.alley.feature.kit.KitCategory;
import dev.revere.alley.feature.kit.KitMenuSlots;
import dev.revere.alley.feature.queue.menu.button.RankedButton;
import org.bukkit.entity.Player;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;

/**
 * @author Emmy
 * @project Alley
 * @date 23/05/2024 - 01:28
 */
public class RankedMenu extends Menu {

    @Override
    public String getTitle(Player player) {
        return "&6&lSolo Ranked Queue";
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();

        java.util.List<Queue> queues = AlleyPlugin.getInstance().getService(QueueService.class).getQueues().stream()
                .filter(queue -> queue.isRanked() && queue.getKit().isEnabled()
                        && queue.getKit().getCategory() == KitCategory.NORMAL)
                .toList();
        KitMenuSlots.assign(queues, Queue::getKit, "ranked", this.getSize())
                .forEach((slot, queue) -> buttons.put(slot, new RankedButton(queue)));

        this.addBorder(buttons, Material.BLACK_STAINED_GLASS_PANE, 5);

        return buttons;
    }


    @Override
    public int getSize() {
        return 9 * 5;
    }
}
