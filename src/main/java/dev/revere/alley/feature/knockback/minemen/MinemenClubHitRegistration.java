package dev.revere.alley.feature.knockback.minemen;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerOptions;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.WrappedEnumEntityUseAction;
import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.DebugSettings;
import dev.revere.alley.feature.knockback.KnockbackManager;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/** Player-target attack packets use Club's acceptance before modern range checks. */
public final class MinemenClubHitRegistration implements Listener {
    private final KnockbackManager manager;
    private final Map<UUID, MinemenClubPositionHistory> history = new HashMap<>();
    // Only this snapshot and the epoch are read by the defensive async fallback.
    private final Map<UUID, Player> active = new ConcurrentHashMap<>();
    private final AtomicLong epoch = new AtomicLong();
    private final Map<UUID, AttackSnapshot> activeSnapshots = new HashMap<>();
    private final Logger logger = AlleyPlugin.getInstance().getLogger();
    private final PacketAdapter packets;
    private final PacketAdapter particlePackets;

    public MinemenClubHitRegistration(KnockbackManager manager) {
        this.manager = manager;
        this.packets = new PacketAdapter(AlleyPlugin.getInstance(), ListenerPriority.HIGHEST,
                List.of(PacketType.Play.Client.USE_ENTITY), ListenerOptions.SYNC) {
            @Override
            public void onPacketReceiving(PacketEvent event) {
                receiveAttack(event);
            }
        };
        this.particlePackets = new PacketAdapter(AlleyPlugin.getInstance(), ListenerPriority.MONITOR,
                List.of(PacketType.Play.Server.WORLD_PARTICLES)) {
            @Override
            public void onPacketSending(PacketEvent event) {
                if (!DebugSettings.isEnabled("debug.minemenclub-hit-registration")) return;
                if (!manager.isMinemenClubKnockback(event.getPlayer())) return;
                String particle = particleName(event.getPacket());
                if (particle == null) return;
                String lower = particle.toLowerCase(java.util.Locale.ROOT);
                if (lower.contains("crit") || lower.contains("hit") || lower.contains("sweep")
                        || lower.contains("damage")) {
                    Double x = event.getPacket().getDoubles().readSafely(0);
                    Double y = event.getPacket().getDoubles().readSafely(1);
                    Double z = event.getPacket().getDoubles().readSafely(2);
                    logger.info("[MinemenClubDebug][particle] viewer=" + event.getPlayer().getName()
                            + " particle=" + particle + " position="
                            + (x == null || y == null || z == null ? "unknown"
                            : String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f", x, y, z))
                            + " tick=" + Bukkit.getCurrentTick());
                }
            }
        };
    }

    public void enable() {
        ProtocolLibrary.getProtocolManager().addPacketListener(packets);
        ProtocolLibrary.getProtocolManager().addPacketListener(particlePackets);
    }

    public void disable() {
        ProtocolLibrary.getProtocolManager().removePacketListener(packets);
        ProtocolLibrary.getProtocolManager().removePacketListener(particlePackets);
        clear();
        active.clear();
    }

    public void refreshPlayer(Player player) {
        if (manager.isMinemenClubKnockback(player) && manager.getAppliedProfile(player) != null) {
            active.put(player.getUniqueId(), player);
        } else {
            active.remove(player.getUniqueId());
        }
    }

    private void receiveAttack(PacketEvent event) {
        if (event.isCancelled() || !isAttack(event.getPacket())) return;
        Player attacker = event.getPlayer();
        if (active.get(attacker.getUniqueId()) != attacker) return;
        Integer entityId = event.getPacket().getIntegers().readSafely(0);
        if (entityId == null) return;

        if (!Bukkit.isPrimaryThread()) {
            // SYNC normally already guarantees the primary thread. Never read
            // worlds/entities on a network thread if another injector violates it.
            long queuedEpoch = epoch.get();
            PacketContainer original = event.getPacket().deepClone();
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
                if (queuedEpoch != epoch.get() || !attacker.isOnline()
                        || active.get(attacker.getUniqueId()) != attacker) return;
                Entity target = ProtocolLibrary.getProtocolManager()
                        .getEntityFromID(attacker.getWorld(), entityId);
                if (target instanceof Player victim) {
                    if (!beginAttack(attacker, victim)) {
                        finishAttack(attacker);
                        return;
                    }
                    try {
                        manager.attack(attacker, victim);
                    } finally {
                        finishAttack(attacker);
                    }
                } else {
                    // Keep the native behaviour for non-player targets; filters
                    // are disabled so the fallback cannot intercept itself.
                    ProtocolLibrary.getProtocolManager().receiveClientPacket(attacker, original, false);
                }
            });
            return;
        }

