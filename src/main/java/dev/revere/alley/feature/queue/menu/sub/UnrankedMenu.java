package dev.revere.alley.feature.queue.menu.sub;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.library.menu.Button;
import dev.revere.alley.library.menu.Menu;
import dev.revere.alley.library.menu.impl.BackButton;
import dev.revere.alley.feature.kit.KitCategory;
import dev.revere.alley.feature.kit.KitMenuSlots;
import dev.revere.alley.feature.queue.QueueService;
import dev.revere.alley.feature.queue.Queue;
import dev.revere.alley.feature.queue.QueueType;
import dev.revere.alley.feature.queue.menu.QueuesMenuDefault;
import dev.revere.alley.feature.queue.menu.button.UnrankedButton;
import dev.revere.alley.feature.queue.menu.extra.button.QueueModeSwitcherButton;
import org.bukkit.entity.Player;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;

/**
 * @author Emmy
 * @project Alley
 * @date 23/05/2024 - 10:28
 */
public class UnrankedMenu extends Menu {

    @Override
    public String getTitle(Player player) {
        return "&6&lUnranked Queue";
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();

        buttons.put(0, new BackButton(new QueuesMenuDefault()));

        java.util.List<Queue> queues = AlleyPlugin.getInstance().getService(QueueService.class).getQueues().stream()
                .filter(queue -> !queue.isRanked() && queue.getKit().isEnabled()
                        && queue.getKit().getCategory() == KitCategory.NORMAL)
                .toList();
        KitMenuSlots.assign(queues, Queue::getKit, "unranked", this.getSize())
                .forEach((slot, queue) -> buttons.put(slot, new UnrankedButton(queue)));

        buttons.put(40, new QueueModeSwitcherButton(QueueType.UNRANKED, KitCategory.EXTRA));

        this.addBorder(buttons, Material.BLACK_STAINED_GLASS_PANE, 5);

        return buttons;
    }

    @Override
    public int getSize() {
        return 9 * 5;
    }
}
