package dev.revere.alley.feature.match.task.other;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.cooldown.Cooldown;
import dev.revere.alley.feature.cooldown.CooldownService;
import dev.revere.alley.feature.cooldown.CooldownType;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingPearlCooldownImpl;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Displays pearl cooldowns without changing the player's real experience. */
public class MatchPearlCooldownTask extends BukkitRunnable implements Listener {
    private final Set<UUID> cooldownOverlayPlayers = new HashSet<>();

    public MatchPearlCooldownTask() {
        Bukkit.getPluginManager().registerEvents(this, AlleyPlugin.getInstance());
    }

    @Override
    public void run() {
        CooldownService cooldownService = AlleyPlugin.getInstance().getService(CooldownService.class);
        ProfileService profileService = AlleyPlugin.getInstance().getService(ProfileService.class);
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateExperienceDisplay(player, profileService.getProfile(player.getUniqueId()), cooldownService);
        }
    }

    private void updateExperienceDisplay(Player player, Profile profile, CooldownService cooldownService) {
        Cooldown cooldown = cooldownService.getCooldown(player.getUniqueId(), CooldownType.ENDER_PEARL);
        if (!usesPearlCooldown(profile)) {
            if (cooldown != null) {
                cooldown.cancelCooldown();
                cooldownService.removeCooldown(player.getUniqueId(), CooldownType.ENDER_PEARL);
            }
            restoreRealExperience(player);
            return;
        }
        if (cooldown == null || !cooldown.isActive()) {
            if (cooldown != null) {
                cooldownService.removeCooldown(player.getUniqueId(), CooldownType.ENDER_PEARL);
            }
            restoreRealExperience(player);
            return;
        }
        // Read the actual open view each time: cancelled opens and transitions
        // between experience interfaces must never leave a stale display mode.
        if (isExperienceConsumer(player.getOpenInventory().getType())) {
            restoreRealExperience(player);
            return;
        }

        long remainingMillis = cooldown.remainingTimeMillis();
        if (remainingMillis == 0L) {
            restoreRealExperience(player);
            return;
        }
        float progress = cooldown.getDurationMillis() > 0L
                ? Math.max(0.0F, Math.min(1.0F, (float) remainingMillis / cooldown.getDurationMillis()))
                : 0.0F;
        int remainingSeconds = (int) Math.ceil(remainingMillis / 1_000.0D);
        // Only the client sees the countdown. Enchanting and anvil costs still
        // use the genuine level/experience stored on the server.
        player.sendExperienceChange(progress, remainingSeconds);
        this.cooldownOverlayPlayers.add(player.getUniqueId());
    }

    private boolean usesPearlCooldown(Profile profile) {
        if (profile == null) return false;
        if (profile.getState() == ProfileState.PLAYING) {
            return profile.getMatch() != null
                    && hasPearlCooldown(profile.getMatch().getKit().getSetting(KitSettingPearlCooldownImpl.class));
        }
        if (profile.getState() == ProfileState.FFA) {
            return profile.getFfaMatch() != null
                    && hasPearlCooldown(profile.getFfaMatch().getKit().getSetting(KitSettingPearlCooldownImpl.class));
        }
        return false;
    }

    private boolean hasPearlCooldown(KitSettingPearlCooldownImpl setting) {
        return setting != null && setting.getValue() > 0;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onInventoryOpen(InventoryOpenEvent event) {
        if (isExperienceConsumer(event.getInventory().getType()) && event.getPlayer() instanceof Player player) {
            restoreRealExperience(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onInventoryClose(InventoryCloseEvent event) {
        if (!isExperienceConsumer(event.getInventory().getType()) || !(event.getPlayer() instanceof Player player)) return;
        // Wait until Bukkit has closed the old view or opened its replacement.
        Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
            if (!player.isOnline()) return;
            updateExperienceDisplay(player,
                    AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(player.getUniqueId()),
                    AlleyPlugin.getInstance().getService(CooldownService.class));
        });
    }

    @EventHandler
    private void onQuit(PlayerQuitEvent event) {
        this.cooldownOverlayPlayers.remove(event.getPlayer().getUniqueId());
    }

    private boolean isExperienceConsumer(InventoryType type) {
        return type == InventoryType.ENCHANTING || type == InventoryType.ANVIL
                || type == InventoryType.GRINDSTONE || type == InventoryType.SMITHING;
    }

    private void restoreRealExperience(Player player) {
        if (this.cooldownOverlayPlayers.remove(player.getUniqueId())) {
            player.sendExperienceChange(player.getExp(), player.getLevel());
        }
    }
}
