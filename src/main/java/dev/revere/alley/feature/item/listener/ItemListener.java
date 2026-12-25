package dev.revere.alley.feature.item.listener;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.core.locale.LocaleService;
import dev.revere.alley.core.locale.internal.impl.message.GlobalMessagesLocaleImpl;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.cooldown.Cooldown;
import dev.revere.alley.feature.cooldown.CooldownService;
import dev.revere.alley.feature.cooldown.CooldownType;
import dev.revere.alley.feature.item.ItemService;
import dev.revere.alley.feature.item.CustomItemType;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Optional;

/**
 * @author Emmy
 * 作者 Emmy
 * @project alley-practice
 * 项目 alley-practice
 * @since 18/07/2025
 * 自 18/07/2025
 */
public class ItemListener implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    private void onGoldenHeadPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        if (isGoldenHead(item)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(player.getUniqueId());
        if (profile == null || (profile.getState() != ProfileState.PLAYING
                && profile.getState() != ProfileState.FFA)
                || (profile.getMatch() == null && profile.getFfaMatch() == null)) {
            return;
        }

        ItemStack item = event.getItem();
        if (item == null || item.getType() == Material.AIR) {
            return;
        }

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        ItemService itemService = AlleyPlugin.getInstance().getService(ItemService.class);
        if (isGoldenHead(item)) {
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);

            if (this.isOnHeadCooldown(player)) return;
            itemService.performHeadConsume(player, item);
            // The consume service decrements exactly once. Write back to the hand
            // which generated the event, including the off-hand on modern kits.
            EquipmentSlot hand = event.getHand();
            if (hand != null) player.getInventory().setItem(hand, item);
            return;
        }

        if (itemService.getCustomItemType(item) == CustomItemType.SPECIAL_GOLDEN_APPLE) {
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            itemService.performSpecialGoldenAppleConsume(player, item);
        }
    }

    private boolean isGoldenHead(ItemStack item) {
        ItemService itemService = AlleyPlugin.getInstance().getService(ItemService.class);
        if (itemService.getCustomItemType(item) == CustomItemType.GOLDEN_HEAD) return true;
        ItemStack configured = itemService.getGoldenHead();
        return item != null && item.getType() == Material.PLAYER_HEAD
                && item.hasItemMeta() && configured.hasItemMeta()
                && item.getItemMeta().hasDisplayName() && configured.getItemMeta().hasDisplayName()
                && item.getItemMeta().getDisplayName().equals(configured.getItemMeta().getDisplayName());
    }

    /**
     * Checks if the player is on cooldown for consuming a golden head.
     * 检查玩家是否处于金头消耗的冷却状态。
     *
     * @param player The player to check the cooldown for.
     * 要检查冷却状态的玩家。
     * @return true if the player is on cooldown, false otherwise.
     * 如果玩家处于冷却状态则返回 true，否则返回 false。
     */
    private boolean isOnHeadCooldown(Player player) {
        CooldownService cooldownService = AlleyPlugin.getInstance().getService(CooldownService.class);
        LocaleService localeService = AlleyPlugin.getInstance().getService(LocaleService.class);

        CooldownType cooldownType = CooldownType.GOLDEN_HEAD_CONSUME;
        Optional<Cooldown> optionalCooldown = Optional.ofNullable(cooldownService.getCooldown(player.getUniqueId(), cooldownType));
        if (optionalCooldown.isPresent() && optionalCooldown.get().isActive()) {
            String remaining = String.format(java.util.Locale.US, "%.1fs",
                    optionalCooldown.get().remainingTimeMillis() / 1000.0D);
            player.sendMessage(localeService.getString(GlobalMessagesLocaleImpl.COOLDOWN_GOLDEN_HEAD_MUST_WAIT)
                    .replace("{time}", remaining));
            return true;
        }

        Cooldown cooldown = optionalCooldown.orElseGet(() -> {
            Cooldown newCooldown = new Cooldown(cooldownType, () -> {
            });
            cooldownService.addCooldown(player.getUniqueId(), cooldownType, newCooldown);
            return newCooldown;
        });

        cooldown.resetCooldown();
        return false;
    }
}
