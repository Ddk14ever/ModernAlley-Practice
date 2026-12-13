package dev.revere.alley.feature.match.combat.legacy;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.events.ScheduledPacket;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.version.ClientVersionService;
import dev.revere.alley.feature.item.listener.GrapplingHookListener;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Restores 1.8's separate initial hook velocity packet for 1.7/1.8 viewers. */
final class LegacyFishingHookPackets extends PacketAdapter implements Listener {
    private final LegacyCombatService svc;
    private final ClientVersionService versions;
    private final Set<Integer> legacyHooks = ConcurrentHashMap.newKeySet();

    LegacyFishingHookPackets(LegacyCombatService svc) {
        super(AlleyPlugin.getInstance(), ListenerPriority.MONITOR, PacketType.Play.Server.SPAWN_ENTITY);
        this.svc = svc;
        this.versions = AlleyPlugin.getInstance().getService(ClientVersionService.class);
    }

    void enable() {
        getPlugin().getServer().getPluginManager().registerEvents(this, getPlugin());
        ProtocolLibrary.getProtocolManager().addPacketListener(this);
    }

    void disable() {
        ProtocolLibrary.getProtocolManager().removePacketListener(this);
        HandlerList.unregisterAll(this);
        legacyHooks.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof FishHook hook
                && !hook.hasMetadata(GrapplingHookListener.HOOK_METADATA)
                && hook.getShooter() instanceof Player player
                && svc.hasSwordBlockKB(player.getUniqueId())) {
            legacyHooks.add(hook.getEntityId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        if (event.getEntity() instanceof FishHook) {
            legacyHooks.remove(event.getEntity().getEntityId());
        }
    }

    @Override
    public void onPacketSending(PacketEvent event) {
        if (event.isCancelled()) return;
        PacketContainer spawn = event.getPacket();
        Integer entityId = spawn.getIntegers().readSafely(0);
        if (entityId == null || !legacyHooks.contains(entityId)) return;

        int protocol = versions.getProtocol(event.getPlayer());
        if (protocol != ClientVersionService.PROTOCOL_1_7_2
                && protocol != ClientVersionService.PROTOCOL_1_7_10 && protocol != 47) return;

        // Read the spawn snapshot, never a later tick's Bukkit entity velocity.
        Vector motion = spawn.getVectors().readSafely(0);
        if (motion == null) return;
        PacketContainer velocity = new PacketContainer(PacketType.Play.Server.ENTITY_VELOCITY);
        velocity.getIntegers().write(0, entityId);
        velocity.getVectors().write(0, motion);

        // 1.7/1.8 consumes spawn data as the angler ID and ignores its motion.
        // ViaRewind preserves that ID, so it does not extract a velocity packet.
        // ProtocolLib shares the enclosing bundle's network marker with this
        // event: schedule after the spawn/bundle write, without a Bukkit tick
        // delay or a velocity arriving before the client has created the hook.
        event.schedule(ScheduledPacket.fromFiltered(velocity, event.getPlayer()));
    }
}
