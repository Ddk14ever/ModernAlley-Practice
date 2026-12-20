package dev.revere.alley.feature.match.rating;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.version.ClientVersionService;
import dev.revere.alley.core.config.ConfigService;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.knockback.KnockbackManager;
import dev.revere.alley.feature.knockback.KnockbackProfile;
import dev.revere.alley.feature.knockback.packet.MisplaceHandler;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.MatchState;
import dev.revere.alley.feature.match.combat.legacy.LegacyHitboxes;
import dev.revere.alley.feature.match.model.MatchGamePlayerData;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.entity.EntityKnockbackEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Collects rating inputs without changing combat acceptance, damage or movement. */
public final class MatchRatingListener implements Listener {
    // 1.21.2 added on-foot jump input. Older clients only report their movement.
    private static final int JUMP_INPUT_PROTOCOL = 768;
    private final ProfileService profiles;
    private final KnockbackManager knockback;
    private final ConfigService config;
    private final ClientVersionService versions;
    private final Set<UUID> digging = new HashSet<>();
    private final Map<UUID, Integer> blockClickTicks = new HashMap<>();
    private final Map<UUID, Integer> externalLift = new HashMap<>();

    public MatchRatingListener(AlleyPlugin plugin) {
        this.profiles = plugin.getService(ProfileService.class);
        this.knockback = plugin.getService(KnockbackManager.class);
        this.config = plugin.getService(ConfigService.class);
        this.versions = plugin.getService(ClientVersionService.class);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        Player player = event.getPlayer();
        Match match = this.getMatch(player);
        if (match == null || this.externalLift.containsKey(player.getUniqueId())
                || player.isFlying() || player.isGliding() || player.isInsideVehicle()
                || player.isInWater() || player.isClimbing()) return;
        if (this.versions.getProtocol(player) >= JUMP_INPUT_PROTOCOL
                && !player.getCurrentInput().isJump()) return;
        match.getGamePlayer(player).getData().recordJump(System.nanoTime());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        this.trackExternalLift(event.getPlayer(), event.getVelocity().getY());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackEvent event) {
        if (event.getEntity() instanceof Player player) {
            this.trackExternalLift(player, event.getFinalKnockback().getY());
        }
    }

