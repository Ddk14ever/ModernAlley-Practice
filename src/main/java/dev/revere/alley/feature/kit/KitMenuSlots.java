package dev.revere.alley.feature.kit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Assigns configured kit menu slots and fills remaining entries in their current order. */
public final class KitMenuSlots {
    private KitMenuSlots() {
    }

    public static <T> Map<Integer, T> assign(List<T> entries, Function<T, Kit> kitFunction,
                                              String menu, int menuSize) {
        Map<Integer, T> assigned = new HashMap<>();
        boolean[] placed = new boolean[entries.size()];

        for (int index = 0; index < entries.size(); index++) {
            int slot = kitFunction.apply(entries.get(index)).getMenuSlot(menu);
            if (isContentSlot(slot, menuSize) && !assigned.containsKey(slot)) {
                assigned.put(slot, entries.get(index));
                placed[index] = true;
            }
        }

        int nextSlot = 10;
        for (int index = 0; index < entries.size(); index++) {
            if (placed[index]) continue;
            while (nextSlot < menuSize && (!isContentSlot(nextSlot, menuSize) || assigned.containsKey(nextSlot))) {
                nextSlot++;
            }
            if (nextSlot >= menuSize) break;
            assigned.put(nextSlot++, entries.get(index));
        }
        return assigned;
    }

    public static boolean isContentSlot(int slot, int menuSize) {
        int row = slot / 9;
        int column = slot % 9;
        return slot >= 0 && slot < menuSize && row > 0 && row < menuSize / 9 - 1
                && column > 0 && column < 8;
    }
}
