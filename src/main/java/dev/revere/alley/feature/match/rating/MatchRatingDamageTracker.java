package dev.revere.alley.feature.match.rating;

import dev.revere.alley.feature.combat.CombatAttribution;
import dev.revere.alley.core.config.ConfigService;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.MatchState;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.feature.knockback.KnockbackManager;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.metadata.FixedMetadataValue;

/** Shared by accepted damage events and the synthetic death path, before match settlement. */
public final class MatchRatingDamageTracker {
    private static final String ARROW_HIT_TAG = "alley_rating_arrow_hit";
    private static final String ARROW_MATCH = "alley_rating_arrow_match";

    private MatchRatingDamageTracker() {
    }

    public static void recordArrowLaunch(Match match, Player shooter, AbstractArrow arrow) {
        if (arrow instanceof Trident) return;
        MatchGamePlayer gamePlayer = match.getGamePlayer(shooter);
        if (gamePlayer == null || gamePlayer.isDead()) return;
        arrow.setMetadata(ARROW_MATCH, new FixedMetadataValue(match.getPlugin(), match));
        gamePlayer.getData().incrementBowShots();
    }

    public static void record(Match match, EntityDamageEvent event) {
        if (match == null || match.getState() != MatchState.RUNNING
                || !(event.getEntity() instanceof Player victim)) return;

        Player attacker = event instanceof EntityDamageByEntityEvent attack
                ? CombatAttribution.getAttacker(attack) : CombatAttribution.getAttacker(event.getDamageSource());
        if (attacker == null || attacker.equals(victim)
                || match.getParticipant(attacker) == match.getParticipant(victim)) return;
        MatchGamePlayer attackingPlayer = match.getGamePlayer(attacker);
        MatchGamePlayer defendingPlayer = match.getGamePlayer(victim);
        if (attackingPlayer == null || defendingPlayer == null
                || attackingPlayer.isDead() || defendingPlayer.isDead()) return;

        // Include damage consumed by absorption, cap overkill at the defender's remaining health.
        double absorbed = event.isApplicable(EntityDamageEvent.DamageModifier.ABSORPTION)
                ? -Math.min(0.0D, event.getDamage(EntityDamageEvent.DamageModifier.ABSORPTION)) : 0.0D;
        attackingPlayer.getData().addDamageDealt(Math.min(event.getFinalDamage() + absorbed,
                victim.getHealth() + victim.getAbsorptionAmount()));

        if (event instanceof EntityDamageByEntityEvent attack && attack.getDamager() instanceof AbstractArrow arrow
                && arrow.getMetadata(ARROW_MATCH).stream().anyMatch(value ->
                value.getOwningPlugin() == match.getPlugin() && value.value() == match)
                && arrow.addScoreboardTag(ARROW_HIT_TAG)) {
            attackingPlayer.getData().incrementBowHits();
        }

        boolean acceptedHit = !match.getPlugin().getService(KnockbackManager.class)
                .wasInsideHurtResistanceWindow(victim);
        if (acceptedHit && event instanceof EntityDamageByEntityEvent) {
            double seconds = match.getPlugin().getService(ConfigService.class).getRatingConfig()
                    .getDouble("match-rating.tracking.jump-reset-window-seconds", 0.5D);
            double window = Double.isFinite(seconds) ? Math.max(0.0D, seconds) : 0.5D;
            defendingPlayer.getData().recordJumpReset(System.nanoTime(), (long) (window * 1_000_000_000.0D));
        }
        if (acceptedHit
                && event.isApplicable(EntityDamageEvent.DamageModifier.BLOCKING)
                && event.getDamage(EntityDamageEvent.DamageModifier.BLOCKING) < 0.0D) {
            defendingPlayer.getData().incrementBlockedHits();
        }
    }
}