    private void trackExternalLift(Player player, double verticalVelocity) {
        if (verticalVelocity <= 0.0D || this.getMatch(player) == null) return;
        // Retain the marker until landing, including the client's velocity delivery delay.
        this.externalLift.put(player.getUniqueId(), Bukkit.getCurrentTick()
                + 2 + (int) Math.ceil(Math.max(0, player.getPing()) / 50.0D));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        Integer earliestLandingTick = this.externalLift.get(player.getUniqueId());
        if (earliestLandingTick == null) return;
        if (this.getMatch(player) == null || Bukkit.getCurrentTick() >= earliestLandingTick
                && player.isOnGround() && event.getTo().getY() <= event.getFrom().getY()) {
            this.externalLift.remove(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        Player player = event.getPlayer();
        Match match = this.getMatch(player);
        if (match == null) return;
        // Aiming is independent of whether cooldowns or hurt resistance accept this attack.
        MatchGamePlayerData data = match.getGamePlayer(player).getData();
        data.expectAimSwing(System.nanoTime());
        if (!(event.getAttacked() instanceof Player target) || match.getGamePlayer(target) == null
                || match.getParticipant(player) == match.getParticipant(target)) return;
        this.digging.remove(player.getUniqueId());
        this.blockClickTicks.remove(player.getUniqueId());
        this.sampleAim(player, match);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        Match match = this.getMatch(player);
        if (match == null) return;
        if (match.getGamePlayer(player).getData().consumeAimSwing(System.nanoTime())) return;
        this.sampleAim(player, match);
    }

    private void sampleAim(Player player, Match match) {
        Integer blockTick = this.blockClickTicks.get(player.getUniqueId());
        if (this.digging.contains(player.getUniqueId())
                || blockTick != null && Bukkit.getCurrentTick() - blockTick <= 1) return;
        Location eye = player.getEyeLocation();
        Vector origin = eye.toVector();
        KnockbackProfile profile = this.knockback.getAppliedProfile(player);
        double range = player.getAttribute(Attribute.ENTITY_INTERACTION_RANGE) == null ? 3.0D
                : player.getAttribute(Attribute.ENTITY_INTERACTION_RANGE).getValue();
        if (profile != null) range = Math.min(range, profile.getEntityInteractionRange());
        if (!Double.isFinite(range) || range <= 0.0D) return;
        boolean hasTarget = false;
        boolean onTarget = false;
        for (var participant : match.getParticipants()) {
            if (participant == match.getParticipant(player)) continue;
            for (MatchGamePlayer targetData : participant.getAllPlayers()) {
                Player target = targetData.getTeamPlayer();
                if (target == null || targetData.isDead() || targetData.isDisconnected()
                        || target.isDead() || !target.isValid() || target.getGameMode() == GameMode.SPECTATOR
                        || target.getWorld() != player.getWorld() || !player.canSee(target)) continue;
                BoundingBox box = this.getTargetBox(player, target, match, profile);
                Vector closest = new Vector(
                        Math.max(box.getMinX(), Math.min(box.getMaxX(), origin.getX())),
                        Math.max(box.getMinY(), Math.min(box.getMaxY(), origin.getY())),
                        Math.max(box.getMinZ(), Math.min(box.getMaxZ(), origin.getZ())));
                if (closest.distanceSquared(origin) > range * range || !player.hasLineOfSight(target)) continue;
                hasTarget = true;
                RayTraceResult hit = box.rayTrace(origin, eye.getDirection(), range);
                if (hit == null) continue;
                double distance = hit.getHitPosition().distance(origin);
                RayTraceResult block = player.getWorld().rayTraceBlocks(eye, eye.getDirection(), distance,
                        FluidCollisionMode.NEVER, true);
                if (block == null) {
                    onTarget = true;
                    break;
                }
            }
            if (onTarget) break;
        }
        if (!hasTarget) return;
        match.getGamePlayer(player).getData().recordAimAttempt(onTarget);
    }

    private BoundingBox getTargetBox(Player player, Player target, Match match, KnockbackProfile profile) {
        BoundingBox box = target.getBoundingBox().clone();
        if (this.knockback.usesLegacyCombat(match.getKit())) {
            box = LegacyHitboxes.meleeTarget(target);
        } else if (profile != null && (profile.getHitboxLength() > 0.6D || profile.getHitboxHeight() > 1.8D
                || profile.isPacketMisplaceEnabled() && profile.isPacketMisplaceHitCompensation())) {
            Location feet = target.getLocation();
            double halfWidth = profile.getHitboxLength() / 2.0D;
            double expansion = Math.max(0.0D, (profile.getHitboxHeight() - 1.8D) / 2.0D);
            box.union(new BoundingBox(feet.getX() - halfWidth, feet.getY() - expansion, feet.getZ() - halfWidth,
                    feet.getX() + halfWidth, feet.getY() + profile.getHitboxHeight() - expansion,
                    feet.getZ() + halfWidth));
        }
        MisplaceHandler misplace = this.knockback.getMisplaceHandler();
        if (profile != null && misplace != null && profile.isPacketMisplaceEnabled()
                && profile.isPacketMisplaceHitCompensation()) {
            Vector offset = misplace.getVisualOffset(player, target).clone();
            double length = offset.length();
            double maximum = Math.max(0.0D, profile.getPacketMisplaceMaxHitCompensation());
            if (length > maximum && length > 1.0E-6D) offset.multiply(maximum / length);
            box.shift(offset);
        }
        return box;
    }

    private Match getMatch(Player player) {
        if (!this.config.getRatingConfig().getBoolean("match-rating.enabled", true)
                || player.getGameMode() == GameMode.SPECTATOR || player.isDead()) return null;
        Profile profile = this.profiles.getProfile(player.getUniqueId());
        if (profile == null || profile.getState() != ProfileState.PLAYING) return null;
        Match match = profile.getMatch();
        if (match == null || match.getState() != MatchState.RUNNING || !match.supportsMatchRating()
                || match.getParticipants().size() < 2) return null;
        MatchGamePlayer gamePlayer = match.getGamePlayer(player);
        return gamePlayer == null || gamePlayer.isDead() || gamePlayer.isDisconnected() ? null : match;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockClick(PlayerInteractEvent event) {
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            this.blockClickTicks.put(event.getPlayer().getUniqueId(), Bukkit.getCurrentTick());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDig(BlockDamageEvent event) {
        if (!event.getInstaBreak()) this.digging.add(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDigAbort(BlockDamageAbortEvent event) {
        this.digging.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        this.digging.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        this.clearInput(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.clearInput(event.getPlayer());
    }

    private void clearInput(Player player) {
        this.externalLift.remove(player.getUniqueId());
        this.digging.remove(player.getUniqueId());
        this.blockClickTicks.remove(player.getUniqueId());
        Profile profile = this.profiles.getProfile(player.getUniqueId());
        Match match = profile == null ? null : profile.getMatch();
        MatchGamePlayer gamePlayer = match == null ? null : match.getGamePlayer(player);
        if (gamePlayer != null) gamePlayer.getData().clearRatingInputWindows();
    }
}
