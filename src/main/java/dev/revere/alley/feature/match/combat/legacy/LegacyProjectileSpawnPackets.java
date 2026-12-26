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
import dev.revere.alley.common.DebugSettings;
import dev.revere.alley.common.version.ClientVersionService;
import dev.revere.alley.feature.item.listener.GrapplingHookListener;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Egg;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.ThrownExpBottle;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Restores 1.8's spawn-then-velocity sequence for throwable projectiles and hooks. */
final class LegacyProjectileSpawnPackets extends PacketAdapter implements Listener {
    private final ClientVersionService versions;
    private final LegacyCombatService combat;
    private final Set<Integer> projectiles = ConcurrentHashMap.newKeySet();
    private final Set<Integer> legacyVelocityProjectiles = ConcurrentHashMap.newKeySet();
    private final ConcurrentMap<UUID, Set<Integer>> droppedPositionSyncs = new ConcurrentHashMap<>();

    LegacyProjectileSpawnPackets(LegacyCombatService combat) {
        super(AlleyPlugin.getInstance(), ListenerPriority.HIGHEST,
                PacketType.Play.Server.SPAWN_ENTITY,
                PacketType.Play.Server.ENTITY_POSITION_SYNC,
                PacketType.Play.Server.ENTITY_TELEPORT,
                PacketType.Play.Server.REL_ENTITY_MOVE,
                PacketType.Play.Server.REL_ENTITY_MOVE_LOOK,
                PacketType.Play.Server.ENTITY_VELOCITY);
        this.versions = AlleyPlugin.getInstance().getService(ClientVersionService.class);
        this.combat = combat;
    }

    void enable() {
        getPlugin().getServer().getPluginManager().registerEvents(this, getPlugin());
        ProtocolLibrary.getProtocolManager().addPacketListener(this);
    }

    void disable() {
        ProtocolLibrary.getProtocolManager().removePacketListener(this);
        HandlerList.unregisterAll(this);
        projectiles.clear();
        legacyVelocityProjectiles.clear();
        droppedPositionSyncs.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player player)) return;
        if (projectile instanceof FishHook || projectile instanceof EnderPearl
                || projectile instanceof Snowball || projectile instanceof Egg
                || projectile instanceof ThrownPotion || projectile instanceof ThrownExpBottle) {
            this.projectiles.add(projectile.getEntityId());
            if (this.combat.hasSwordBlockKB(player.getUniqueId())
                    && !projectile.hasMetadata(GrapplingHookListener.HOOK_METADATA)) {
                this.legacyVelocityProjectiles.add(projectile.getEntityId());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        this.projectiles.remove(event.getEntity().getEntityId());
        this.legacyVelocityProjectiles.remove(event.getEntity().getEntityId());
        for (Set<Integer> entityIds : this.droppedPositionSyncs.values()) {
            entityIds.remove(event.getEntity().getEntityId());
        }
    }

    @Override
    public void onPacketSending(PacketEvent event) {
        if (event.isCancelled()) return;
        PacketContainer packet = event.getPacket();
        Integer entityId = packet.getIntegers().readSafely(0);
        if (entityId == null || !this.projectiles.contains(entityId)) return;

        int protocol = versions.getProtocol(event.getPlayer());
        if (DebugSettings.isEnabled("debug.projectile-trace")) {
            getPlugin().getLogger().info("[ProjectileTrace] player=" + event.getPlayer().getName()
                    + " protocol=" + protocol + " entity=" + entityId
                    + " packet=" + event.getPacketType() + " data=" + packet.getHandle());
        }

        if (event.getPacketType() == PacketType.Play.Server.ENTITY_POSITION_SYNC
                && protocol > 0
                && protocol != ProtocolLibrary.getProtocolManager().getProtocolVersion(event.getPlayer())) {
            Set<Integer> dropped = this.droppedPositionSyncs.computeIfAbsent(
                    event.getPlayer().getUniqueId(), ignored -> ConcurrentHashMap.newKeySet());
            if (dropped.add(entityId)) {
                if (DebugSettings.isEnabled("debug.projectile-trace")) {
                    getPlugin().getLogger().info("[ProjectileTrace] SKIPPED first ENTITY_POSITION_SYNC player="
                            + event.getPlayer().getName() + " protocol=" + protocol + " entity=" + entityId);
                }
                event.setCancelled(true);
                return;
            }
        }

        if (event.getPacketType() != PacketType.Play.Server.SPAWN_ENTITY
                || !this.legacyVelocityProjectiles.contains(entityId)
                || protocol != ClientVersionService.PROTOCOL_1_7_2
                && protocol != ClientVersionService.PROTOCOL_1_7_10 && protocol != 47) return;

        // Launch events run before the entity enters the tracker. Keep the
        // spawn packet intact and resend its encoded motion for legacy clients
        // that do not reliably apply velocity from the object spawn packet.
        Vector motion = packet.getVectors().readSafely(0);
        if (motion == null) return;

        PacketContainer velocity = new PacketContainer(PacketType.Play.Server.ENTITY_VELOCITY);
        velocity.getIntegers().write(0, entityId);
        velocity.getVectors().write(0, motion.clone());

        // Old clients do not consistently apply motion embedded in object spawn
        // packets. Native 1.8 sends the corrected velocity separately as well.
        // ProtocolLib shares the enclosing bundle's network marker with this
        // event: schedule after the spawn/bundle write, without a Bukkit tick
        // delay or a velocity arriving before the client has created the projectile.
        event.schedule(ScheduledPacket.fromFiltered(velocity, event.getPlayer()));
    }
}
