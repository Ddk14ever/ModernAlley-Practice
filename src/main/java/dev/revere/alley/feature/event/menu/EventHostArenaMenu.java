package dev.revere.alley.feature.event.menu;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.item.ItemBuilder;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.feature.arena.Arena;
import dev.revere.alley.feature.arena.ArenaService;
import dev.revere.alley.feature.event.EventArenaSelection;
import dev.revere.alley.feature.event.EventMode;
import dev.revere.alley.feature.event.EventService;
import dev.revere.alley.feature.event.EventType;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.library.menu.Button;
import dev.revere.alley.library.menu.pagination.PaginatedMenu;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
public class EventHostArenaMenu extends PaginatedMenu {
    private final EventType type;
    private final EventMode mode;
    private final Kit kit;

    @Override
    public String getPrePaginatedTitle(Player player) {
        return "&6Select an Event Arena";
    }

    @Override
    public int getSize() {
        return 54;
    }

    @Override
    public int getMaxItemsPerPage() {
        return 28;
    }

    @Override
    public Map<Integer, Button> getGlobalButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();
        addGlassHeader(buttons, Material.BLACK_STAINED_GLASS_PANE);
        buttons.put(53, new Button() {
            @Override
            public ItemStack getButtonItem(Player viewer) {
                return new ItemBuilder(Material.ARROW).name("&e&lBack")
                        .lore(CC.MENU_BAR, "&7Return to event kit selection.", CC.MENU_BAR).build();
            }

            @Override
            public void clicked(Player viewer, ClickType clickType) {
                if (clickType != ClickType.LEFT) return;
                new EventHostKitMenu(type, mode).openMenu(viewer);
                this.playNeutral(viewer);
            }
        });
        return buttons;
    }

    @Override
    public Map<Integer, Button> getAllPagesButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();
        List<Arena> arenas = AlleyPlugin.getInstance().getService(ArenaService.class).getArenas().stream()
                .filter(arena -> EventArenaSelection.isInPool(this.type, this.kit, arena))
                .sorted(Comparator.comparing(Arena::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        int index = 0;
        for (Arena arena : arenas) {
            buttons.put(index++, new ArenaButton(arena));
        }
        if (arenas.isEmpty()) {
            buttons.put(0, new Button() {
                @Override
                public ItemStack getButtonItem(Player viewer) {
                    return new ItemBuilder(Material.BARRIER).name("&cNo Arenas Available")
                            .lore(CC.MENU_BAR, type == EventType.SKYWARS
                                    ? "&7No dedicated SkyWars arenas have been configured."
                                    : type == EventType.SUMO
                                    ? "&7No arenas are assigned to this Sumo Kit."
                                    : "&7No arenas have been configured.", CC.MENU_BAR).build();
                }
            });
        }
        return buttons;
    }

    private class ArenaButton extends Button {
        private final Arena arena;

        private ArenaButton(Arena arena) {
            this.arena = arena;
        }

        @Override
        public ItemStack getButtonItem(Player player) {
            String unavailable = EventArenaSelection.getUnavailableReason(type, kit, this.arena);
            String displayName = this.arena.getDisplayName();
            return new ItemBuilder(unavailable == null ? Material.MAP : Material.GRAY_DYE)
                    .name((unavailable == null ? "&6" : "&c")
                            + (displayName == null ? this.arena.getName() : displayName))
                    .lore(CC.MENU_BAR,
                            "&7Arena ID: &f" + this.arena.getName(),
                            "&7Event: &f" + type.getDisplayName(),
                            "&7Kit: &f" + kit.getDisplayName(),
                            "", unavailable == null ? "&aClick to host on this arena." : "&c" + unavailable,
                            CC.MENU_BAR).hideMeta().build();
        }

        @Override
        public void clicked(Player player, ClickType clickType) {
            if (clickType != ClickType.LEFT) return;
            EventService service = AlleyPlugin.getInstance().getService(EventService.class);
            if (service.hostEvent(player, type, mode, kit, this.arena) != null) {
                player.closeInventory();
                this.playSuccess(player);
            } else {
                this.playFail(player);
            }
        }
    }
}
