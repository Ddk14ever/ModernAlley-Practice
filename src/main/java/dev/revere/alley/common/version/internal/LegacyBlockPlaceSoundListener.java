package dev.revere.alley.common.version.internal;

import dev.revere.alley.common.version.ClientVersionService;
import org.bukkit.SoundCategory;
import org.bukkit.SoundGroup;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

/** Supplies the placement sound omitted for the placing 1.7 client. */
final class LegacyBlockPlaceSoundListener implements Listener {
    private final ClientVersionService versions;

    LegacyBlockPlaceSoundListener(ClientVersionService versions) {
        this.versions = versions;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!event.canBuild() || !versions.isLegacy17(player)) return;

        // ItemStack#useOn broadcasts this sound with the placer excluded.
        // Send only that player's missing copy through the normal Via mappings.
        SoundGroup sounds = event.getBlockPlaced().getBlockData().getSoundGroup();
        player.playSound(event.getBlockPlaced().getLocation().add(0.5D, 0.5D, 0.5D),
                sounds.getPlaceSound(), SoundCategory.BLOCKS,
                (sounds.getVolume() + 1.0F) / 2.0F, sounds.getPitch() * 0.8F);
    }
}
