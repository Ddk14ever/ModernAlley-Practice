package dev.revere.alley.feature.match.listener.types;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.feature.combat.CombatAttribution;
import dev.revere.alley.feature.combat.CombatService;
import dev.revere.alley.feature.bot.BotService;
import dev.revere.alley.feature.bot.match.BotMatchSession;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingNoDamageImpl;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingNoFallDamageImpl;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingLuckyBlock;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingBoxing;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingHideAndSeek;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingSpleef;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingSumo;
import dev.revere.alley.feature.kit.setting.types.visual.KitSettingBowShotIndicator;
import dev.revere.alley.feature.kit.setting.types.visual.KitSettingHealthBar;
import dev.revere.alley.feature.knockback.KnockbackManager;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.MatchState;
import dev.revere.alley.feature.match.rating.MatchRatingDamageTracker;
import dev.revere.alley.feature.match.utility.MatchRespawnHealth;
import org.bukkit.GameMode;
import dev.revere.alley.feature.event.skywars.SkyWarsMatch;
import dev.revere.alley.feature.match.internal.types.HideAndSeekMatch;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.feature.match.model.GameParticipant;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.adapter.core.CoreAdapter;
import dev.revere.alley.common.reflect.ReflectionService;
import dev.revere.alley.common.reflect.internal.types.ActionBarReflectionServiceImpl;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.common.text.Symbol;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Match damage listener for handling damage events during matches.
 * 比赛伤害监听器，用于处理比赛期间的伤害事件。
 * @author Emmy
 * @project Alley
 * @since 08/02/2025
 */
public class MatchDamageListener implements Listener {
    // Knockback may stop sprinting during MONITOR. Keep the state at the actual attack for W-tap statistics.
    private static final Map<EntityDamageByEntityEvent, Boolean> SPRINT_AT_ATTACK = new WeakHashMap<>();

    @EventHandler
    private void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();
        ProfileService profileService = AlleyPlugin.getInstance().getService(ProfileService.class);
        Profile profile = profileService.getProfile(player.getUniqueId());
        if (profile == null) return;

