package dev.revere.alley.feature.queue.menu.extra;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.library.menu.Button;
import dev.revere.alley.library.menu.Menu;
import dev.revere.alley.feature.kit.KitCategory;
import dev.revere.alley.feature.kit.KitMenuSlots;
import dev.revere.alley.feature.queue.QueueService;
import dev.revere.alley.feature.queue.Queue;
import dev.revere.alley.feature.queue.QueueType;
import dev.revere.alley.feature.queue.menu.button.UnrankedButton;
import dev.revere.alley.feature.queue.menu.extra.button.QueueModeSwitcherButton;
import lombok.AllArgsConstructor;
import org.bukkit.entity.Player;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;

/**
 * @author Emmy
 * @project Alley
 * @since 01/05/2025
 */
@AllArgsConstructor
public class ExtraModesMenu extends Menu {
    private final QueueType queueType;

    @Override
    public String getTitle(Player player) {
        return "&6&l" + this.queueType.getMenuTitle();
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();

        buttons.put(4, new QueueModeSwitcherButton(this.queueType, KitCategory.NORMAL));

        java.util.List<Queue> queues = AlleyPlugin.getInstance().getService(QueueService.class).getQueues().stream()
                .filter(queue -> shouldAddQueue(queue, queueType) && queue.getKit().isEnabled())
                .toList();
        KitMenuSlots.assign(queues, Queue::getKit, "unranked", this.getSize())
                .forEach((slot, queue) -> buttons.put(slot, new UnrankedButton(queue)));

        this.addGlass(buttons, Material.BLACK_STAINED_GLASS_PANE);

        return buttons;
    }

    @Override
    public int getSize() {
        return 9 * 4;
    }

    private boolean shouldAddQueue(Queue queue, QueueType queueType) {
        if (queue.isRanked() || queue.getKit().getCategory() != KitCategory.EXTRA) {
            return false;
        }

        return (queueType == QueueType.DUOS) == queue.isDuos();
    }
}
