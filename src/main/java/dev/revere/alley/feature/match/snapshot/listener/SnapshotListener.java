package dev.revere.alley.feature.match.snapshot.listener;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.MatchState;
import dev.revere.alley.feature.knockback.KnockbackManager;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.feature.match.rating.MatchRatingDamageTracker;
import dev.revere.alley.feature.match.rating.MatchRatingStats;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.enums.ProfileState;
import org.bukkit.entity.Player;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.metadata.FixedMetadataValue;

/**
 * @author Emmy
 * @project alley-practice
 * @since 01/07/2025
 */
public class SnapshotListener implements Listener {
    private static final String HEALING_POTION_MATCH = "alley_rating_healing_potion_match";

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onPotionSplashEvent(PotionSplashEvent event) {
        if (!(event.getPotion().getShooter() instanceof Player)) {
            return;
        }

        Player shooter = (Player) event.getPotion().getShooter();
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(shooter.getUniqueId());

        if (profile == null) return;
        ProfileState profileState = profile.getState();
        if (profileState != ProfileState.PLAYING) {
            return;
        }

        Match match = profile.getMatch();
        if (match == null || match.getState() != MatchState.RUNNING) {
            return;
        }

        MatchGamePlayer gamePlayer = match.getGamePlayer(shooter);
        if (gamePlayer == null) return;

        boolean trackedHealingPotion = event.getPotion().getMetadata(HEALING_POTION_MATCH).stream()
                .anyMatch(value -> value.getOwningPlugin() == AlleyPlugin.getInstance() && value.value() == match);
        if (trackedHealingPotion) {
            gamePlayer.getData().recordHealingPotionSplash(event.getIntensity(shooter) <= 0.5D);
        }

        if (event.getIntensity(shooter) <= 0.5D) {
            gamePlayer.getData().incrementMissedPotions();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player) || !(event.getEntity() instanceof ThrownPotion)) {
            return;
        }

        Player shooter = (Player) event.getEntity().getShooter();
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(shooter.getUniqueId());

        if (profile == null || profile.getState() != ProfileState.PLAYING) {
            return;
        }

        Match match = profile.getMatch();
        if (match == null || match.getState() != MatchState.RUNNING) {
            return;
        }

        MatchGamePlayer gamePlayer = match.getGamePlayer(shooter);
        if (gamePlayer == null) return;
        gamePlayer.getData().incrementThrownPotions();
        ThrownPotion potion = (ThrownPotion) event.getEntity();
        if (MatchRatingStats.isInstantHealingPotion(potion.getItem())) {
            potion.setMetadata(HEALING_POTION_MATCH, new FixedMetadataValue(AlleyPlugin.getInstance(), match));
            gamePlayer.getData().recordHealingPotionThrow();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onArrowLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof AbstractArrow arrow)
                || !(arrow.getShooter() instanceof Player shooter)) {
            return;
        }

        Match match = getActiveMatch(shooter);
        if (match == null) return;

        MatchRatingDamageTracker.recordArrowLaunch(match, shooter, arrow);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player) || !(event.getEntity() instanceof Player)) {
            return;
        }
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;

        Player attacker = (Player) event.getDamager();
        Player defender = (Player) event.getEntity();
        if (AlleyPlugin.getInstance().getService(KnockbackManager.class)
                .wasInsideHurtResistanceWindow(defender)) return;

        Profile attackerProfile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(attacker.getUniqueId());
        Profile defenderProfile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(defender.getUniqueId());

        if (attackerProfile == null || defenderProfile == null
                || attackerProfile.getState() != ProfileState.PLAYING ||
                defenderProfile.getState() != ProfileState.PLAYING) {
            return;
        }

        Match match = attackerProfile.getMatch();
        if (match == null || match != defenderProfile.getMatch() || match.getState() != MatchState.RUNNING) {
            return;
        }

        MatchGamePlayer attackerGamePlayer = match.getGamePlayer(attacker);
        if (attackerGamePlayer == null) return;

        if (isCriticalHit(attacker, match)) {
            attackerGamePlayer.getData().incrementCriticalHits();
        }
    }

    private boolean isCriticalHit(Player attacker, Match match) {
        boolean fallingCritical = attacker.getFallDistance() > 0.0f
                && !attacker.isOnGround()
                && !attacker.isClimbing()
                && !attacker.isInWater()
                && !attacker.isGliding()
                && !attacker.hasPotionEffect(PotionEffectType.BLINDNESS)
                && attacker.getVehicle() == null;
        if (!fallingCritical) return false;

        if (AlleyPlugin.getInstance().getService(KnockbackManager.class).usesLegacyCombat(match.getKit())) return true;
        return !attacker.isSprinting() && attacker.getAttackCooldown() > 0.9f;
    }

    private Match getActiveMatch(Player player) {
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class)
                .getProfile(player.getUniqueId());
        if (profile == null || profile.getState() != ProfileState.PLAYING) return null;

        Match match = profile.getMatch();
        return match != null && match.getState() == MatchState.RUNNING ? match : null;
    }
}
