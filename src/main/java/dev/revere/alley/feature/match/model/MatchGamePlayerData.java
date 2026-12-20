package dev.revere.alley.feature.match.model;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.core.locale.LocaleService;
import dev.revere.alley.core.locale.internal.impl.SettingsLocaleImpl;
import lombok.Getter;
import lombok.Setter;

/**
 * @author Remi
 * @project Alley
 * @date 5/27/2024
 */
@Getter
@Setter
public class MatchGamePlayerData {
    /**
     * Maximum time between a sprint stop and landing a melee hit for it to
     * still count as a W-tap attempt. W-taps are executed a tick or two before the hit.
     */
    private static final long WTAP_WINDOW_NANOS = 350_000_000L;

    private int lives;
    private int score;
    private int kills;
    private int deaths;

    private int longestCombo;
    private int combo;

    private int hits;
    private int criticalHits;
    private int blockedHits;
    private int bowShots;
    private int bowHits;
    private double damageDealt;
    private int jumpResets;
    private int aimSuccesses;
    private int aimAttempts;
    private long jumpStartedNanos;
    private boolean jumpPending;
    private long lastAimAttackNanos;
    private int pendingAimSwings;

    private int missedPotions;
    private int thrownPotions;
    private int healingPotionsThrown;
    private int healingPotionsResolved;
    private int healingPotionsMissed;

    private int wTapAttempts;
    private int wTapSuccesses;
    private long lastSprintStopNanos;
    private boolean wTapPending;
    private boolean sprintRestarted;

    /** Amount of health naturally regenerated during the match (RegainReason.REGEN). */
    private double regen;

    private BaseRaiderRole role;

    public MatchGamePlayerData() {
        this.lives = AlleyPlugin.getInstance().getService(LocaleService.class).getInt(SettingsLocaleImpl.GAME_LIVES_PER_MATCH);
        this.score = 0;
    }

    /**
     * Method to handle an attack.
     * 处理攻击的方法。
     */
    public void handleAttack() {
        this.hits++;
        this.combo++;

        if (this.combo > this.longestCombo) {
            this.longestCombo = this.combo;
        }
    }

    /**
     * Records a sprint-toggle event (PlayerToggleSprintEvent).
     * A sprint stop opens a potential W-tap cycle. A subsequent sprint start completes it.
     */
    public void onSprintToggle(boolean sprintingNow) {
        if (!sprintingNow) {
            this.lastSprintStopNanos = System.nanoTime();
            this.wTapPending = true;
            this.sprintRestarted = false;
        } else if (this.wTapPending) {
            this.sprintRestarted = true;
        }
    }

    /**
     * Consumes one recent sprint-stop cycle at an accepted melee hit. Success requires
     * restarting sprint after the stop and still sprinting at the attack.
     */
    public void handleWTap(boolean sprintingNow) {
        if (!this.wTapPending) return;
        this.wTapPending = false;
        long elapsed = System.nanoTime() - this.lastSprintStopNanos;
        if (elapsed < 0L || elapsed > WTAP_WINDOW_NANOS) {
            return;
        }
        this.wTapAttempts++;
        if (this.sprintRestarted && sprintingNow) {
            this.wTapSuccesses++;
        }
    }

    /** Records the packet-ordered STOP -> START -> accepted-hit Legacy cycle. */
    public void handleLegacyWTap(boolean attempt, boolean success) {
        if (!attempt) return;
        this.wTapAttempts++;
        if (success) this.wTapSuccesses++;
    }

    /**
     * Method to reset the combo.
     * 重置连击的方法。
     */
    public void resetCombo() {
        this.combo = 0;
    }

    public void incrementScore() {
        this.score++;
    }

    public void incrementKills() {
        this.kills++;
    }

    public void incrementDeaths() {
        this.deaths++;
    }

    public void incrementMissedPotions() {
        this.missedPotions++;
    }

    public void incrementThrownPotions() {
        this.thrownPotions++;
    }

    public void recordHealingPotionThrow() {
        this.healingPotionsThrown++;
    }

    public void recordHealingPotionSplash(boolean missed) {
        this.healingPotionsResolved++;
        if (missed) this.healingPotionsMissed++;
    }

    public void incrementCriticalHits() {
        this.criticalHits++;
    }

    public void recordJump(long nowNanos) {
        this.jumpStartedNanos = nowNanos;
        this.jumpPending = true;
    }

    /** Consumes one jump when an accepted opponent attack arrives within its window. */
    public void recordJumpReset(long nowNanos, long windowNanos) {
        if (!this.jumpPending) return;
        long elapsed = nowNanos - this.jumpStartedNanos;
        this.jumpPending = false;
        if (elapsed >= 0L && elapsed <= windowNanos) this.jumpResets++;
    }

    public void clearRatingInputWindows() {
        this.jumpPending = false;
        this.pendingAimSwings = 0;
        this.wTapPending = false;
        this.sprintRestarted = false;
    }

    public void recordAimAttempt(boolean onTarget) {
        this.aimAttempts++;
        if (onTarget) this.aimSuccesses++;
    }

    /** Explicit attacks are sampled before damage, including the hit that ends a match. */
    public void expectAimSwing(long nowNanos) {
        if (nowNanos - this.lastAimAttackNanos > 250_000_000L) this.pendingAimSwings = 0;
        this.lastAimAttackNanos = nowNanos;
        this.pendingAimSwings++;
    }

    /** The following main-hand animation belongs to the already sampled attack. */
    public boolean consumeAimSwing(long nowNanos) {
        if (nowNanos - this.lastAimAttackNanos > 250_000_000L) this.pendingAimSwings = 0;
        if (this.pendingAimSwings <= 0) return false;
        this.pendingAimSwings--;
        return true;
    }

    public void incrementBlockedHits() {
        this.blockedHits++;
    }

    public void incrementBowShots() {
        this.bowShots++;
    }

    public void incrementBowHits() {
        this.bowHits++;
    }

    public void addDamageDealt(double amount) {
        if (Double.isFinite(amount) && amount > 0.0D) {
            this.damageDealt += amount;
        }
    }

    /** Adds naturally regenerated health (in health points). */
    public void addRegen(double amount) {
        this.regen += amount;
    }

    /**
     * W-tap rate as a percentage of observed sprint-reset attempts (successful / attempts).
     * PotPvP uses the same ratio, but obtains its eligible hits from PlayerWtapEvent.
     * Returns 0 when there were no attempts.
     * W-tap 命中率 = 成功 W-tap 次数 / W-tap 尝试次数；无尝试时返回 0。
     */
    public int getWTapPercentage() {
        if (this.wTapAttempts <= 0) return 0;
        return Math.round(100.0F * this.wTapSuccesses / this.wTapAttempts);
    }
}
