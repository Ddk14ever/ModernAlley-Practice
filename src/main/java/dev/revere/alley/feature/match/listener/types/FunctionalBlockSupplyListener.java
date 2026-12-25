package dev.revere.alley.feature.match.listener.types;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingUseFunctionalBlocks;
import dev.revere.alley.feature.match.MatchState;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingInventory;

/** Supplies virtual lapis and a non-removable smithing template in enabled matches. */
public final class FunctionalBlockSupplyListener implements Listener {
    private static final Material SMITHING_TEMPLATE = Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE;
    private final ProfileService profileService;

    public FunctionalBlockSupplyListener(ProfileService profileService) {
        this.profileService = profileService;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    private void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player) || !isEnabledMatch(player)) return;
        supply(event.getInventory());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    private void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !isEnabledMatch(player)) return;
        Inventory top = event.getView().getTopInventory();
        int rawSlot = event.getRawSlot();
        if (top.getType() == InventoryType.ENCHANTING && rawSlot == 1) {
            event.setCancelled(true);
            return;
        }
        if (top.getType() == InventoryType.SMITHING && rawSlot == 0) {
            event.setCancelled(true);
            return;
        }
        ItemStack clicked = event.getCurrentItem();
        boolean virtualSupply = clicked != null && (top.getType() == InventoryType.ENCHANTING
                && clicked.getType() == Material.LAPIS_LAZULI
                || top.getType() == InventoryType.SMITHING
                && clicked.getType() == SMITHING_TEMPLATE);
        if (event.isShiftClick() && virtualSupply) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    private void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !isEnabledMatch(player)) return;
        InventoryType type = event.getView().getTopInventory().getType();
        int reservedSlot = type == InventoryType.ENCHANTING ? 1 : type == InventoryType.SMITHING ? 0 : -1;
        if (reservedSlot >= 0 && event.getRawSlots().contains(reservedSlot)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onEnchant(EnchantItemEvent event) {
        if (isEnabledMatch(event.getEnchanter())) refillNextTick(event.getEnchanter(), InventoryType.ENCHANTING);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onSmith(SmithItemEvent event) {
        Player player = (Player) event.getWhoClicked();
        if (isEnabledMatch(player)) refillNextTick(player, InventoryType.SMITHING);
    }

    private void refillNextTick(Player player, InventoryType type) {
        Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
            if (!player.isOnline() || !isEnabledMatch(player)
                    || player.getOpenInventory().getTopInventory().getType() != type) return;
            supply(player.getOpenInventory().getTopInventory());
        });
    }

    private void supply(Inventory inventory) {
        if (inventory.getType() == InventoryType.ENCHANTING) {
            inventory.setItem(1, new org.bukkit.inventory.ItemStack(Material.LAPIS_LAZULI, 64));
        } else if (inventory instanceof SmithingInventory smithingInventory) {
            smithingInventory.setInputTemplate(new org.bukkit.inventory.ItemStack(SMITHING_TEMPLATE));
        }
    }

    private boolean isEnabledMatch(Player player) {
        Profile profile = this.profileService.getProfile(player.getUniqueId());
        if (profile == null) return false;
        if (profile.getState() == ProfileState.PLAYING && profile.getMatch() != null) {
            return profile.getMatch().getState() == MatchState.RUNNING
                    && profile.getMatch().getKit().isSettingEnabled(KitSettingUseFunctionalBlocks.class);
        }
        return profile.getState() == ProfileState.FFA && profile.getFfaMatch() != null
                && profile.getFfaMatch().getKit().isSettingEnabled(KitSettingUseFunctionalBlocks.class);
    }
}
