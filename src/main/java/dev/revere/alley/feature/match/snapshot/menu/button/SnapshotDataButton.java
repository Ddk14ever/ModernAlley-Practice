package dev.revere.alley.feature.match.snapshot.menu.button;

import dev.revere.alley.library.menu.Button;
import dev.revere.alley.common.item.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * @author Emmy
 * @project Alley
 * @since 27/06/2025
 */
public class SnapshotDataButton extends Button {
    private final String name;
    private final List<String> lore;
    private final ItemStack icon;
    private final int durability;
    private final int amount;

    public SnapshotDataButton(String name, List<String> lore, Material material, int durability, int amount) {
        this(name, lore, new ItemStack(material != null ? material : Material.STONE), durability, amount);
    }

    public SnapshotDataButton(String name, List<String> lore, ItemStack icon, int durability, int amount) {
        this.name = name;
        this.lore = lore;
        this.icon = icon;
        this.durability = durability;
        this.amount = amount;
    }

    @Override
    public ItemStack getButtonItem(Player player) {
        return new ItemBuilder(this.icon.clone())
                .name(this.name)
                .lore(this.lore)
                .durability(this.durability)
                .hideMeta()
                .amount(this.amount)
                .build();
    }
}
