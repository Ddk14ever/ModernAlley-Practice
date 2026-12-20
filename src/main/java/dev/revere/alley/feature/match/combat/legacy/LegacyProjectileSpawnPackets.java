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
import java.util.concurrent.ConcurrentHashMap;

/** Restores 1.8's spawn-then-velocity sequence for throwable projectiles and hooks. */
final class LegacyProjectileSpawnPackets extends PacketAdapter implements Listener {
    private final ClientVersionService versions;
    private final LegacyCombatService combat;
    private final Set<Integer> projectiles = ConcurrentHashMap.newKeySet();

    LegacyProjectileSpawnPackets(LegacyCombatService combat) {
        super(AlleyPlugin.getInstance(), ListenerPriority.HIGHEST, PacketType.Play.Server.SPAWN_ENTITY);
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
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player player)
                || !this.combat.hasSwordBlockKB(player.getUniqueId())
                || projectile.hasMetadata(GrapplingHookListener.HOOK_METADATA)) return;
        if (projectile instanceof FishHook || projectile instanceof EnderPearl
                || projectile instanceof Snowball || projectile instanceof Egg
                || projectile instanceof ThrownPotion || projectile instanceof ThrownExpBottle) {
            this.projectiles.add(projectile.getEntityId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        this.projectiles.remove(event.getEntity().getEntityId());
    }

    @Override
    public void onPacketSending(PacketEvent event) {
        if (event.isCancelled()) return;
        PacketContainer spawn = event.getPacket();
        Integer entityId = spawn.getIntegers().readSafely(0);
        if (entityId == null || !this.projectiles.contains(entityId)) return;

        int protocol = versions.getProtocol(event.getPlayer());
        if (protocol != ClientVersionService.PROTOCOL_1_7_2
                && protocol != ClientVersionService.PROTOCOL_1_7_10 && protocol != 47) return;

        // Launch events run before the entity enters the tracker. Keep the
        // spawn packet intact and resend its encoded motion for legacy clients
        // that do not reliably apply velocity from the object spawn packet.
        Vector motion = spawn.getVectors().readSafely(0);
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
