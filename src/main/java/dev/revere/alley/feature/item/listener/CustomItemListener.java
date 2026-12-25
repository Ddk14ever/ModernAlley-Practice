package dev.revere.alley.feature.item.listener;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.core.config.ConfigService;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.feature.item.CustomItemType;
import dev.revere.alley.feature.item.ItemService;
import dev.revere.alley.feature.item.WeaponSound;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Player;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityKnockbackByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.Sound;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** First-pass AK-47/AWP implementation. */
public final class CustomItemListener implements Listener {
    private static final double HEADSHOT_SOUND_RANGE = 30.0D;
    private static final String PENDING_HEADSHOT_METADATA = "alley_pending_headshot";
    private final Map<UUID, BukkitTask> automaticFire = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastAkUseNanos = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> akBurstShots = new ConcurrentHashMap<>();
    private final Map<UUID, ViewKick> viewKicks = new ConcurrentHashMap<>();
    /**
     * A left click can arrive both as an interact event and as an arm-animation
     * packet.  Keep a very small guard so an AWP click can be handled through
     * either path without consuming two rounds.
     */
    private final Map<UUID, Long> lastAwpShotNanos = new ConcurrentHashMap<>();
    /** Item draw/equip lock, and the AWP's post-shot lock, in epoch millis. */
    private final Map<UUID, Long> weaponReadyAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> awpCooldownUntil = new ConcurrentHashMap<>();
    private final Map<UUID, CustomItemType> weaponEquipped = new ConcurrentHashMap<>();
    private final Set<UUID> experienceHudOverride = ConcurrentHashMap.newKeySet();
    private final Set<UUID> scoped = ConcurrentHashMap.newKeySet();
    private final Map<UUID, ReloadState> reloads = new ConcurrentHashMap<>();
    /** Slow applied while the AWP is held (stronger while scoped). */
    private final Set<UUID> awpSlowed = ConcurrentHashMap.newKeySet();
    private final Map<UUID, PotionEffect> displacedSlowness = new ConcurrentHashMap<>();
    /** Helmet worn before the scope pumpkin, so it can be restored on unscope. */
    private final Map<UUID, ItemStack> scopedHelmet = new ConcurrentHashMap<>();
    private final Set<UUID> weaponNoKnockback = ConcurrentHashMap.newKeySet();
    private final NamespacedKey scopeZoomModifierKey =
            new NamespacedKey(AlleyPlugin.getInstance(), "awp_scope_zoom");

    // A softened CS2-style AK spray. Each entry is the shot's yaw/pitch offset
    // from the player's aim, so a burst follows the same path every time.
    private static final double[] AK_RECOIL_YAW = {
            0.0D, 0.0D, -0.08D, -0.18D, -0.32D, -0.48D, -0.62D, -0.68D, -0.55D, -0.30D,
            0.02D, 0.34D, 0.62D, 0.78D, 0.76D, 0.58D, 0.28D, -0.08D, -0.42D, -0.68D,
            -0.76D, -0.60D, -0.30D, 0.08D, 0.42D, 0.68D, 0.82D, 0.76D, 0.52D, 0.18D
    };
    private static final double[] AK_RECOIL_PITCH = {
            0.0D, -0.18D, -0.38D, -0.62D, -0.88D, -1.15D, -1.42D, -1.69D, -1.96D, -2.23D,
            -2.50D, -2.77D, -3.04D, -3.31D, -3.58D, -3.85D, -4.12D, -4.39D, -4.66D, -4.93D,
            -5.20D, -5.47D, -5.74D, -6.01D, -6.28D, -6.55D, -6.82D, -7.09D, -7.36D, -7.63D
    };

    private static final class ViewKick {
        private double remainingPitch;
        private double remainingYaw;
        private int recoveryTicks;
        private int shots;
    }

    private record PendingHeadshot(UUID attackerId, Location impactLocation) {}

    public CustomItemListener() {
        // Keep the ammo HUD and held-item effects independent of the firing task.
        // This also makes the HUD work while the weapon is idle.
        Bukkit.getScheduler().runTaskTimer(AlleyPlugin.getInstance(), () -> {
            ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
            for (Player player : Bukkit.getOnlinePlayers()) {
                updateViewKick(player);
                updateAwpSlowness(player, items);
                updateAmmoActionBar(player, items);
                updateWeaponCooldownHud(player, items);
            }
        }, 1L, 1L);
        registerUsePacketTracker();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!isPlayable(player)) return;
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        CustomItemType type = items.getCustomItemType(event.getItem());
        if (type == null) return;

        Action action = event.getAction();
        if (type == CustomItemType.AK47
                && (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK)) {
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            startAutomaticFire(player);
            return;
        }

        if (type == CustomItemType.AWP
                && (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK)) {
            event.setCancelled(true);
            event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
            if (event.getHand() != EquipmentSlot.HAND || isReloading(player)) return;
            if (!this.scoped.add(player.getUniqueId())) {
                clearScope(player);
            } else {
                stopPickSound(player, CustomItemType.AWP);
                applyScopeVisual(player);
                WeaponSound.AWP_SNIPESCOPE.playBroadcast(player, 1.0F);
            }
            return;
        }