        if (profile.getState() == ProfileState.SPECTATING) event.setCancelled(true);
        if (profile.getState() == ProfileState.PLAYING) {
            Match match = profile.getMatch();
            if (match == null) return;
            // Respawn countdown players remain PLAYING. Spectator mode must
            // protect them from void/environment hits until respawning completes.
            if (player.getGameMode() == GameMode.SPECTATOR) {
                event.setCancelled(true);
                MatchRespawnHealth.restore(player);
                return;
            }
            if (match instanceof SkyWarsMatch skyWarsMatch && skyWarsMatch.isProtectionActive()) {
                event.setCancelled(true);
                return;
            }
            Kit matchKit = match.getKit();

            if (matchKit.isSettingEnabled(KitSettingNoFallDamageImpl.class)
                    && event.getCause() == EntityDamageEvent.DamageCause.FALL) {
                event.setCancelled(true);
            }

            if (event.getCause() == EntityDamageEvent.DamageCause.FALL
                    && (matchKit.isSettingEnabled(KitSettingBoxing.class)
                    || matchKit.isSettingEnabled(KitSettingSumo.class)
                    || matchKit.isSettingEnabled(KitSettingSpleef.class))) {
                event.setCancelled(true);
            }

            if (match.getState() != MatchState.RUNNING) {
                event.setCancelled(true);
                return;
            }

            MatchGamePlayer gamePlayer = match.getGamePlayer(player);
            if (gamePlayer == null || gamePlayer.isDead() || gamePlayer.isEliminated()) {
                event.setCancelled(true);
                return;
            }

            // LuckyBlock intentionally keeps the arena dangerous: every
            // non-player living entity may damage active players, including
            // projectiles whose causing entity is a mob. This must bypass modes
            // that normally reduce all combat damage to zero (Boxing, Sumo,
            // Spleef and NoDamage), without opening player-versus-player damage.
            if (isLuckyBlockMobDamage(event, match)) {
                return;
            }

            if (matchKit.isSettingEnabled(KitSettingBoxing.class)
                    || matchKit.isSettingEnabled(KitSettingSumo.class)
                    || matchKit.isSettingEnabled(KitSettingSpleef.class)
                    || matchKit.isSettingEnabled(KitSettingNoDamageImpl.class)) {
                // A cancelled event must not open a fresh hurt window. This is
                // especially important for fall/no-fall damage in Boxing/Sumo:
                // the event is cancelled above and must not make the next attack
                // look like it arrived during a newly armed i-frame.
                if (event.isCancelled()) return;
                event.setDamage(0);
                player.setHealth(player.getMaxHealth());
                // The final damage is intentionally zero. The monitor handler below
                // arms the window after all listeners have accepted this event.
                player.updateInventory();
            }
        }
    }

    /**
     * NMS skips refreshing hurt resistance when a mode changes the final damage
     * to zero. Arm the window only after every damage listener accepted the event;
     * this prevents a later cancellation (fall protection, teams, etc.) from
     * opening a phantom hit-delay window.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void armNoDamageModeWindow(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class)
                .getProfile(player.getUniqueId());
        if (profile == null || profile.getState() != ProfileState.PLAYING) return;
        Match match = profile.getMatch();
        if (match == null || match.getState() != MatchState.RUNNING) return;
        MatchGamePlayer gamePlayer = match.getGamePlayer(player);
        if (gamePlayer == null || gamePlayer.isDead()) return;

        Kit kit = match.getKit();
        if (isLuckyBlockMobDamage(event, match)) return;
        if (!(kit.isSettingEnabled(KitSettingBoxing.class)
                || kit.isSettingEnabled(KitSettingSumo.class)
                || kit.isSettingEnabled(KitSettingSpleef.class)
                || kit.isSettingEnabled(KitSettingNoDamageImpl.class))) return;

        int maximum = player.getMaximumNoDamageTicks();
        if (maximum <= 0 || player.getNoDamageTicks() > maximum / 2) return;
        player.setNoDamageTicks(maximum);
    }

    /**
     * Accumulates the amount of health a player naturally regenerates during a match
     * (RegainReason.REGEN), shown in the post-match snapshot as "Regen".
     * 统计玩家在对局中自然回血的血量（显示为快照里的 Regen）。
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onNaturalRegen(EntityRegainHealthEvent event) {
        if (event.getRegainReason() != EntityRegainHealthEvent.RegainReason.REGEN) return;
        if (!(event.getEntity() instanceof Player player)) return;

        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(player.getUniqueId());
        if (profile == null || profile.getState() != ProfileState.PLAYING) return;
        Match match = profile.getMatch();
        if (match == null) return;

        MatchGamePlayer gamePlayer = match.getGamePlayer(player);
        if (gamePlayer != null) {
            gamePlayer.getData().addRegen(event.getAmount());
        }
    }

    /**
     * Tracks W-tap attempts: timestamps when a player stops sprinting (releases W) during a match.
     * W-tap 尝试统计：记录玩家在对局中停止疾跑（松开 W）的时间点，用于后续判定 W-tap。
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSprintToggle(PlayerToggleSprintEvent event) {
        Player player = event.getPlayer();
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(player.getUniqueId());
        if (profile == null || profile.getState() != ProfileState.PLAYING) return;
        Match match = profile.getMatch();
        if (match == null) return;

        MatchGamePlayer gamePlayer = match.getGamePlayer(player);
        if (gamePlayer != null) {
            KnockbackManager knockbackManager = AlleyPlugin.getInstance()
                    .getService(KnockbackManager.class);
            if (knockbackManager.isLegacyKnockback(player)) return;
            gamePlayer.getData().onSprintToggle(event.isSprinting());
        }
    }

    @EventHandler
    private void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Player)) {
            return;
        }

        Player damaged = (Player) event.getEntity();
        Player attacker = CombatAttribution.getAttacker(event);
        if (attacker == null) {
            return;
        }

        ProfileService profileService = AlleyPlugin.getInstance().getService(ProfileService.class);

        Profile damagedProfile = profileService.getProfile(damaged.getUniqueId());
        Profile attackerProfile = profileService.getProfile(attacker.getUniqueId());
        if (damagedProfile == null || attackerProfile == null) return;

        if (damagedProfile.getState() == ProfileState.SPECTATING || attackerProfile.getState() == ProfileState.SPECTATING) {
            event.setCancelled(true);
            return;
        }

        if (damagedProfile.getState() == ProfileState.PLAYING && attackerProfile.getState() == ProfileState.PLAYING) {
            Match match = damagedProfile.getMatch();
            if (match == null || attackerProfile.getMatch() != match) {
                event.setCancelled(true);
                return;
            }

            if (match.getState() != MatchState.RUNNING) {
                event.setCancelled(true);
                return;
            }

            if (match instanceof SkyWarsMatch skyWarsMatch && skyWarsMatch.isProtectionActive()) {
                event.setCancelled(true);
                return;
            }

            MatchGamePlayer damagedPlayer = match.getGamePlayer(damaged);
            MatchGamePlayer attackingPlayer = match.getGamePlayer(attacker);
            if (damagedPlayer == null || attackingPlayer == null
                    || damagedPlayer.isDead() || damagedPlayer.isEliminated()
                    || attackingPlayer.isDead() || attackingPlayer.isEliminated()) {
                event.setCancelled(true);
                return;
            }

            if (!attacker.getUniqueId().equals(damaged.getUniqueId()) && match.isInSameTeam(attacker, damaged)) {
                if (match.getKit().isSettingEnabled(KitSettingHideAndSeek.class)) {
                    HideAndSeekMatch matchHideAndSeek = (HideAndSeekMatch) attackerProfile.getMatch();
                    GameParticipant<MatchGamePlayer> seekers = matchHideAndSeek.getParticipantA();

                    boolean isSeeker = seekers.containsPlayer(attacker.getUniqueId());

                    if (matchHideAndSeek.getGameEndTask() == null && isSeeker) {
                        return;
                    }
                }

                event.setCancelled(true);
                return;
            }
            if (event.getDamager() instanceof Player
                    && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
                SPRINT_AT_ATTACK.put(event, attacker.isSprinting());
            }
        }
    }

    /** Records accepted hit statistics before either ordinary or synthetic death settlement. */
    public static void recordCombatHit(Match match, EntityDamageByEntityEvent event) {
        Boolean sprintAtAttack = SPRINT_AT_ATTACK.remove(event);
        if (match == null || match.getState() != MatchState.RUNNING
                || !(event.getEntity() instanceof Player damaged)) return;
        Player attacker = CombatAttribution.getAttacker(event);
        if (attacker == null || attacker.equals(damaged)
                || match.getParticipant(attacker) == match.getParticipant(damaged)) return;
        MatchGamePlayer attackingPlayer = match.getGamePlayer(attacker);
        MatchGamePlayer defendingPlayer = match.getGamePlayer(damaged);
        if (attackingPlayer == null || defendingPlayer == null
                || attackingPlayer.isDead() || defendingPlayer.isDead()) return;

        KnockbackManager knockbackManager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        // Hurt-window supplements contribute damage only, without another hit, combo or W-tap.
        if (knockbackManager.wasInsideHurtResistanceWindow(damaged)) return;
        boolean rodHit = damaged.removeScoreboardTag("alley_rod");
        boolean melee = event.getDamager() instanceof Player && !rodHit
                && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK;
        GameParticipant<MatchGamePlayer> participant = match.getParticipant(attacker);
        GameParticipant<MatchGamePlayer> opponent = match.getParticipant(damaged);
        if (melee) {
            var attackerData = attackingPlayer.getData();
            attackerData.handleAttack();
            Boolean botCritical = BotMatchSession.getCriticalOverride(attacker);
            boolean critical = botCritical != null ? botCritical
                    : knockbackManager.usesLegacyCombat(match.getKit())
                    ? isLegacyCriticalHit(attacker) : event.isCritical();
            if (critical) {
                attackerData.incrementCriticalHits();
            }
            if (knockbackManager.isLegacyKnockback(attacker)) {
                var result = knockbackManager.recordLegacyMeleeHit(attacker);
                attackerData.handleLegacyWTap(result.attempt(), result.success());
            } else {
                attackerData.handleWTap(sprintAtAttack != null ? sprintAtAttack : attacker.isSprinting());
            }
            participant.setTeamHits(participant.getTeamHits() + 1);
        }
        defendingPlayer.getData().resetCombo();

        if (match.getKit().isSettingEnabled(KitSettingBowShotIndicator.class) && event.getDamager() instanceof Arrow) {
            double finalHealth = Math.max(0.0D, damaged.getHealth() - event.getFinalDamage());
            if (finalHealth > 0.0D) {
                attacker.sendMessage(CC.translate(AlleyPlugin.getInstance().getService(CoreAdapter.class).getCore()
                        .getPlayerColor(damaged) + damaged.getName() + " &7&l" + Symbol.ARROW_R
                        + " &6" + String.format("%.1f", finalHealth) + " &c" + Symbol.HEART));
            }
        }

        if (!match.getKit().isSettingEnabled(KitSettingBoxing.class)) return;
        int lowestPlayerCount = match.getParticipants().stream()
                .mapToInt(side -> side.getPlayers().size()).filter(size -> size > 0).min().orElse(1);
        if (participant.getTeamHits() < lowestPlayerCount * 100) return;

        BotMatchSession botSession = AlleyPlugin.getInstance().getService(BotService.class).getSession(attacker);
        if (botSession == null) botSession = AlleyPlugin.getInstance().getService(BotService.class).getSession(damaged);
        if (botSession != null) {
            for (MatchGamePlayer gamePlayer : opponent.getPlayers()) {
                Player opponentPlayer = gamePlayer.getTeamPlayer();
                if (opponentPlayer != null) {
                    botSession.handleScriptedDeath(opponentPlayer, EntityDamageEvent.DamageCause.ENTITY_ATTACK);
                }
            }
            return;
        }
        opponent.getPlayers().forEach(gamePlayer -> {
            Player opponentPlayer = gamePlayer.getTeamPlayer();
            if (opponentPlayer != null) match.handleDeath(opponentPlayer, EntityDamageEvent.DamageCause.ENTITY_ATTACK);
        });
    }

    private static boolean isLegacyCriticalHit(Player attacker) {
        return attacker.getFallDistance() > 0.0f
                && !attacker.isOnGround() && !attacker.isClimbing()
                && !attacker.isInWater()
                && !attacker.hasPotionEffect(PotionEffectType.BLINDNESS)
                && attacker.getVehicle() == null;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onCancelledAttack(EntityDamageByEntityEvent event) {
        if (event.isCancelled()) SPRINT_AT_ATTACK.remove(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onMatchDamageMonitor(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent || !(event.getEntity() instanceof Player victim)) return;
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(victim.getUniqueId());
        if (profile != null && profile.getState() == ProfileState.PLAYING) {
            MatchRatingDamageTracker.record(profile.getMatch(), event);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    private void onEntityDamageByEntityMonitor(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = CombatAttribution.getAttacker(event);
        if (attacker == null) return;
        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(victim.getUniqueId());
        if (profile == null || profile.getState() != ProfileState.PLAYING) return;
        Match match = profile.getMatch();
        if (match == null || match.getState() != MatchState.RUNNING) return;

        MatchRatingDamageTracker.record(match, event);
        if (AlleyPlugin.getInstance().getService(KnockbackManager.class).wasInsideHurtResistanceWindow(victim)) return;
        AlleyPlugin.getInstance().getService(CombatService.class).setLastAttacker(victim, attacker);
        recordCombatHit(match, event);

        if (match.getState() == MatchState.RUNNING && match.getKit().isSettingEnabled(KitSettingHealthBar.class)) {
            AlleyPlugin.getInstance().getService(ReflectionService.class)
                    .getReflectionService(ActionBarReflectionServiceImpl.class).visualizeTargetHealth(attacker, victim);
        }
    }

    private boolean isLuckyBlockMobDamage(EntityDamageEvent event, Match match) {
        if (!(event instanceof EntityDamageByEntityEvent damageEvent)
                || !match.getKit().isSettingEnabled(KitSettingLuckyBlock.class)) {
            return false;
        }

        Entity causingEntity = damageEvent.getDamageSource().getCausingEntity();
        return isNonPlayerLivingEntity(damageEvent.getDamager())
                || isNonPlayerLivingEntity(causingEntity);
    }

    private boolean isNonPlayerLivingEntity(Entity entity) {
        return entity instanceof LivingEntity && !(entity instanceof Player);
    }
}