        Entity target = ProtocolLibrary.getProtocolManager().getEntityFromID(attacker.getWorld(), entityId);
        if (!(target instanceof Player victim)) return;
        // Cancel even rejected player attacks: otherwise the modern path could
        // accept them, or execute an accepted attack a second time.
        event.setCancelled(true);
        if (!beginAttack(attacker, victim)) {
            finishAttack(attacker);
            return;
        }
        try {
            manager.attack(attacker, victim);
        } finally {
            finishAttack(attacker);
        }
    }

    private boolean isAttack(PacketContainer packet) {
        WrappedEnumEntityUseAction action = packet.getEnumEntityUseActions().readSafely(0);
        return action != null ? action.getAction() == EnumWrappers.EntityUseAction.ATTACK
                : packet.getEntityUseActions().readSafely(0) == EnumWrappers.EntityUseAction.ATTACK;
    }

    public boolean canAttack(Player attacker, Player victim) {
        AttackSnapshot active = activeSnapshots.get(attacker.getUniqueId());
        if (active != null && active.tick() == Bukkit.getCurrentTick()
                && active.victim().equals(victim.getUniqueId())) {
            return active.accepted();
        }
        Decision decision = evaluate(attacker, victim);
        logDecision(attacker, victim, decision);
        return decision.accepted();
    }

    public boolean hasActiveAttack(Player attacker, Player victim) {
        AttackSnapshot snapshot = activeSnapshots.get(attacker.getUniqueId());
        return snapshot != null && snapshot.tick() == Bukkit.getCurrentTick()
                && snapshot.victim().equals(victim.getUniqueId());
    }

    /** Captures the target once for a packet attack and shares it with PreAttack and NMS. */
    public boolean beginAttack(Player attacker, Player victim) {
        Decision decision = evaluate(attacker, victim);
        AttackSnapshot snapshot = new AttackSnapshot(victim.getUniqueId(), decision.target(),
                decision.accepted(), decision.reason(), Bukkit.getCurrentTick());
        activeSnapshots.put(attacker.getUniqueId(), snapshot);
        logDecision(attacker, victim, decision);
        return decision.accepted();
    }

    public void finishAttack(Player attacker) {
        activeSnapshots.remove(attacker.getUniqueId());
    }

    private Decision evaluate(Player attacker, Player victim) {
        if (attacker.equals(victim) || attacker.getWorld() != victim.getWorld()
                || attacker.isDead() || victim.isDead() || !attacker.isValid() || !victim.isValid()
                || attacker.isSleeping() || attacker.getGameMode() == GameMode.SPECTATOR
                || victim.getGameMode() == GameMode.SPECTATOR || !attacker.canSee(victim)) {
            return new Decision(false, victim.getLocation().clone(), "basic_state_or_visibility");
        }
        Location target = victim.getLocation();
        // Club excludes custom (Bot) connections on either side from rewinding.
        if (!manager.getPlayerData(attacker).isServerControlled()
                && !manager.getPlayerData(victim).isServerControlled()) {
            MinemenClubPositionHistory positions = history.get(victim.getUniqueId());
            if (positions != null) target = positions.rewind(target, attacker.getPing(), System.currentTimeMillis());
        }
        boolean visible = hasLineOfSight(attacker.getEyeLocation(), target, victim.getEyeHeight());
        double distanceSquared = attacker.getLocation().distanceSquared(target);
        boolean accepted = acceptsDistance(distanceSquared, visible);
        return new Decision(accepted, target, accepted
                ? "accepted" : (!visible ? "line_of_sight" : "distance"), distanceSquared, visible);
    }

    private void logDecision(Player attacker, Player victim, Decision decision) {
        if (!DebugSettings.isEnabled("debug.minemenclub-hit-registration")) return;
        logger.info("[MinemenClubDebug][hit] attacker=" + attacker.getName()
                + " victim=" + victim.getName() + " accepted=" + decision.accepted()
                + " reason=" + decision.reason() + " distanceSq=" + decision.distanceSquared()
                + " visible=" + decision.visible() + " target=" + format(decision.target())
                + " attackerPos=" + format(attacker.getLocation()) + " ping=" + attacker.getPing()
                + " tick=" + Bukkit.getCurrentTick());
    }

    private String particleName(PacketContainer packet) {
        try {
            if (packet.getNewParticles().size() > 0) {
                Object value = packet.getNewParticles().readSafely(0);
                return value == null ? null : value.toString();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (packet.getParticles().size() > 0) {
                Object value = packet.getParticles().readSafely(0);
                return value == null ? null : value.toString();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String format(Location location) {
        return location.getWorld().getName() + ":"
                + String.format(java.util.Locale.ROOT, "%.3f,%.3f,%.3f",
                location.getX(), location.getY(), location.getZ());
    }

    static boolean acceptsDistance(double squaredDistance, boolean visible) {
        return Double.isFinite(squaredDistance) && squaredDistance >= 0.0D
                && squaredDistance <= (visible ? 36.0D : 12.75D);
    }

    static boolean hasLineOfSight(Location eye, Location feet, double targetEyeHeight) {
        double part = targetEyeHeight / 3.0D;
        for (int height = 3; height >= 1; height--) {
            Vector ray = feet.clone().add(0.0D, part * height, 0.0D).toVector().subtract(eye.toVector());
            double distance = ray.length();
            if (distance <= 1.0E-6D || eye.getWorld().rayTraceBlocks(eye, ray.multiply(1.0D / distance),
                    distance, FluidCollisionMode.NEVER, false) == null) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (manager.isMinemenClubKnockback(event.getPlayer())) {
            history.computeIfAbsent(event.getPlayer().getUniqueId(), ignored -> new MinemenClubPositionHistory())
                    .record(event.getTo(), System.currentTimeMillis());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        manager.clearMinemenClubCombatState(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        manager.clearMinemenClubCombatState(event.getPlayer().getUniqueId());
    }

    public void clearPlayer(UUID player) {
        epoch.incrementAndGet();
        history.remove(player);
        activeSnapshots.remove(player);
    }

    public void removePlayer(UUID player) {
        clearPlayer(player);
        active.remove(player);
    }

    public void clear() {
        epoch.incrementAndGet();
        history.clear();
        activeSnapshots.clear();
    }

    private record Decision(boolean accepted, Location target, String reason,
                            double distanceSquared, boolean visible) {
        private Decision(boolean accepted, Location target, String reason) {
            this(accepted, target, reason, Double.NaN, false);
        }
    }

    private record AttackSnapshot(UUID victim, Location target, boolean accepted,
                                  String reason, long tick) {
    }
}