        if (type == CustomItemType.AWP
                && (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK)
                ) {
            event.setCancelled(true);
            fireAwpOnce(player);
            clearScope(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAnimation(PlayerAnimationEvent event) {
        Player player = event.getPlayer();
        if (!isPlayable(player)) return;
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        if (items.getCustomItemType(player.getInventory().getItemInMainHand()) != CustomItemType.AWP) return;
        fireAwpOnce(player);
        clearScope(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onReload(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        if (this.reloads.containsKey(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        CustomItemType heldType = items.getCustomItemType(player.getInventory().getItemInMainHand());
        if (heldType != CustomItemType.AK47 && heldType != CustomItemType.AWP) return;
        event.setCancelled(true);
        reload(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStopUsing(PlayerStopUsingItemEvent event) {
        stopAutomaticFire(event.getPlayer());
        // The AWP scope is a FOV change, not a spyglass use, so a stop-use
        // release does not touch it. Scope is cleared by shooting, switching
        // slots, dropping, quitting, or dying.
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        stopAutomaticFire(player);
        clearScope(player);
        cancelReload(player);
        clearEquippedWeapon(player);
        this.lastAwpShotNanos.remove(player.getUniqueId());
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        CustomItemType newType = items.getCustomItemType(player.getInventory().getItem(event.getNewSlot()));
        if (newType == CustomItemType.AK47 || newType == CustomItemType.AWP) {
            equipWeapon(player, newType);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        stopAutomaticFire(event.getPlayer());
        clearScope(event.getPlayer());
        this.lastAwpShotNanos.remove(event.getPlayer().getUniqueId());
        cancelReload(event.getPlayer());
        clearEquippedWeapon(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        stopAutomaticFire(event.getPlayer());
        this.viewKicks.remove(event.getPlayer().getUniqueId());
        clearScope(event.getPlayer());
        cancelReload(event.getPlayer());
        this.lastAwpShotNanos.remove(event.getPlayer().getUniqueId());
        this.awpCooldownUntil.remove(event.getPlayer().getUniqueId());
        clearEquippedWeapon(event.getPlayer());
        this.experienceHudOverride.remove(event.getPlayer().getUniqueId());
        this.displacedSlowness.remove(event.getPlayer().getUniqueId());
        this.scopedHelmet.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        playPendingHeadshot(event.getEntity());
        stopAutomaticFire(event.getEntity());
        this.viewKicks.remove(event.getEntity().getUniqueId());
        clearScope(event.getEntity());
        cancelReload(event.getEntity());
        this.lastAwpShotNanos.remove(event.getEntity().getUniqueId());
        this.awpCooldownUntil.remove(event.getEntity().getUniqueId());
        clearEquippedWeapon(event.getEntity());
        this.experienceHudOverride.remove(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onWeaponKnockback(EntityKnockbackByEntityEvent event) {
        Entity source = event.getSourceEntity();
        if (source instanceof Snowball snowball && snowball.hasMetadata("alley_custom_ak")) {
            event.setCancelled(true);
            return;
        }
        if (weaponNoKnockback.remove(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAcceptedWeaponDamage(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        PendingHeadshot pending = getPendingHeadshot(victim);
        if (pending == null || !isPendingHeadshotAttacker(event.getDamager(), pending)) return;
        playPendingHeadshot(victim);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBulletHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) return;
        if (!snowball.hasMetadata("alley_custom_ak")) return;
        if (!(snowball.getShooter() instanceof Player shooter)) return;
        Entity hit = event.getHitEntity();
        if (hit instanceof LivingEntity living && hit != shooter && hit.isValid()) {
            if (!isSameTeam(shooter, living)) {
                double damage = config().getDouble("ak47.damage", 4.0D);
                Vector direction = snowball.getVelocity().clone();
                double speed = direction.length();
                boolean headshot = false;
                if (speed > 0.001D) {
                    direction.normalize();
                    // ProjectileHitEvent may expose the previous tick's position.
                    // Cover the full flight segment so a fast AK round cannot skip the head between ticks.
                    Vector start = snowball.getLocation().toVector()
                            .subtract(direction.clone().multiply(0.5D));
                    headshot = isHeadshot(living, start, direction, Math.max(1.0D, speed + 1.0D));
                }
                applyWeaponDamage(living, Math.max(0.0D, damage), shooter, headshot);
                showHitFeedback(shooter);
            }
        }
        snowball.remove();
    }

    private void startAutomaticFire(Player player) {
        UUID id = player.getUniqueId();
        if (isReloading(player)) return;
        this.lastAkUseNanos.put(id, System.nanoTime());
        if (automaticFire.containsKey(id)) return;
        long period = Math.max(1L, Math.round(20.0D / Math.max(1.0D,
                config().getDouble("ak47.shots-per-second", 10.0D))));
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(AlleyPlugin.getInstance(), () -> {
            ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
            if (!player.isOnline()
                    || items.getCustomItemType(player.getInventory().getItemInMainHand()) != CustomItemType.AK47) {
                stopAutomaticFire(player);
                return;
            }
            // SHEARS deliberately has no vanilla use state (no bow FOV or
            // slowdown). Vanilla clients repeat the use packet every 4 ticks
            // (Minecraft#rightClickMouse sets rightClickDelayTimer = 4, ~200 ms),
            // so a 300 ms heartbeat keeps the weapon firing under normal jitter
            // while a click still becomes a short burst and release stops quickly.
            if (System.nanoTime() - lastAkUseNanos.getOrDefault(id, 0L) > 300_000_000L) {
                stopAutomaticFire(player);
                return;
            }
            fireAk47(player);
        }, 0L, period);
        automaticFire.put(id, task);
    }

    private void stopAutomaticFire(Player player) {
        BukkitTask task = automaticFire.remove(player.getUniqueId());
        if (task != null) task.cancel();
        lastAkUseNanos.remove(player.getUniqueId());
        akBurstShots.remove(player.getUniqueId());
    }

    private void fireAk47(Player player) {
        if (isReloading(player)) return;
        if (!isWeaponReady(player)) return;
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        ItemStack weapon = player.getInventory().getItemInMainHand();
        if (items.getCustomItemType(weapon) != CustomItemType.AK47) return;
        int ammo = items.getAmmo(weapon);
        if (ammo <= 0) {
            player.sendActionBar(CC.translate("&cAK-47 empty &7- press swap key to reload"));
            stopAutomaticFire(player);
            return;
        }
        items.setAmmo(weapon, ammo - 1);
        // Write the stack back so the ammo component is guaranteed to persist even if
        // the inventory getter returned a detached copy.
        player.getInventory().setItemInMainHand(weapon);
        Location eye = player.getEyeLocation();
        int shotIndex = this.akBurstShots.getOrDefault(player.getUniqueId(), 0);
        this.akBurstShots.put(player.getUniqueId(), shotIndex + 1);
        Vector direction = applyAkRecoil(eye, shotIndex);
        if (isMovingTooFastForAccurateAk(player)) {
            double movingSpread = config().getDouble("ak47.moving-spread",
                    Math.max(0.08D, config().getDouble("ak47.spread", 0.03D)));
            direction = applySpread(direction, movingSpread);
        }
        Location muzzle = eye.clone().add(direction.clone().multiply(0.55D));
        spawnMuzzle(player, muzzle, particle("ak47.muzzle-particle", Particle.SMOKE));
        // Entity-sourced playback keeps the shot attached to the shooter and lets
        // every nearby client apply its own distance attenuation. Each shot uses
        // the ordinary event so automatic fire can overlap naturally.
        WeaponSound.AK47_SHOT.playAt(player, 1.0F);
        applyViewKick(player, "ak47");
        Snowball snowball = player.getWorld().spawn(muzzle, Snowball.class);
        snowball.setShooter(player);
        snowball.setGravity(false);
        // Empty projectile item prevents clients that ignore the invisible
        // entity flag from drawing the vanilla snowball model.
        snowball.setItem(new ItemStack(Material.AIR));
        // setInvisible is the server-side flag; hideEntity is an additional
        // packet-side safeguard for clients/resource packs that still render
        // the snowball model for one or two ticks after spawning.
        snowball.setInvisible(true);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            viewer.hideEntity(AlleyPlugin.getInstance(), snowball);
        }
        snowball.setVelocity(direction.multiply(config().getDouble("ak47.projectile-speed", 3.0D)));
        snowball.setMetadata("alley_custom_ak",
                new org.bukkit.metadata.FixedMetadataValue(AlleyPlugin.getInstance(), true));
        Particle trail = particle("ak47.trail-particle", Particle.FLAME);
        Bukkit.getScheduler().runTaskTimer(AlleyPlugin.getInstance(), task -> {
            if (!snowball.isValid() || snowball.isDead() || !player.isOnline()) {
                task.cancel();
                return;
            }
            snowball.getWorld().spawnParticle(trail, snowball.getLocation(), 1, 0, 0, 0, 0);
        }, 1L, 1L);
        // A missed round should not leave a hidden projectile (and its trail
        // task) alive until the vanilla projectile timeout.
        Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), () -> {
            if (snowball.isValid() && !snowball.isDead()) snowball.remove();
        }, 40L);
    }

    private void fireAwpOnce(Player player) {
        if (!isWeaponReady(player) || isAwpOnCooldown(player)) return;
        long now = System.nanoTime();
        Long previous = this.lastAwpShotNanos.get(player.getUniqueId());
        if (previous != null && now - previous < 75_000_000L) return;
        this.lastAwpShotNanos.put(player.getUniqueId(), now);
        fireAwp(player);
    }

    private void fireAwp(Player player) {
        if (isReloading(player)) return;
        if (!isWeaponReady(player) || isAwpOnCooldown(player)) return;
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        ItemStack weapon = player.getInventory().getItemInMainHand();
        if (items.getCustomItemType(weapon) != CustomItemType.AWP) return;
        int ammo = items.getAmmo(weapon);
        if (ammo <= 0) {
            player.sendActionBar(CC.translate("&cAWP empty &7- press swap key to reload"));
            return;
        }
        items.setAmmo(weapon, ammo - 1);
        player.getInventory().setItemInMainHand(weapon);
        this.awpCooldownUntil.put(player.getUniqueId(),
                System.currentTimeMillis() + awpShotCooldownMillis());
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        WeaponSound.AWP_SHOT.playAt(player, 1.0F);
        spawnMuzzle(player, eye.clone().add(direction.clone().multiply(0.55D)),
                particle("awp.muzzle-particle", Particle.SMOKE));
        applyViewKick(player, "awp");
        double range = config().getDouble("awp.range", 100.0D);
        RayTraceResult block = player.getWorld().rayTraceBlocks(eye, direction, range);
        double limit = block == null ? range : eye.toVector().distance(block.getHitPosition());
        RayTraceResult hit = player.getWorld().rayTraceEntities(eye, direction, limit, 0.1D,
                entity -> entity != player && entity instanceof LivingEntity && entity.isValid()
                        && !isSameTeam(player, entity));
        if (hit != null && hit.getHitEntity() != null) {
            if (hit.getHitEntity() instanceof LivingEntity living) {
                boolean headshot = isHeadshot(living, eye.toVector(), direction, limit);
                applyWeaponDamage(living, Math.max(0.0D, config().getDouble("awp.damage", 16.0D)), player, headshot);
                Location hitLocation = hit.getHitPosition().toLocation(player.getWorld());
                player.getWorld().spawnParticle(Particle.CRIT, hitLocation, 8, 0.15, 0.15, 0.15, 0);
                showHitFeedback(player);
            }
        }
    }

    private void showHitFeedback(Player attacker) {
        attacker.sendActionBar(CC.translate("&cHit"));
        attacker.playSound(attacker.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.98F, 1.7F);
    }

    private void applyViewKick(Player player, String weaponKey) {
        double pitch = config().getDouble(weaponKey + ".view-kick-pitch", weaponKey.equals("awp") ? 4.5D : 1.15D);
        double yaw = config().getDouble(weaponKey + ".view-kick-yaw", weaponKey.equals("awp") ? 0.35D : 0.18D);
        int recoveryTicks = Math.max(1, config().getInt(weaponKey + ".view-kick-recovery-ticks",
                weaponKey.equals("awp") ? 12 : 8));
        ViewKick kick = this.viewKicks.computeIfAbsent(player.getUniqueId(), ignored -> new ViewKick());
        // Keep a small deterministic side-to-side component so the camera does
        // not feel like a pure vertical elevator while still resembling CS2.
        double side = (kick.shots++ & 1) == 0 ? yaw : -yaw;
        double previousPitch = kick.remainingPitch;
        double previousYaw = kick.remainingYaw;
        kick.remainingPitch = Math.min(35.0D, previousPitch + pitch);
        kick.remainingYaw = Math.max(-8.0D, Math.min(8.0D, previousYaw + side));
        kick.recoveryTicks = Math.max(kick.recoveryTicks, recoveryTicks);

        // Apply only the amount that was actually added after the safety cap.
        // The existing camera position remains the base, so a new shot stacks
        // on top of mouse movement and any kick that is still recovering.
        double appliedPitch = kick.remainingPitch - previousPitch;
        double appliedYaw = kick.remainingYaw - previousYaw;
        player.setRotation(player.getYaw() + (float) appliedYaw,
                player.getPitch() - (float) appliedPitch);
    }

    private void updateViewKick(Player player) {
        ViewKick kick = this.viewKicks.get(player.getUniqueId());
        if (kick == null || (kick.remainingPitch <= 0.001D && Math.abs(kick.remainingYaw) <= 0.001D)) {
            this.viewKicks.remove(player.getUniqueId());
            return;
        }

        int ticks = Math.max(1, kick.recoveryTicks--);
        double recoveryPitch = kick.remainingPitch / ticks;
        double recoveryYaw = kick.remainingYaw / ticks;
        kick.remainingPitch -= recoveryPitch;
        kick.remainingYaw -= recoveryYaw;

        // Always modify the angle received this tick. The current player view
        // is the base, including any mouse movement since the previous tick.
        // Recovery therefore cannot overwrite or restore an old absolute view.
        player.setRotation(player.getYaw() - (float) recoveryYaw,
                player.getPitch() + (float) recoveryPitch);
    }

    private Vector applyAkRecoil(Location eye, int shotIndex) {
        int patternIndex = Math.min(shotIndex, AK_RECOIL_PITCH.length - 1);
        Location recoilAim = eye.clone();
        recoilAim.setYaw(recoilAim.getYaw() + (float) AK_RECOIL_YAW[patternIndex]);
        recoilAim.setPitch((float) Math.max(-89.9D, Math.min(89.9D,
                recoilAim.getPitch() + AK_RECOIL_PITCH[patternIndex])));
        return recoilAim.getDirection().normalize();
    }

    private boolean isMovingTooFastForAccurateAk(Player player) {
        AttributeInstance movement = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (movement == null) return false;
        Vector velocity = player.getVelocity();
        double horizontalSpeed = Math.sqrt(velocity.getX() * velocity.getX()
                + velocity.getZ() * velocity.getZ());
        // The default 0.1 movement attribute corresponds to roughly 0.21 blocks
        // per tick while walking. Scale with effects and server-side modifiers.
        double walkingSpeed = movement.getValue() * 2.1D;
        return horizontalSpeed > walkingSpeed;
    }

    /** Adds a bounded random cone only while the player is moving too fast. */
    private Vector applySpread(Vector direction, double spread) {
        if (spread <= 0.0D) return direction;
        Vector right = direction.clone().crossProduct(new Vector(0.0D, 1.0D, 0.0D));
        if (right.lengthSquared() < 1.0E-8D) right = new Vector(1.0D, 0.0D, 0.0D);
        right.normalize();
        Vector up = right.clone().crossProduct(direction).normalize();
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        double angle = random.nextDouble(Math.PI * 2.0D);
        double magnitude = Math.sqrt(random.nextDouble()) * spread;
        return direction.clone()
                .add(right.multiply(Math.cos(angle) * magnitude))
                .add(up.multiply(Math.sin(angle) * magnitude))
                .normalize();
    }

    private boolean isHeadshot(LivingEntity target, Vector start, Vector direction, double range) {
        if (!(target instanceof Player victim) || direction.lengthSquared() < 1.0E-8D) return false;
        BoundingBox body = victim.getBoundingBox();
        RayTraceResult impact = body.rayTrace(start, direction, range);
        if (impact == null) return false;
        double headBottom = Math.max(body.getMinY() + body.getHeight() * 0.75D,
                victim.getEyeLocation().getY() - 0.25D);
        return impact.getHitPosition().getY() >= headBottom;
    }

    private static void queuePendingHeadshot(Player victim, Player attacker) {
        victim.setMetadata(PENDING_HEADSHOT_METADATA, new FixedMetadataValue(AlleyPlugin.getInstance(),
                new PendingHeadshot(attacker.getUniqueId(), victim.getLocation().clone())));
    }

    /** Consumes headshot feedback once an ordinary hit or a seamless death is accepted. */
    public static void playPendingHeadshot(Player victim) {
        PendingHeadshot pending = getPendingHeadshot(victim);
        if (pending == null) return;
        clearPendingHeadshot(victim);

        Player attacker = Bukkit.getPlayer(pending.attackerId());
        playHeadshotSound(victim, attacker, pending.impactLocation());
    }

    private static PendingHeadshot getPendingHeadshot(Player victim) {
        for (MetadataValue metadata : victim.getMetadata(PENDING_HEADSHOT_METADATA)) {
            if (metadata.value() instanceof PendingHeadshot pending) {
                return pending;
            }
        }
        return null;
    }

    private static boolean isPendingHeadshotAttacker(Entity damager, PendingHeadshot pending) {
        if (damager instanceof Player directPlayer) {
            return pending.attackerId().equals(directPlayer.getUniqueId());
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return pending.attackerId().equals(shooter.getUniqueId());
        }
        return false;
    }

    private static void clearPendingHeadshot(Player victim) {
        victim.removeMetadata(PENDING_HEADSHOT_METADATA, AlleyPlugin.getInstance());
    }

    private static void playHeadshotSound(Player victim, Player attacker, Location impact) {
        WeaponSound.HEADSHOT.playFor(victim, 1.0F);
        if (attacker != null && !attacker.equals(victim)) WeaponSound.HEADSHOT.playFor(attacker, 0.8F);

        double rangeSquared = HEADSHOT_SOUND_RANGE * HEADSHOT_SOUND_RANGE;
        for (Player nearby : impact.getWorld().getNearbyPlayers(impact, HEADSHOT_SOUND_RANGE)) {
            if (nearby.equals(victim) || (attacker != null && nearby.equals(attacker))) continue;
            double distanceSquared = nearby.getLocation().distanceSquared(impact);
            if (distanceSquared >= rangeSquared) continue;
            float volume = (float) (1.0D - Math.sqrt(distanceSquared) / HEADSHOT_SOUND_RANGE);
            WeaponSound.HEADSHOT.playFor(nearby, volume);
        }
    }

    private void applyWeaponDamage(LivingEntity victim, double damage, Player attacker, boolean headshot) {
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(),
                    () -> applyWeaponDamage(victim, damage, attacker, headshot));
            return;
        }
        if (!victim.isValid() || victim.isDead()) return;
        Profile profile = victim instanceof Player player
                ? AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(player.getUniqueId()) : null;
        Match match = profile == null ? null : profile.getMatch();
        MatchGamePlayer gamePlayer = match != null && victim instanceof Player player
                ? match.getFromAllGamePlayers(player) : null;
        int deathsBefore = gamePlayer == null ? 0 : gamePlayer.getData().getDeaths();
        org.bukkit.World world = victim.getWorld();
        java.util.function.BooleanSupplier sameLife = () -> victim.isValid() && !victim.isDead()
                && victim.getWorld() == world
                && (gamePlayer == null || profile.getMatch() == match && !gamePlayer.isDead()
                && !gamePlayer.isEliminated() && !gamePlayer.isDisconnected()
                && gamePlayer.getData().getDeaths() == deathsBefore);
        // Snowballs and the direct AWP ray are deliberately not knockback
        // weapons. Resetting noDamageTicks makes every AK round count even
        // during the normal hurt-resistance window, while preserving motion
        // protects the target from a side effect of Bukkit.damage().
        Vector velocity = victim.getVelocity().clone();
        victim.setMetadata("alley_weapon_no_kb",
                new org.bukkit.metadata.FixedMetadataValue(AlleyPlugin.getInstance(), true));
        weaponNoKnockback.add(victim.getUniqueId());
        if (headshot && victim instanceof Player victimPlayer) queuePendingHeadshot(victimPlayer, attacker);
        try {
            victim.setNoDamageTicks(0);
            victim.damage(damage, attacker);
        } finally {
            victim.removeMetadata("alley_weapon_no_kb", AlleyPlugin.getInstance());
            weaponNoKnockback.remove(victim.getUniqueId());
            if (headshot && victim instanceof Player victimPlayer) clearPendingHeadshot(victimPlayer);
        }
        // A lethal hit may already have moved the victim into respawn/spectating.
        // Restore motion only within the same life which received this bullet.
        if (!sameLife.getAsBoolean()) return;
        victim.setNoDamageTicks(0);
        victim.setVelocity(velocity);
        Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
            if (sameLife.getAsBoolean()) {
                victim.setVelocity(velocity);
            }
        });
    }

    private void reload(Player player) {
        if (isReloading(player)) return;
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        ItemStack weapon = player.getInventory().getItemInMainHand();
        CustomItemType type = items.getCustomItemType(weapon);
        if (type != CustomItemType.AK47 && type != CustomItemType.AWP) return;
        int magazine = config().getInt((type == CustomItemType.AK47 ? "ak47" : "awp") + ".magazine-size", 30);
        int ammo = items.getAmmo(weapon);
        if (ammo >= magazine) {
            player.sendActionBar(CC.translate("&cMagazine already full"));
            return;
        }
        long duration = config().getLong((type == CustomItemType.AK47 ? "ak47" : "awp") + ".reload-ticks", 40);
        stopAutomaticFire(player);
        clearScope(player);
        stopPickSound(player, type);
        player.sendActionBar(CC.translate("&eReloading..."));
        long endAt = System.currentTimeMillis() + duration * 50L;
        int originalDamage = getDamage(weapon);
        ReloadState state = new ReloadState(endAt, type, player.getInventory().getHeldItemSlot(), ammo, originalDamage);
        this.reloads.put(player.getUniqueId(), state);
        setDamage(weapon, weapon.getType().getMaxDurability() - 1);
        reloadSound(type).playBroadcast(player, 1.0F);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), () -> {
            if (this.reloads.get(player.getUniqueId()) != state) return;
            // A hotbar change should have cancelled the state already.  Keep
            // this guard as a last line of defence so a delayed task can never
            // refill a different weapon that happens to be in the inventory.
            ItemStack reloadedWeapon = player.getInventory().getItem(state.slot);
            if (!player.isOnline() || player.getInventory().getHeldItemSlot() != state.slot
                    || items.getCustomItemType(reloadedWeapon) != type) {
                cancelReload(player);
                return;
            }
            this.reloads.remove(player.getUniqueId());
            state.animation.cancel();
            reloadSound(type).stopBroadcast(player);
            items.setAmmo(reloadedWeapon, magazine);
            player.getInventory().setItem(state.slot, reloadedWeapon);
            player.swingMainHand();
        }, duration);
        state.task = task;
        BukkitTask animation = Bukkit.getScheduler().runTaskTimer(AlleyPlugin.getInstance(), () -> {
            if (player.isOnline() && reloads.containsKey(player.getUniqueId())) {
                setReloadProgress(player, state);
                player.swingMainHand();
            }
        }, 1L, 1L);
        state.animation = animation;
    }

    private static WeaponSound reloadSound(CustomItemType type) {
        return type == CustomItemType.AK47 ? WeaponSound.AK47_RELOAD : WeaponSound.AWP_RELOAD;
    }

    private void restoreReloadSnapshot(Player player, ReloadState state, ItemService items) {
        ItemStack weapon = player.getInventory().getItem(state.slot);
        if (items.getCustomItemType(weapon) == state.type) {
            items.setAmmo(weapon, state.originalAmmo);
            setDamage(weapon, state.originalDamage);
            player.getInventory().setItem(state.slot, weapon);
        }
    }

    private boolean isReloading(Player player) {
        return this.reloads.containsKey(player.getUniqueId());
    }

    private void setReloadProgress(Player player, ReloadState state) {
        ItemStack weapon = player.getInventory().getItem(state.slot);
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        if (player.getInventory().getHeldItemSlot() != state.slot
                || items.getCustomItemType(weapon) != state.type) {
            cancelReload(player);
            return;
        }
        long duration = Math.max(1L, state.endAt - state.startAt);
        double progress = Math.max(0.0D, Math.min(1.0D,
                (System.currentTimeMillis() - state.startAt) / (double) duration));
        int maximum = weapon.getType().getMaxDurability();
        if (maximum > 0) setDamage(weapon, (int) Math.round((maximum - 1) * (1.0D - progress)));
    }

    private int getDamage(ItemStack item) {
        if (item == null || !(item.getItemMeta() instanceof Damageable damageable)) return 0;
        return damageable.getDamage();
    }

    private void setDamage(ItemStack item, int damage) {
        if (item == null || !(item.getItemMeta() instanceof Damageable damageable)) return;
        int maximum = item.getType().getMaxDurability();
        if (maximum <= 0) return;
        damageable.setDamage(Math.max(0, Math.min(maximum - 1, damage)));
        item.setItemMeta(damageable);
    }

    /**
     * Bow use normally supplies a client-side release event, but calling
     * startUsingItem would also apply the bow's slowdown and FOV effect. Track
     * the same protocol packets directly so the AK remains a normal-speed,
     * normal-FOV item while held right-click still controls automatic fire.
     */
    private void registerUsePacketTracker() {
        ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
        protocolManager.addPacketListener(new PacketAdapter(
                AlleyPlugin.getInstance(), ListenerPriority.LOWEST,
                PacketType.Play.Client.USE_ITEM,
                PacketType.Play.Client.USE_ITEM_ON,
                PacketType.Play.Client.BLOCK_DIG,
                PacketType.Play.Client.ARM_ANIMATION,
                PacketType.Play.Client.USE_ENTITY
        ) {
            @Override
            public void onPacketReceiving(PacketEvent event) {
                Player player = event.getPlayer();
                if (!isPlayable(player)) return;
                if (event.getPacketType() == PacketType.Play.Client.ARM_ANIMATION) {
                    ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
                    ItemStack held = player.getInventory().getItemInMainHand();
                    if (items.getCustomItemType(held) == CustomItemType.AWP
                            && !isReloading(player)) {
                        Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
                            fireAwpOnce(player);
                            clearScope(player);
                        });
                    }
                    return;
                }
                if (event.getPacketType() == PacketType.Play.Client.USE_ENTITY) {
                    // Left-clicking an entity while scoped sends an INTERACT
                    // (attack) packet even though the arm swing is suppressed.
                    EnumWrappers.EntityUseAction useAction = event.getPacket()
                            .getEntityUseActions().readSafely(0);
                    if (useAction == EnumWrappers.EntityUseAction.ATTACK) {
                        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
                        ItemStack held = player.getInventory().getItemInMainHand();
                        if (items.getCustomItemType(held) == CustomItemType.AWP
                                && CustomItemListener.this.scoped.contains(player.getUniqueId())) {
                            event.setCancelled(true);
                            Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
                                fireAwpOnce(player);
                                clearScope(player);
                            });
                        }
                    }
                    return;
                }
                if (event.getPacketType() == PacketType.Play.Client.BLOCK_DIG) {
                    EnumWrappers.PlayerDigType action = event.getPacket()
                            .getPlayerDigTypes().readSafely(0);
                    if (action == EnumWrappers.PlayerDigType.SWAP_HELD_ITEMS) {
                        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
                        ItemStack held = player.getInventory().getItemInMainHand();
                        CustomItemType type = items.getCustomItemType(held);
                        if (type == CustomItemType.AK47 || type == CustomItemType.AWP) {
                            event.setCancelled(true);
                            Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
                                if (!isReloading(player)) reload(player);
                            });
                        }
                        return;
                    }
                    if (action == EnumWrappers.PlayerDigType.START_DESTROY_BLOCK) {
                        // While scoped the client suppresses the arm swing but
                        // still reports the "start mining" action on left-click,
                        // so this is the scoped-shot trigger.
                        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
                        ItemStack held = player.getInventory().getItemInMainHand();
                        if (items.getCustomItemType(held) == CustomItemType.AWP
                                && CustomItemListener.this.scoped.contains(player.getUniqueId())) {
                            event.setCancelled(true);
                            Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
                                fireAwpOnce(player);
                                clearScope(player);
                            });
                        }
                        return;
                    }
                    if (action == EnumWrappers.PlayerDigType.RELEASE_USE_ITEM) {
                        Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(),
                                () -> stopAutomaticFire(player));
                    }
                    return;
                }

