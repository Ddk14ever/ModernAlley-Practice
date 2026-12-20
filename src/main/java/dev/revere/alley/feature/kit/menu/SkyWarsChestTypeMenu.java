package dev.revere.alley.feature.kit.menu;

import dev.revere.alley.common.item.ItemBuilder;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.feature.event.skywars.SkyWarsChestType;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.library.menu.Button;
import dev.revere.alley.library.menu.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Chooses which chest's loot source to edit before selecting a resource kit. */
public class SkyWarsChestTypeMenu extends Menu {
    private final Kit kit;

    public SkyWarsChestTypeMenu(Kit kit) {
        this.kit = kit;
    }

    @Override
    public String getTitle(Player player) {
        return "&b&lSkyWars Chest Type";
    }

    @Override
    public int getSize() {
        return 27;
    }

    @Override
    public Map<Integer, Button> getButtons(Player player) {
        Map<Integer, Button> buttons = new HashMap<>();
        buttons.put(11, new ChestTypeButton(SkyWarsChestType.NORMAL));
        buttons.put(15, new ChestTypeButton(SkyWarsChestType.PREMIUM));
        buttons.put(22, new Button() {
            @Override
            public ItemStack getButtonItem(Player viewer) {
                return new ItemBuilder(Material.ARROW).name("&e&lBack")
                        .lore(CC.MENU_BAR, "&7Return to the kit editor.", CC.MENU_BAR).build();
            }

            @Override
            public void clicked(Player viewer, ClickType clickType) {
                if (clickType != ClickType.LEFT) return;
                new KitEditMenu(kit).openMenu(viewer);
                this.playNeutral(viewer);
            }
        });
        addGlass(buttons, Material.BLACK_STAINED_GLASS_PANE);
        return buttons;
    }

    private class ChestTypeButton extends Button {
        private final SkyWarsChestType type;

        private ChestTypeButton(SkyWarsChestType type) {
            this.type = type;
        }

        @Override
        public ItemStack getButtonItem(Player player) {
            String selected = this.type.getResourceKitName(kit);
            return new ItemBuilder(this.type.getMaterial())
                    .name("&b&l" + this.type.getDisplayName())
                    .lore(CC.MENU_BAR,
                            "&7Arena block: &f" + this.type.getMaterial().name(),
                            "&7Resource Kit: &f" + (selected == null || selected.isEmpty() ? "Not Set" : selected),
                            "", "&eClick &7to select this chest's resource Kit.", CC.MENU_BAR)
                    .hideMeta().build();
        }

        @Override
        public void clicked(Player player, ClickType clickType) {
            if (clickType != ClickType.LEFT) return;
            new SkyWarsResourceKitSelectionMenu(kit, this.type).openMenu(player);
            this.playNeutral(player);
        }
    }
}