                EnumWrappers.Hand hand = event.getPacket().getHands().readSafely(0);
                if (hand == EnumWrappers.Hand.OFF_HAND) return;
                ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
                ItemStack held = player.getInventory().getItemInMainHand();
                if (items.getCustomItemType(held) != CustomItemType.AK47) return;
                if (isReloading(player)) return;
                lastAkUseNanos.put(player.getUniqueId(), System.nanoTime());
                Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(),
                        () -> startAutomaticFire(player));
            }
        });
    }

    private void cancelReload(Player player) {
        ReloadState state = this.reloads.remove(player.getUniqueId());
        if (state == null) return;
        if (state.task != null) state.task.cancel();
        if (state.animation != null) state.animation.cancel();
        reloadSound(state.type).stopBroadcast(player);
        ItemService items = AlleyPlugin.getInstance().getService(ItemService.class);
        restoreReloadSnapshot(player, state, items);
    }

    private void clearScope(Player player) {
        if (this.scoped.remove(player.getUniqueId())) {
            WeaponSound.AWP_SNIPESCOPE.stopBroadcast(player);
            removeScopeVisual(player);
        }
    }

    private void applyScopeVisual(Player player) {
        // Pumpkin in the helmet slot renders the pumpkinblur overlay, which the
        // resource pack replaces with the vanilla telescope scope lens.
        ItemStack helmet = player.getInventory().getHelmet();
        if (helmet != null) this.scopedHelmet.put(player.getUniqueId(), helmet);
        player.getInventory().setHelmet(new ItemStack(Material.CARVED_PUMPKIN));
        setScopeFov(player, true);
    }

    private void removeScopeVisual(Player player) {
        UUID id = player.getUniqueId();
        ItemStack backup = this.scopedHelmet.remove(id);
        ItemStack helmet = player.getInventory().getHelmet();
        if (helmet != null && helmet.getType() == Material.CARVED_PUMPKIN) {
            player.getInventory().setHelmet(backup);
        }
        setScopeFov(player, false);
    }

    /**
     * Scope must never alter the player's walk speed or movement-speed
     * attribute. The previous negative walk-speed/FOV calibration could make
     * the client treat the player as immobile. A scoped AWP now uses the normal
     * movement pipeline and the Slowness II effect applied by
     * {@link #updateAwpSlowness(Player, ItemService)}.
     */
    private void setScopeFov(Player player, boolean scoped) {
        AttributeInstance movement = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (movement == null) return;

        AttributeModifier existing = movement.getModifier(this.scopeZoomModifierKey);
        if (existing != null) movement.removeModifier(existing);
        if (!scoped) return;

        // Minecraft derives FOV from movement speed. Slowness II contributes a
        // 0.70 multiplier, so this transient modifier reaches the configured
        // narrow scope FOV without changing the player's base walk speed.
        double targetFov = Math.max(6.0D, Math.min(70.0D,
                config().getDouble("awp.scope-fov", 12.0D)));
        double speedMultiplier = targetFov / (70.0D * 0.70D);
        movement.addTransientModifier(new AttributeModifier(this.scopeZoomModifierKey,
                speedMultiplier - 1.0D, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    /**
     * Holding the AWP applies Slowness I; while scoped this becomes Slowness II.
     * Any pre-existing slowness is captured and restored when the weapon is no
     * longer held.
     */
    private void updateAwpSlowness(Player player, ItemService items) {
        UUID id = player.getUniqueId();
        boolean holding = items.getCustomItemType(player.getInventory().getItemInMainHand()) == CustomItemType.AWP;
        if (!holding) {
            clearScope(player);
            if (awpSlowed.remove(id)) {
                player.removePotionEffect(PotionEffectType.SLOWNESS);
                PotionEffect previous = displacedSlowness.remove(id);
                if (previous != null) player.addPotionEffect(previous, true);
            }
            return;
        }

        if (!awpSlowed.contains(id)) {
            PotionEffect previous = player.getPotionEffect(PotionEffectType.SLOWNESS);
            if (previous != null) displacedSlowness.put(id, previous);
            awpSlowed.add(id);
        }
        if (scoped.contains(id)) {
            // Bukkit amplifiers are zero based: amplifier 1 is Slowness II.
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 5, 1, false, false, false), true);
            return;
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 5, 0, false, false, false), true);
    }

    private void updateAmmoActionBar(Player player, ItemService items) {
        ItemStack held = player.getInventory().getItemInMainHand();
        boolean wasLegacyBow = held != null && held.getType() == org.bukkit.Material.BOW;
        ItemMeta before = held == null ? null : held.getItemMeta();
        CustomItemType type = items.getCustomItemType(held);
        if (type != CustomItemType.AK47 && type != CustomItemType.AWP) return;
        NamespacedKey expectedModel = new NamespacedKey(AlleyPlugin.getInstance(),
                type == CustomItemType.AK47 ? "ak47" : "awp");
        if (wasLegacyBow || before == null || !expectedModel.equals(before.getItemModel())) {
            // Persist first-pass weapon migration and make the
            // corrected item_model component visible to an already-connected
            // client immediately.
            player.getInventory().setItemInMainHand(held);
        }
        ReloadState reload = reloads.get(player.getUniqueId());
        if (reload != null) {
            long remaining = Math.max(0L, reload.endAt - System.currentTimeMillis());
            player.sendActionBar(CC.translate("&eReloading &7(" + ((remaining + 49L) / 50L) + " ticks)"));
            return;
        }
        // Backfill the durability component for items created before the ammo
        // bar was introduced, and keep it synchronized after each shot.
        items.setAmmo(held, items.getAmmo(held));
        String key = type == CustomItemType.AK47 ? "ak47" : "awp";
        int magazine = config().getInt(key + ".magazine-size", type == CustomItemType.AK47 ? 30 : 5);
        player.sendActionBar(CC.translate("&6" + (type == CustomItemType.AK47 ? "AK-47" : "AWP")
                + " &f" + items.getAmmo(held) + "&7/&f" + magazine));
    }

    private void updateWeaponCooldownHud(Player player, ItemService items) {
        CustomItemType type = items.getCustomItemType(player.getInventory().getItemInMainHand());
        boolean holdingWeapon = type == CustomItemType.AK47 || type == CustomItemType.AWP;
        if (!holdingWeapon) {
            clearEquippedWeapon(player);
            restoreExperienceHud(player);
            return;
        }

        long now = System.currentTimeMillis();
        if (this.weaponEquipped.get(player.getUniqueId()) != type) {
            clearEquippedWeapon(player);
            equipWeapon(player, type);
        }
        long readyAt = this.weaponReadyAt.getOrDefault(player.getUniqueId(), 0L);
        if (readyAt <= now) this.weaponReadyAt.remove(player.getUniqueId());
        long awpUntil = type == CustomItemType.AWP
                ? this.awpCooldownUntil.getOrDefault(player.getUniqueId(), 0L) : 0L;
        if (awpUntil <= now) this.awpCooldownUntil.remove(player.getUniqueId());

        long until = Math.max(readyAt, awpUntil);
        if (until <= now) {
            restoreExperienceHud(player);
            return;
        }

        long duration = weaponSwitchDelayMillis(type);
        if (type == CustomItemType.AWP) duration = Math.max(duration, awpShotCooldownMillis());
        float progress = (float) Math.max(0.0D, Math.min(1.0D,
                (until - now) / (double) Math.max(1L, duration)));
        this.experienceHudOverride.add(player.getUniqueId());
        player.sendExperienceChange(progress, player.getLevel());
    }

    private void equipWeapon(Player player, CustomItemType type) {
        this.weaponEquipped.put(player.getUniqueId(), type);
        this.weaponReadyAt.put(player.getUniqueId(), System.currentTimeMillis() + weaponSwitchDelayMillis(type));
        pickSound(type).playBroadcast(player, 1.0F);
    }

    private void clearEquippedWeapon(Player player) {
        UUID id = player.getUniqueId();
        CustomItemType previous = this.weaponEquipped.remove(id);
        if (previous != null) stopPickSound(player, previous);
        this.weaponReadyAt.remove(id);
    }

    private static void stopPickSound(Player player, CustomItemType type) {
        pickSound(type).stopBroadcast(player);
    }

    private static WeaponSound pickSound(CustomItemType type) {
        return type == CustomItemType.AK47 ? WeaponSound.AK47_PICK : WeaponSound.AWP_PICK;
    }

    private void restoreExperienceHud(Player player) {
        if (this.experienceHudOverride.remove(player.getUniqueId())) {
            player.sendExperienceChange(player.getExp(), player.getLevel());
        }
    }

    private boolean isWeaponReady(Player player) {
        long until = this.weaponReadyAt.getOrDefault(player.getUniqueId(), 0L);
        if (until <= System.currentTimeMillis()) {
            this.weaponReadyAt.remove(player.getUniqueId());
            return true;
        }
        player.sendActionBar(CC.translate("&eWeapon is not ready yet"));
        return false;
    }

    private boolean isAwpOnCooldown(Player player) {
        long until = this.awpCooldownUntil.getOrDefault(player.getUniqueId(), 0L);
        if (until <= System.currentTimeMillis()) {
            this.awpCooldownUntil.remove(player.getUniqueId());
            return false;
        }
        long remaining = until - System.currentTimeMillis();
        player.sendActionBar(CC.translate("&eAWP cooldown &7(" + ((remaining + 49L) / 50L) + " ticks)"));
        return true;
    }

    private long weaponSwitchDelayMillis(CustomItemType type) {
        String key = type == CustomItemType.AK47 ? "ak47" : "awp";
        return Math.max(0L, config().getLong(key + ".switch-ticks", 24L)) * 50L;
    }

    private long awpShotCooldownMillis() {
        return Math.max(1L, config().getLong("awp.shot-cooldown-ticks", 24L)) * 50L;
    }

    private static final class ReloadState {
        private BukkitTask task;
        private BukkitTask animation;
        private final long endAt;
        private final CustomItemType type;
        private final long startAt;
        private final int slot;
        private final int originalAmmo;
        private final int originalDamage;

        private ReloadState(long endAt, CustomItemType type, int slot, int originalAmmo, int originalDamage) {
            this.endAt = endAt;
            this.type = type;
            this.startAt = System.currentTimeMillis();
            this.slot = slot;
            this.originalAmmo = originalAmmo;
            this.originalDamage = originalDamage;
        }
    }

    private void spawnMuzzle(Player player, Location location, Particle particle) {
        player.getWorld().spawnParticle(particle, location, 3, 0.04, 0.04, 0.04, 0.01);
    }

    /** Reads a particle name from config, falling back when it is missing or invalid. */
    private Particle particle(String key, Particle fallback) {
        String raw = config().getString(key);
        if (raw == null) return fallback;
        try {
            return Particle.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private org.bukkit.configuration.file.FileConfiguration config() {
        return AlleyPlugin.getInstance().getService(ConfigService.class).getCustomItemsConfig();
    }

    private boolean isPlayable(Player player) {
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class)
                .getProfile(player.getUniqueId());
        return profile != null && (profile.getMatch() != null || profile.getFfaMatch() != null);
    }

    /**
     * The AWP is a hitscan weapon, so friendly combatants must be excluded here.
     * Bukkit damage protection alone is too late: the bullet would stop on a
     * teammate and never reach the enemy behind them.
     */
    private boolean isSameTeam(Player shooter, Entity target) {
        if (!(target instanceof Player other)) return false;
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class)
                .getProfile(shooter.getUniqueId());
        Match match = profile == null ? null : profile.getMatch();
        if (match == null) return false;
        if (match.getParticipant(shooter) == null || match.getParticipant(other) == null) return false;
        return match.isInSameTeam(shooter, other);
    }
}
