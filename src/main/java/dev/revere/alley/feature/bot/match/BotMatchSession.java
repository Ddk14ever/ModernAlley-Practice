package dev.revere.alley.feature.bot.match;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.common.PlayerUtil;
import dev.revere.alley.common.PotionUtil;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.arena.Arena;
import dev.revere.alley.feature.arena.ArenaService;
import dev.revere.alley.feature.arena.internal.types.StandAloneArena;
import dev.revere.alley.feature.bot.BotAiMode;
import dev.revere.alley.feature.bot.BotDifficultyProfile;
import dev.revere.alley.feature.bot.BotSkinProperty;
import dev.revere.alley.feature.bot.entity.NativeBotPlayer;
import dev.revere.alley.feature.bot.internal.BotServiceImpl;
import dev.revere.alley.feature.combat.CombatService;
import dev.revere.alley.feature.hotbar.HotbarService;
import dev.revere.alley.feature.hotbar.HotbarType;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.kit.KitService;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingBreakArenaBlocksImpl;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingBuildImpl;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingDisableSwimmingImpl;
import dev.revere.alley.feature.kit.setting.types.mechanic.KitSettingVoidDeathImpl;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingBed;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingLives;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingSpleef;
import dev.revere.alley.feature.kit.setting.types.mode.KitSettingSumo;
import dev.revere.alley.feature.knockback.KnockbackManager;
import dev.revere.alley.feature.knockback.KnockbackProfile;
import dev.revere.alley.feature.knockback.data.PlayerKnockbackData;
import dev.revere.alley.feature.knockback.listener.PotionMotionListener;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.MatchService;
import dev.revere.alley.feature.match.MatchState;
import dev.revere.alley.feature.match.listener.MatchListener;
import dev.revere.alley.feature.match.combat.legacy.LegacyCombatService;
import dev.revere.alley.feature.match.combat.legacy.LegacyHitboxes;
import dev.revere.alley.feature.match.combat.legacy.LegacyProjectileData;
import dev.revere.alley.feature.match.internal.MatchServiceImpl;
import dev.revere.alley.feature.match.internal.types.DefaultMatch;
import dev.revere.alley.feature.match.internal.types.BedMatch;
import dev.revere.alley.feature.match.internal.types.LivesMatch;
import dev.revere.alley.feature.match.model.GameParticipant;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import dev.revere.alley.feature.match.rating.MatchRatingEndReason;
import dev.revere.alley.feature.match.snapshot.Snapshot;
import dev.revere.alley.feature.match.snapshot.SnapshotService;
import dev.revere.alley.feature.match.utility.MatchResultFlight;
import dev.revere.alley.feature.queue.Queue;
import dev.revere.alley.feature.queue.QueueService;
import dev.revere.alley.feature.music.MusicService;
import dev.revere.alley.feature.party.Party;
import dev.revere.alley.feature.party.PartyService;
import dev.revere.alley.feature.spawn.SpawnService;
import dev.revere.alley.feature.visibility.VisibilityService;
import dev.revere.alley.library.assemble.AssembleService;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import lombok.Getter;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import dev.revere.alley.feature.event.skywars.SkyWarsLoot;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Getter
public final class BotMatchSession {
    public static final String BOT_ENTITY_TAG = "alley_bot_entity";
    public static final String BOT_CRITICAL_METADATA = "alley_bot_critical_selected";

    private static final int OPENING_BUFF_DELAY_TICKS = 3;
    private static final int DOWNWARD_HEAL_WINDUP_TICKS = 2;
    private static final int TURN_HEAL_WINDUP_TICKS = 8;
    private static final int HEAL_RECOVERY_TICKS = 2;
    private static final int TURN_HEAL_RECOVERY_TICKS = 20;
    private static final int HEAL_ACTION_TIMEOUT_TICKS = 20;
    private static final int GOLDEN_APPLE_USE_TICKS = 32;
    private static final int BUFF_POTION_USE_TICKS = 32;
    private static final int BLOCK_HIT_USE_TICKS = 10;
    private static final double BLOCK_HIT_MOVEMENT_SCALE = 0.3D;
    /** A received Legacy KB must actually lift the Bot before it can arm a crit retry. */
    private static final double LEGACY_CRIT_MIN_UPWARD_KB = 0.08D;
    /** Do not retain a stale airborne-combat marker after the normal jump arc has ended. */
    private static final int LEGACY_CRIT_WINDOW_TICKS = 14;
    /** Number of ticks used to ease W input down after a Legacy hit. */
    private static final int LEGACY_KB_INPUT_RELEASE_TICKS = 3;
    /** Maximum number of perceived target positions kept for latency-based aim. */
    private static final int AIM_HISTORY_SIZE = 10;
    /** A trade is still considered active this many ticks after the Bot took a hit. */
    private static final int TRADE_WINDOW_TICKS = 12;
    /** Melee distance inside which a hit counts as a trade even without taking damage. */
    private static final double TRADE_DISTANCE_SQUARED = 3.2D * 3.2D;
    /** Minimum spacing between two W-tap resets so the Bot cannot stutter in place. */
    private static final int WTAP_MIN_INTERVAL_TICKS = 6;
    private static final int WTAP_RELEASE_TICKS = 2;
    private static final int BOW_CHARGE_TICKS = 18;
    private static final int BOW_USE_DURATION_TICKS = 72_000;
    private static final int BLOCK_AIM_TICKS = 2;
    private static final int BLOCK_PLACE_INTERVAL_TICKS = 2;
    private static final int BLOCK_WEAPON_RETURN_TICKS = 2;
    private static final int ROD_WEAPON_RETURN_TICKS = 4;
    private static final int ROD_MAX_LIFETIME_TICKS = 20;
    private static final double ARROW_DRAG = 0.99D;
    private static final double ARROW_GRAVITY = 0.05D;
    private static final int GOLDEN_APPLE_REUSE_DELAY_TICKS = 60;
    private static final int BUFF_POTION_REFRESH_WINDOW_TICKS = 100;
    private static final int BUFF_POTION_CHECK_INTERVAL_TICKS = 20;
    private static final double EATING_SPEED_MULTIPLIER = 0.2D;
    private static final int DEATH_EFFECT_DELAY_TICKS = 2;
    private static final int BOT_REMOVE_DELAY_TICKS = 10;
    private final BotServiceImpl service;
    private final Player player;
    private final Kit kit;
    private final Arena arena;
    private final BotDifficultyProfile difficulty;
    private final BotAiMode aiMode;
    private final int countdownTicks;
    private final int timeLimitTicks;
    private final int returnDelayTicks;
    private final int legacySprintRestartDelayTicks;
    private final int legacyKnockbackInputDelayTicks;
    private final double legacyKnockbackInputScale;
    private final double legacyInputRecoveryStep;
    private final double legacyStrafeRecoveryStep;
    private final boolean debug;
    private final BotSkinProperty botSkinProfile;
    private final Map<Location, BlockState> changedBlocks = new LinkedHashMap<>();
    private final Set<Location> playerPlacedBlocks = ConcurrentHashMap.newKeySet();
    private final List<Projectile> spawnedProjectiles = new java.util.ArrayList<>();

    private NativeBotPlayer nativeBot;
    private Player bot;
    private BukkitTask task;
    private BukkitTask returnTask;
    private BotGomokuGame gomokuGame;
    private DefaultMatch matchContext;
    private Location botSpawnLocation;
    private Projectile activeRodProjectile;
    private boolean running;
    private boolean ended;
    private boolean cleanedUp;
    private boolean forcingBotDeath;
    private boolean openingPotionsConsumed;
    private int ticks;
    private int runningTicks;
    private int nextBowTick;
    private int nextRodTick;
    private int nextLavaTick;
    private int nextHealTick;
    private int nextDebuffTick;
    private int nextBlockTick;
    private int nextBuffPotionCheckTick;
    private int removeRodTick;
    private int rodWeaponReturnTick;
    private boolean holdingRod;
    private int buildingSlot = -1;
    private int nextBuildPlacementTick;
    private int buildWeaponReturnTick;
    private int buildTargetIndex;
    private List<Location> buildTargets = List.of();
    private int healingPotionSlot = -1;
    private int healingThrowTick;
    private int healingActionDeadlineTick;
    private int healingRecoveryTick;
    private int buffPotionSlot = -1;
    private int buffPotionFinishTick;
    private List<PotionEffect> buffPotionEffects = List.of();
    private int goldenAppleSlot = -1;
    private int goldenAppleFinishTick;
    private int nextGoldenAppleTick;
    private int foodSlot = -1;
    private int foodFinishTick;
    private int bowSlot = -1;
    private int bowReleaseTick;
    private ItemStack chargingBow;
    private int activeItemUseDuration;
    private boolean turnHealing;
    private ItemStack healingPotion;
    private Vector healingEscapeDirection;
    private double attackProgress;
    private double attackRatePerTick;
    private int pendingAttackTick = -1;
    private double pendingAttackReach;
    private boolean pendingAttackSwingOnly;
    private boolean pendingAttackCritical;
    private int itemSwitchReadyTick;
    private final ArrayDeque<AimSnapshot> aimHistory = new ArrayDeque<>();
    private double aimOffsetX;
    private double aimOffsetY;
    private double aimOffsetZ;
    private int wTapReleaseUntilTick;
    private int lastWTapTick = Integer.MIN_VALUE;
    private int pendingWTapStartTick = -1;
    private int lastBotDamagedTick = Integer.MIN_VALUE;
    private boolean pendingWTap;
    private boolean attackAcceptedThisSwing;
    private boolean wtapAppliedThisSwing;
    /** True while a W-tap release is waiting for its restart to be credited. */
    private boolean wtapReArmPending;
    private boolean blockHitActive;
    private int blockHitUntilTick;
    private double blockHitMovementScale = 1.0D;
    private int pendingBlockHitStartTick = -1;
    private boolean pausedForOpponent;
    private int attackAttemptSequence;
    private int acceptedAttackSequence;
    private float originalWalkSpeed;
    private double strafeDirection = 1.0D;
    private boolean legacyMovementInitialized;
    private double legacyForwardInput = 1.0D;
    private double legacyStrafeInput;
    private int legacyInputRecoveryTick;
    private int legacySprintResumeTick;
    private int lastLegacyKnockbackRecoveryTick = Integer.MIN_VALUE;
    private int legacyKnockbackReactionAtTick = Integer.MIN_VALUE;
    private double legacyKnockbackInputTarget = 1.0D;
    private int legacyKnockbackReleaseUntilTick = Integer.MIN_VALUE;
    private double legacyKnockbackRecoveryJitter = 1.0D;
    private int legacyCritWindowUntilTick;
    private int legacyCritArmedAtTick = Integer.MIN_VALUE;
    private int legacyCritReadyAtTick = Integer.MIN_VALUE;
    private boolean legacyCritAttackReady;
    private boolean legacyCritRolled;

    public BotMatchSession(BotServiceImpl service, Player player, Kit kit, Arena arena,
                           BotDifficultyProfile difficulty, FileConfiguration config,
                           BotSkinProperty botSkinProfile) {
        this.service = service;
        this.player = player;
        this.kit = kit;
        this.arena = arena;
        this.difficulty = difficulty;
        this.aiMode = kit.getBotAiMode() == null ? BotAiMode.MELEE : kit.getBotAiMode();
        this.countdownTicks = Math.max(0, config.getInt("countdown-seconds", 3)) * 20;
        this.timeLimitTicks = Math.max(30, config.getInt("match-time-limit-seconds", 300)) * 20;
        this.returnDelayTicks = Math.max(0, config.getInt("return-to-lobby-delay-seconds", 3)) * 20;
        this.legacySprintRestartDelayTicks = Math.max(1, Math.min(5,
                config.getInt("legacy-movement.sprint-restart-delay-ticks", 2)));
        this.legacyKnockbackInputDelayTicks = Math.max(0, Math.min(5,
                config.getInt("legacy-movement.knockback-input-delay-ticks", 1)));
        this.legacyKnockbackInputScale = clamp(
                config.getDouble("legacy-movement.knockback-input-scale", 0.35D), 0.0D, 1.0D);
        this.legacyInputRecoveryStep = clamp(
                config.getDouble("legacy-movement.input-recovery-step", 0.5D), 0.05D, 1.0D);
        this.legacyStrafeRecoveryStep = clamp(
                config.getDouble("legacy-movement.strafe-recovery-step", 0.21D), 0.01D, 1.0D);
        this.debug = config.getBoolean("debug", false);
        this.botSkinProfile = botSkinProfile;
    }

    public boolean start() {
        CompletableFuture<Void> ready = this.arena instanceof StandAloneArena standalone
                ? (SkyWarsLoot.hasResourceKitConfiguration(this.kit)
                    ? CompletableFuture.allOf(standalone.getSpawnReadyFuture(), standalone.getFullPasteFuture())
                    : standalone.getSpawnReadyFuture())
                : CompletableFuture.completedFuture(null);
        if (!ready.isDone() || ready.isCompletedExceptionally()) {
            ready.whenComplete((ignored, throwable) ->
                    Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
                        // Leaving while the arena is loading must not spawn a late Bot.
                        if (this.ended || this.service.getSession(this.player) != this) return;
                        if (throwable != null || !this.player.isOnline()) {
                            if (this.player.isOnline()) {
                                if (throwable != null) {
                                    AlleyPlugin.getInstance().getLogger().log(java.util.logging.Level.SEVERE,
                                            "Could not prepare a bot arena for " + this.player.getName(), throwable);
                                }
                                this.abortStart();
                                this.player.sendMessage(CC.translate("&cThe bot match could not be started."));
                            } else {
                                if (this.arena instanceof StandAloneArena readyArena) {
                                    AlleyPlugin.getInstance().getService(ArenaService.class)
                                            .deleteTemporaryArena(readyArena);
                                }
                                this.service.complete(this);
                            }
                            return;
                        }
                        try {
                            if (!this.startInternal()) {
                                this.abortStart();
                                this.player.sendMessage(CC.translate("&cThe bot match could not be started."));
                            }
                        } catch (RuntimeException exception) {
                            AlleyPlugin.getInstance().getLogger().log(java.util.logging.Level.SEVERE,
                                    "Could not start a bot match for " + this.player.getName(), exception);
                            this.abortStart();
                            if (this.player.isOnline()) {
                                this.player.sendMessage(CC.translate("&cThe bot match could not be started."));
                            }
                        }
                    }));
            return true;
        }
        return startInternal();
    }

    private boolean startInternal() {
        Profile currentProfile = AlleyPlugin.getInstance().getService(ProfileService.class)
                .getProfile(player.getUniqueId());
        if (this.ended || this.service.getSession(this.player) != this || !player.isOnline()
                || currentProfile == null || currentProfile.getState() != ProfileState.LOBBY
                || currentProfile.getMatch() != null || currentProfile.getQueueProfile() != null) return false;
        if (this.arena instanceof StandAloneArena standalone && standalone.isSkyWarsArena()
                && SkyWarsLoot.hasResourceKitConfiguration(this.kit)) {
            SkyWarsLoot.ResourceKits resources = SkyWarsLoot.resolveResourceKits(this.kit,
                    AlleyPlugin.getInstance().getService(KitService.class));
            if (!resources.isUsable()
                    || SkyWarsLoot.populateAllChests(standalone, resources.normal(), resources.premium()) == 0) {
                return false;
            }
        }
        this.originalWalkSpeed = player.getWalkSpeed();
        PlayerUtil.reset(player, true, true);
        Profile humanProfile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(player.getUniqueId());
        AlleyPlugin.getInstance().getService(MusicService.class).stopMusic(player);

        String botName = difficulty.getId().equalsIgnoreCase("custom")
                ? difficulty.getDisplayName() : "Bot_" + difficulty.getId();
        if (botName.length() > 16) botName = botName.substring(0, 16);
        this.nativeBot = NativeBotPlayer.spawn(arena.getPos2(), botName, difficulty.getPing(), this.botSkinProfile);
        this.bot = nativeBot.player();
        this.bot.addScoreboardTag(BOT_ENTITY_TAG);

        Profile botProfile = new Profile(bot.getUniqueId(), botName);
        botProfile.setOnline(true);
        AlleyPlugin.getInstance().getService(ProfileService.class).getProfiles().put(bot.getUniqueId(), botProfile);
        this.service.registerBot(this, bot);

        this.botSpawnLocation = arena.getPos2().clone();
        this.bot.setGravity(false);
        this.bot.teleport(this.botSpawnLocation);

        createMatchContext(humanProfile, botProfile);
        this.matchContext.startMatch();
        this.matchContext.getRunnable().setStage((this.countdownTicks / 20) + 1);
        refreshPlayerScoreboard();

        if (this.aiMode == BotAiMode.GOMOKU) {
            player.getInventory().clear();
            player.getInventory().setArmorContents(new ItemStack[4]);
            bot.setGameMode(GameMode.ADVENTURE);
            bot.setHealth(bot.getMaxHealth());
        } else {
            setupBot();
            applyCombatSystems();
            Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), () -> {
                if (!this.ended && this.nativeBot != null && this.nativeBot.isSpawned()) {
                    this.nativeBot.refreshTrackingFor(this.player);
                    syncBotEquipment();
                }
            }, 2L);
        }
        this.nativeBot.refreshTrackingFor(this.player);
        this.task = Bukkit.getScheduler().runTaskTimer(AlleyPlugin.getInstance(), this::tick, 1L, 1L);
        return true;
    }

    private void createMatchContext(Profile humanProfile, Profile botProfile) {
        Queue queue = AlleyPlugin.getInstance().getService(QueueService.class).getQueues().stream()
                .filter(candidate -> candidate.getKit().equals(this.kit))
                .filter(candidate -> !candidate.isRanked() && !candidate.isDuos())
                .findFirst()
                .orElse(null);

        GameParticipant<MatchGamePlayer> human = new GameParticipant<>(
                new MatchGamePlayer(this.player.getUniqueId(), this.player.getName()));
        GameParticipant<MatchGamePlayer> computer = new GameParticipant<>(
                new MatchGamePlayer(this.bot.getUniqueId(), botProfile.getName()));

        MatchService matchService = AlleyPlugin.getInstance().getService(MatchService.class);
        Match createdMatch;
        if (this.aiMode == BotAiMode.GOMOKU) {
            createdMatch = new DefaultMatch(queue, this.kit, this.arena, false, human, computer);
        } else if (this.kit.isSettingEnabled(KitSettingBed.class)) {
            createdMatch = new BedMatch(queue, this.kit, this.arena, false, human, computer);
        } else if (this.kit.isSettingEnabled(KitSettingLives.class)) {
            createdMatch = new LivesMatch(queue, this.kit, this.arena, false, human, computer);
        } else {
            createdMatch = matchService.createMatch(queue, this.kit, this.arena, false, human, computer);
        }
        if (!(createdMatch instanceof DefaultMatch defaultMatch)) {
            throw new IllegalStateException("Bot matches require a two-participant DefaultMatch subtype, got "
                    + createdMatch.getClass().getSimpleName());
        }
        this.matchContext = defaultMatch;
        this.matchContext.setBotPlayerId(this.bot.getUniqueId());
        this.matchContext.setBotDifficultyId(this.difficulty.getId());
        this.matchContext.setAffectStatistics(false);
        this.matchContext.setTeamMatch(false);
        matchService.addMatch(this.matchContext);

        humanProfile.setState(ProfileState.PLAYING);
        humanProfile.setMatch(this.matchContext);
        botProfile.setState(ProfileState.PLAYING);
        botProfile.setMatch(this.matchContext);
    }

    private void refreshPlayerScoreboard() {
        Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
            if (!this.player.isOnline() || this.ended) return;
            AssembleService assemble = AlleyPlugin.getInstance().getService(AssembleService.class);
            assemble.removeBoard(this.player);
            assemble.createBoard(this.player);
        });
    }

    private void setupBot() {
        // Match#startMatch normally resolves the Bot through MatchGamePlayer's
        // Bukkit#getEntity fallback. Keep a defensive direct setup for the small
        // spawn-registration race on the first Bot match only.
        if (!this.matchContext.isPlayerInitialized(bot.getUniqueId())) {
            this.matchContext.setupPlayer(bot);
        }
        bot.getInventory().setArmorContents(cloneItems(kit.getArmor()));
        bot.setHealth(bot.getMaxHealth());
        bot.setFoodLevel(20);
        bot.setSaturation(5.0F);
        bot.setExhaustion(0.0F);
        bot.setGameMode(GameMode.SURVIVAL);
        bot.setInvulnerable(false);
        bot.setNoDamageTicks(0);
        bot.setWalkSpeed(0.2F);
        applyBotMovementSpeed();
        setBotSprinting(true);
        this.matchContext.applyColorKit(bot);
        selectCombatItem();
        syncBotEquipment();

        bot.setCollidable(true);
    }

    private void applyCombatSystems() {
        KnockbackManager knockbackManager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        knockbackManager.getPlayerData(bot).setServerControlled(true);
        knockbackManager.applyKnockback(player, kit);
        knockbackManager.applyKnockback(bot, kit);
        traceCombatProfile(knockbackManager);

        MatchService matchService = AlleyPlugin.getInstance().getService(MatchService.class);
        if (matchService instanceof MatchServiceImpl impl && impl.getLegacyCombatService() != null) {
            // Reconcile the exact kit state instead of retaining disabled legacy
            // settings left behind by a previous match or an early Bot setup pass.
            impl.getLegacyCombatService().removeAll(player);
            impl.getLegacyCombatService().removeAll(bot);
            impl.getLegacyCombatService().applyKit(player, kit);
            impl.getLegacyCombatService().applyKit(bot, kit);
        }
    }

    private void traceCombatProfile(KnockbackManager manager) {
        if (!this.debug) return;

        PlayerKnockbackData data = manager.getPlayerData(bot);
        KnockbackProfile profile = manager.getAppliedProfile(bot);
        if (profile == null) {
            trace("No KB profile resolved for kitProfile=" + kit.getKnockbackProfile());
            return;
        }

        trace("entityClass=" + bot.getClass().getName()
                + " match=" + matchContext.getClass().getSimpleName()
                + " kitProfile=" + kit.getKnockbackProfile()
                + " resolvedProfile=" + profile.getName()
                + " branch=" + profile.getBranch()
                + " horizontal=" + profile.getHorizontalGround() + "/" + profile.getHorizontalAir()
                + " vertical=" + profile.getVerticalGround() + "/" + profile.getVerticalAir()
                + " interactionRange=" + profile.getEntityInteractionRange()
                + " disableDownward=" + profile.isDisableDownwardKb()
                + " misplace=" + profile.isPacketMisplaceEnabled()
                + " packetDelay=" + profile.isPacketDelayEnabled()
                + ":" + profile.getPacketDelayTicks());
    }

    private void tick() {
        if (ended) return;
        if (!player.isOnline() || bot == null || nativeBot == null) {
            this.matchContext.setRatingEndReason(player.isOnline()
                    ? MatchRatingEndReason.CANCELLED : MatchRatingEndReason.FORFEIT);
            finish(false);
            return;
        }

        // Citizens can briefly report the native bot as unspawned while its
        // ServerPlayer is going through the vanilla death callback. A Lives
        // match must let that callback decrement lives and respawn the same
        // match before the session treats the NPC as gone.
        if (!nativeBot.isSpawned() && !isLivesDeathInProgress()) {
            this.matchContext.setRatingEndReason(MatchRatingEndReason.CANCELLED);
            finish(false);
            return;
        }

        ticks++;
        if (!running) {
            nativeBot.clearMovementInput();
            if (nativeBot.isSpawned()) nativeBot.tick();
            if (nativeBot.isSpawned() && (ticks <= 40 || ticks % 20 == 0)) {
                nativeBot.refreshTrackingFor(player);
            }
            tickCountdown();
            return;
        }

        if (this.bot.isDead() || isLivesDeathInProgress()) {
            nativeBot.clearMovementInput();
            return;
        }

        tickBotPlayerBridge();
        tickRunningBehavior();
        if (ended || !nativeBot.isSpawned()) return;

        // The input selected above must be present when ServerPlayer#doTick
        // runs. Ticking first delayed W/strafe by a frame and allowed W-tap to
        // clear the next frame's input before it was ever applied.
        if (nativeBot.isSpawned()) nativeBot.tick();
        AlleyPlugin.getInstance().getService(KnockbackManager.class).updateMovementState(bot);
        updateLegacyKnockbackCritWindow();
        if (ticks <= 40 || ticks % 20 == 0) nativeBot.refreshTrackingFor(player);
    }

    private boolean isLivesDeathInProgress() {
        if (!(this.matchContext instanceof LivesMatch lives)
                || lives.getState() != MatchState.RUNNING) return false;

        MatchGamePlayer botMatchPlayer = lives.getGamePlayer(this.bot);
        return botMatchPlayer != null
                && !botMatchPlayer.isEliminated()
                && (this.bot.isDead() || this.bot.getHealth() <= 0.0D || botMatchPlayer.isDead());
    }

    private void tickRunningBehavior() {
        runningTicks++;
        if (runningTicks >= timeLimitTicks) {
            this.matchContext.setRatingEndReason(MatchRatingEndReason.TIMEOUT);
            finish(false);
            return;
        }
        if (player.isDead()) {
            nativeBot.clearMovementInput();
            return;
        }
        MatchGamePlayer humanMatchPlayer = this.matchContext.getGamePlayer(this.player);
        MatchGamePlayer botMatchPlayer = this.matchContext.getGamePlayer(this.bot);
        if (this.bot.isDead() || humanMatchPlayer == null || botMatchPlayer == null
                || humanMatchPlayer.isDead() || humanMatchPlayer.isEliminated()
                || botMatchPlayer.isDead() || botMatchPlayer.isEliminated()) {
            nativeBot.clearMovementInput();
            return;
        }
        applyBotMovementSettings();
        if (isBelowArena(player)) {
            handleMovementDeath(player, EntityDamageEvent.DamageCause.VOID);
            return;
        }
        EntityDamageEvent.DamageCause botMovementDeath = getBotMovementDeathCause();
        if (botMovementDeath != null) {
            handleMovementDeath(bot, botMovementDeath);
            return;
        }

        if (this.aiMode == BotAiMode.GOMOKU) {
            nativeBot.clearMovementInput();
            if (this.gomokuGame != null) this.gomokuGame.tick();
            return;
        }

        recordAimSnapshot();
        tickLegacyKnockbackReaction();

        tickBotBlockHit();
        if (pauseForOpponent()) {
            if (this.blockHitActive) return;
            tickPausedOpponentActions();
            return;
        }
        tickPendingAttack();
        if (this.blockHitActive) {
            updateNavigation();
            return;
        }

        if (this.goldenAppleSlot >= 0) {
            tickGoldenAppleUse();
            return;
        }

        if (needsPriorityHealing()) {
            interruptForPriorityHealing();
            if (tryGoldenApple()) return;
            if (this.aiMode == BotAiMode.POTPVP && tryHeal()) return;
        }

        if (this.buffPotionSlot >= 0) {
            tickBuffPotionUse();
            return;
        }
        if (!this.openingPotionsConsumed) {
            if (this.runningTicks < OPENING_BUFF_DELAY_TICKS) {
                nativeBot.clearMovementInput();
                return;
            }
            if (beginBuffPotionUse()) return;
        } else if (this.ticks >= this.nextBuffPotionCheckTick) {
            if (beginBuffPotionUse()) return;
        }
        if (this.foodSlot >= 0) {
            tickFoodUse();
            return;
        }
        if (this.aiMode == BotAiMode.POTPVP) {
            if (tryHeal()) return;
        }
        if (this.aiMode == BotAiMode.BUILDUHC && tryExtinguishFire()) return;
        if (beginFoodUse()) return;
        if (this.aiMode == BotAiMode.POTPVP) {
            if (tryDebuffPotion()) return;
        }
        if (this.aiMode == BotAiMode.BUILDUHC) {
            if (tryBuildUhcAction()) return;
        }
        updateNavigation();
        tryAttack();
    }

    private void applyBotMovementSettings() {
        if (kit.isSettingEnabled(KitSettingDisableSwimmingImpl.class)
                && (bot.isSwimming() || bot.getPose() == Pose.SWIMMING)) {
            bot.setSwimming(false);
            bot.setPose(Pose.STANDING, true);
        }
    }

    private EntityDamageEvent.DamageCause getBotMovementDeathCause() {
        if ((kit.isSettingEnabled(KitSettingSumo.class)
                || kit.isSettingEnabled(KitSettingSpleef.class))
                && bot.getLocation().getBlock().getType() == Material.WATER) {
            return EntityDamageEvent.DamageCause.CUSTOM;
        }
        if (arena instanceof StandAloneArena standalone
                && kit.isSettingEnabled(KitSettingVoidDeathImpl.class)
                && bot.getLocation().getY() <= standalone.getVoidLevel()) {
            return EntityDamageEvent.DamageCause.VOID;
        }
        return isBelowArena(bot) ? EntityDamageEvent.DamageCause.VOID : null;
    }

    private void handleMovementDeath(Player victim, EntityDamageEvent.DamageCause cause) {
        handleScriptedDeath(victim, cause);
    }

    public void handleScriptedDeath(Player victim, EntityDamageEvent.DamageCause cause) {
        if (this.matchContext instanceof LivesMatch) {
            if (!Bukkit.isPrimaryThread()) {
                Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(),
                        () -> handleScriptedDeath(victim, cause));
                return;
            }
            MatchListener.dispatchSyntheticDeath(victim, null, cause);
        } else {
            finish(victim.getUniqueId().equals(getBotId()));
        }
    }

    /** Supplies movement-state tracking and pending KB velocity delivery. */
    private void tickBotPlayerBridge() {
        KnockbackManager manager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        manager.updateMovementState(bot);

        PlayerKnockbackData data = manager.getPlayerData(bot);
        long pendingNativeTick = data.getPendingNativeProjectileVelocityTick();
        boolean nativeProjectilePending = pendingNativeTick != Long.MIN_VALUE
                && manager.getCurrentTick() >= pendingNativeTick
                && manager.getCurrentTick() - pendingNativeTick <= 1L;

        // deliverPendingKnockback is the Bot's real delivery path: a synthetic
        // player has no client, so the velocity event alone never moves it.
        // It applies the vector exactly once.
        Vector applied = manager.deliverPendingKnockback(bot);
        if (applied != null) {
            handleKnockbackApplied(applied, "bot-tick");
        } else if (nativeProjectilePending) {
            Vector nativeVelocity = bot.getVelocity();
            if (nativeVelocity.getY() < 0.0D) {
                KnockbackProfile profile = manager.getAppliedProfile(bot);
                if (profile != null && profile.isDisableDownwardKb()) {
                    nativeVelocity = nativeVelocity.clone().setY(0.0D);
                    bot.setVelocity(nativeVelocity);
                }
            }
            handleKnockbackApplied(nativeVelocity, "bot-tick-native");
        }
    }

    public void handleKnockbackApplied(Vector velocity, String source) {
        if (this.ended || this.bot == null) return;

        PlayerKnockbackData data = AlleyPlugin.getInstance().getService(KnockbackManager.class)
                .getPlayerData(bot);
        if (usesLegacyBotMovement() && velocity != null
                && velocity.getX() * velocity.getX() + velocity.getZ() * velocity.getZ() > 1.0E-4D) {
            handleAcceptedBotKnockback();
        }
        if (usesLegacyBotMovement() && velocity != null
                && velocity.getY() >= LEGACY_CRIT_MIN_UPWARD_KB) {
            // A client only perceives its own upward knockback after the network
            // round trip, so the airborne crit window is armed with the same delay.
            this.legacyCritArmedAtTick = this.ticks + difficulty.getLatencyTicks();
            this.legacyCritWindowUntilTick = this.legacyCritArmedAtTick + LEGACY_CRIT_WINDOW_TICKS;
            this.legacyCritReadyAtTick = Integer.MIN_VALUE;
            this.legacyCritAttackReady = false;
            this.legacyCritRolled = false;
        }
        if (this.debug) {
            trace("KB applied via " + source + " profile=" + data.getProfileName()
                    + " ground=" + bot.isOnGround() + " velocity=" + formatVector(velocity));
        }
    }

    public void handleKnockbackMiss(String source, Vector nativeVelocity) {
        if (!this.debug || this.bot == null) return;

        PlayerKnockbackData data = AlleyPlugin.getInstance().getService(KnockbackManager.class)
                .getPlayerData(bot);
        trace("KB bridge miss via " + source + " profile=" + data.getProfileName()
                + " pending=" + (data.getVelocity() == null
                ? "null" : formatVector(data.getVelocity()))
                + " nativeMarker=" + data.getPendingNativeProjectileVelocityTick()
                + " native=" + formatVector(nativeVelocity));
    }

    public void handleAcceptedBotKnockback() {
        if (this.ended || this.bot == null || !usesLegacyBotMovement()) return;
        this.lastBotDamagedTick = this.ticks;
        if (this.lastLegacyKnockbackRecoveryTick != Integer.MIN_VALUE
                && this.ticks - this.lastLegacyKnockbackRecoveryTick <= 1) return;

        this.lastLegacyKnockbackRecoveryTick = this.ticks;
        int latency = difficulty.getLatencyTicks();
        if (latency <= 0) {
            applyLegacyKnockbackRecovery();
            return;
        }
        // Keep the earliest scheduled flinch; a second hit must not postpone it.
        if (this.legacyKnockbackReactionAtTick == Integer.MIN_VALUE
                || this.legacyKnockbackReactionAtTick <= this.ticks) {
            this.legacyKnockbackReactionAtTick = this.ticks + latency;
        }
    }

    private void applyLegacyKnockbackRecovery() {
        this.legacyKnockbackReactionAtTick = Integer.MIN_VALUE;
        this.legacyKnockbackRecoveryJitter =
                ThreadLocalRandom.current().nextDouble(0.75D, 1.25D);
        beginLegacyMovementRecovery(true, true);
    }

    private void tickLegacyKnockbackReaction() {
        if (!usesLegacyBotMovement()) return;
        if (this.legacyKnockbackReactionAtTick == Integer.MIN_VALUE
                || this.ticks < this.legacyKnockbackReactionAtTick) return;
        applyLegacyKnockbackRecovery();
    }

    private void tickCountdown() {
        if (this.bot != null && this.botSpawnLocation != null) {
            this.bot.setVelocity(new Vector());
            this.bot.setFallDistance(0.0F);
            if (!this.bot.getWorld().equals(this.botSpawnLocation.getWorld())
                    || this.bot.getLocation().distanceSquared(this.botSpawnLocation) > 0.01D) {
                this.bot.teleport(this.botSpawnLocation);
            }
        }
        if (this.matchContext == null || this.matchContext.getState() != MatchState.RUNNING) return;

        running = true;
        this.runningTicks = 0;
        this.aimHistory.clear();
        this.attackProgress = 0.0D;
        this.attackRatePerTick = 0.0D;
        this.pendingAttackTick = -1;
        this.pendingBlockHitStartTick = -1;
        this.legacyKnockbackReactionAtTick = Integer.MIN_VALUE;
        this.wTapReleaseUntilTick = 0;
        this.pendingWTapStartTick = -1;
        this.lastWTapTick = Integer.MIN_VALUE;
        this.wtapReArmPending = false;
        this.wtapAppliedThisSwing = false;
        this.lastBotDamagedTick = Integer.MIN_VALUE;
        bot.teleport(this.botSpawnLocation);
        bot.setVelocity(new Vector());
        bot.setFallDistance(0.0F);
        bot.setGravity(true);
        bot.setInvulnerable(false);
        bot.setNoDamageTicks(0);
        player.setWalkSpeed(originalWalkSpeed <= 0.0F ? 0.2F : originalWalkSpeed);
        if (this.aiMode == BotAiMode.GOMOKU) {
            this.gomokuGame = new BotGomokuGame(this);
            this.gomokuGame.start();
        } else {
            applyCombatSystems();
            nativeBot.refreshTrackingFor(player);
            syncBotEquipment();
        }
    }

    private boolean beginBuffPotionUse() {
        if (this.aiMode == BotAiMode.GOMOKU) return false;
        this.openingPotionsConsumed = true;
        this.nextBuffPotionCheckTick = this.ticks + BUFF_POTION_CHECK_INTERVAL_TICKS;

        ItemStack[] contents = bot.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType() != Material.POTION) continue;

            List<PotionEffect> effects = PotionUtil.getPotionEffects(item);
            if (effects.isEmpty() || effects.stream().anyMatch(effect -> !isOpeningBuff(effect))) continue;
            if (!canRefreshPotionEffects(effects)) continue;

            this.buffPotionSlot = holdItem(slot);
            this.buffPotionFinishTick = this.ticks + BUFF_POTION_USE_TICKS;
            this.buffPotionEffects = List.copyOf(effects);
            dropBotSprint();
            setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
            startUsingHeldItem(BUFF_POTION_USE_TICKS);
            bot.updateInventory();
            return true;
        }
        return false;
    }

    private void tickBuffPotionUse() {
        ItemStack heldItem = bot.getInventory().getItem(this.buffPotionSlot);
        if (heldItem == null || !isPotionItem(heldItem.getType())) {
            finishBuffPotionUse(false);
            return;
        }

        dropBotSprint();
        setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
        if (this.ticks < this.buffPotionFinishTick) {
            keepUsingHeldItem(Math.min(BUFF_POTION_USE_TICKS,
                    this.buffPotionFinishTick - this.ticks + 1));
            return;
        }
        finishBuffPotionUse(true);
    }

    private void finishBuffPotionUse(boolean completeUse) {
        boolean completedNatively = completeUse && bot.hasActiveItem();
        if (completedNatively) bot.completeUsingActiveItem();
        stopUsingHeldItem();
        if (completeUse && !completedNatively) {
            this.buffPotionEffects.forEach(effect -> bot.addPotionEffect(effect, true));
            consumeOne(this.buffPotionSlot);
            bot.getWorld().playSound(bot.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1.0F, 1.0F);
        }
        this.buffPotionSlot = -1;
        this.buffPotionFinishTick = 0;
        this.buffPotionEffects = List.of();
        this.nextBuffPotionCheckTick = this.ticks + 1;
        syncHeldItem();
        bot.updateInventory();
        selectCombatItem();
        restoreCombatNavigation();
    }

    private boolean canRefreshPotionEffects(List<PotionEffect> effects) {
        for (PotionEffect effect : effects) {
            PotionEffect active = bot.getPotionEffect(effect.getType());
            if (active == null) continue;
            if (active.getDuration() == PotionEffect.INFINITE_DURATION
                    || active.getDuration() > BUFF_POTION_REFRESH_WINDOW_TICKS) return false;
        }
        return true;
    }

    private boolean isPotionItem(Material material) {
        return material == Material.POTION
                || material == Material.SPLASH_POTION
                || material == Material.LINGERING_POTION;
    }

    private boolean isOpeningBuff(PotionEffect effect) {
        return switch (effect.getType().getKey().getKey()) {
            case "speed", "haste", "strength", "jump_boost", "regeneration", "resistance", "fire_resistance",
                    "water_breathing", "invisibility", "night_vision", "health_boost", "absorption",
                    "saturation", "luck", "slow_falling", "conduit_power", "dolphins_grace",
                    "hero_of_the_village" -> true;
            default -> false;
        };
    }

    private boolean pauseForOpponent() {
        boolean shouldPause = !difficulty.isTryhard()
                && (service.isInventoryOpen(player) || isOpponentConsuming() || isOpponentFacingAway());
        if (!shouldPause) {
            if (this.pausedForOpponent) {
                this.pausedForOpponent = false;
                selectCombatItem();
                restoreCombatNavigation();
            }
            return false;
        }

        if (!this.pausedForOpponent) {
            this.pausedForOpponent = true;
            interruptForOpponentPause();
        }
        // Pausing is not a deliberate W-tap reset; never let it arm the extra.
        dropBotSprint();
        nativeBot.clearMovementInput();
        return true;
    }

    /**
     * A non-tryhard Bot does not pursue or attack a disengaged opponent, but it
     * can still perform the same self-maintenance actions available to a player.
     */
    private void tickPausedOpponentActions() {
        if (this.goldenAppleSlot >= 0) {
            tickGoldenAppleUse();
            return;
        }
        if (this.buffPotionSlot >= 0) {
            tickBuffPotionUse();
            return;
        }
        if (this.foodSlot >= 0) {
            tickFoodUse();
            return;
        }
        if (needsPriorityHealing() && tryGoldenApple()) return;
        if (!this.openingPotionsConsumed) {
            if (beginBuffPotionUse()) return;
        } else if (this.ticks >= this.nextBuffPotionCheckTick && beginBuffPotionUse()) {
            return;
        }
        beginFoodUse();
    }

    private boolean isOpponentConsuming() {
        if (!player.hasActiveItem()) return false;
        ItemStack activeItem = player.getActiveItem();
        if (activeItem.isEmpty()) return false;

        Consumable consumable = activeItem.getData(DataComponentTypes.CONSUMABLE);
        if (consumable == null) return false;
        return consumable.animation() == ItemUseAnimation.EAT
                || consumable.animation() == ItemUseAnimation.DRINK;
    }

    private boolean isOpponentFacingAway() {
        Vector look = player.getLocation().getDirection().setY(0.0D);
        Vector towardBot = bot.getLocation().toVector()
                .subtract(player.getLocation().toVector()).setY(0.0D);
        if (look.lengthSquared() < 1.0E-8D || towardBot.lengthSquared() < 1.0E-8D) return false;
        return look.normalize().dot(towardBot.normalize()) < 0.0D;
    }

    private void interruptForOpponentPause() {
        this.pendingAttackTick = -1;
        this.pendingBlockHitStartTick = -1;
        if (this.healingPotionSlot >= 0 || this.healingRecoveryTick > 0) cancelHealingAction();
        if (this.bowSlot >= 0) finishBowCharge(false);
        if (this.buildingSlot >= 0) clearBlockPlacement();
        if (this.activeRodProjectile != null) {
            if (this.activeRodProjectile.isValid()) this.activeRodProjectile.remove();
            this.activeRodProjectile = null;
        }
        this.holdingRod = false;
        this.rodWeaponReturnTick = 0;
        this.attackProgress = 0.0D;
        if (!hasPausedOpponentConsumableAction() && !this.blockHitActive) {
            stopUsingHeldItem();
            selectCombatItem();
        }
    }

    private boolean hasPausedOpponentConsumableAction() {
        return this.goldenAppleSlot >= 0 || this.foodSlot >= 0 || this.buffPotionSlot >= 0;
    }

    private void updateNavigation() {
        Location target = getAimTarget();
        faceTarget(target);
        beginScheduledWTap();
        if (isWTapReleasing()) {
            // A W-tap is a 1-3 tick W release. The sprint stop was already issued
            // by confirmBotAttack, so do not touch the tracker here: dropping it
            // again would clear the pending STOP and erase the W-tap itself.
            if (usesLegacyBotMovement()) {
                this.legacyForwardInput = 0.0D;
                this.legacyStrafeInput = approach(
                        this.legacyStrafeInput, 0.0D, this.legacyStrafeRecoveryStep);
            }
            nativeBot.clearMovementInput();
            return;
        }
        if (difficulty.isStrafe() && ticks % 16 == 0) strafeDirection *= -1.0D;
        double strafe = difficulty.isStrafe()
                && bot.getLocation().distanceSquared(player.getLocation()) < 25.0D
                ? strafeDirection : 0.0D;

        if (usesLegacyBotMovement()) {
            updateLegacyNavigation(player.getLocation(), strafe);
            return;
        }

        setBotSprinting(true);
        nativeBot.moveToward(player.getLocation(), getCombatMovementSpeed(), difficulty.getCombatDistance(), strafe);
    }

    private void updateLegacyNavigation(Location target, double desiredStrafe) {
        initializeLegacyMovement();

        if (this.ticks < this.legacyInputRecoveryTick) {
            // A human releases W gradually after being hit; do not snap the input
            // to the configured floor in a single tick.
            double releaseStep = Math.max(0.05D,
                    (1.0D - this.legacyKnockbackInputTarget) / LEGACY_KB_INPUT_RELEASE_TICKS);
            this.legacyForwardInput = approach(
                    this.legacyForwardInput, this.legacyKnockbackInputTarget, releaseStep);
            this.legacyStrafeInput = approach(this.legacyStrafeInput, 0.0D,
                    this.legacyStrafeRecoveryStep * this.legacyKnockbackRecoveryJitter);
        } else {
            this.legacyForwardInput = approach(this.legacyForwardInput, 1.0D,
                    this.legacyInputRecoveryStep * this.legacyKnockbackRecoveryJitter);
            this.legacyStrafeInput = approach(this.legacyStrafeInput, desiredStrafe,
                    this.legacyStrafeRecoveryStep * this.legacyKnockbackRecoveryJitter);
        }

        Vector offset = target.toVector().subtract(bot.getLocation().toVector()).setY(0.0D);
        boolean movingForward = offset.lengthSquared()
                >= difficulty.getCombatDistance() * difficulty.getCombatDistance();
        boolean canSprint = movingForward && !this.blockHitActive
                && this.ticks >= this.legacySprintResumeTick
                && this.legacyForwardInput >= 0.8D;

        if (canSprint) {
            if (!bot.isSprinting()) rearmBotSprint();
        } else if (movingForward) {
            // Keep the tracker untouched when sprint is already off: a pending
            // W-tap lives in exactly that state and must not be cleared here.
            if (bot.isSprinting()) dropBotSprint();
        } else if (bot.isSprinting()) {
            // Moving backwards drops sprint on the 1.8 client.
            dropBotSprint();
            this.legacySprintResumeTick = Math.max(this.legacySprintResumeTick,
                    this.ticks + this.legacySprintRestartDelayTicks);
        }

        // Preserve the block-hit slowdown during ordinary movement. Once a hit
        // starts the Legacy knockback input-recovery window, let its reduced W
        // input pass through instead of replacing it with full forward input.
        double forwardInput = this.blockHitActive && this.ticks >= this.legacyInputRecoveryTick
                ? 1.0D : this.legacyForwardInput;
        nativeBot.moveToward(target, forwardInput * this.blockHitMovementScale,
                difficulty.getCombatDistance(), this.legacyStrafeInput * this.blockHitMovementScale);
    }

    private void setNavigationSpeed(double speedModifier) {
        if (nativeBot != null) nativeBot.scaleMovementInput(speedModifier);
    }

    private void restoreCombatNavigation() {
        if (nativeBot == null || !nativeBot.isSpawned()) return;
        // During a W-tap release, leave the tracker alone so its pending STOP
        // survives and the tap can still be credited.
        if (this.pausedForOpponent || isWTapReleasing()) return;
        if (usesLegacyBotMovement()) {
            beginLegacyMovementRecovery(false, false);
            return;
        }
        setBotSprinting(true);
    }

    private void initializeLegacyMovement() {
        if (this.legacyMovementInitialized) return;
        this.legacyMovementInitialized = true;
        this.legacyForwardInput = this.legacyKnockbackInputScale;
        this.legacyStrafeInput = 0.0D;
        this.legacyInputRecoveryTick = this.ticks + this.legacyKnockbackInputDelayTicks;
        this.legacySprintResumeTick = this.ticks + this.legacySprintRestartDelayTicks;
        // First Legacy tick: a 1.8 client starts the match not sprinting, so
        // this is a real STOP rather than a forced one, but it must not leave a
        // pending-stop marker that later credits a W-tap.
        dropBotSprint();
    }

    private void beginLegacyMovementRecovery(boolean reduceInput, boolean knockbackFlinch) {
        if (!usesLegacyBotMovement()) return;
        initializeLegacyMovement();

        if (reduceInput) {
            this.legacyKnockbackInputTarget = this.legacyKnockbackInputScale;
            this.legacyKnockbackReleaseUntilTick = this.ticks + LEGACY_KB_INPUT_RELEASE_TICKS;
            this.legacyInputRecoveryTick = Math.max(this.legacyInputRecoveryTick,
                    this.legacyKnockbackReleaseUntilTick + this.legacyKnockbackInputDelayTicks);
        }
        this.legacySprintResumeTick = Math.max(this.legacySprintResumeTick,
                this.ticks + this.legacySprintRestartDelayTicks + difficulty.getLatencyTicks());
        if (knockbackFlinch) {
            this.lastBotDamagedTick = this.ticks;
            // Taking damage does not clear the sprint key in 1.8; only the
            // movement input is reduced. Leave the sprint tracker untouched so
            // this hit cannot open a pending W-tap stop.
            return;
        }
        // The Bot's own attack: 1.8 clears sprint locally, so the client has to
        // re-send START_SPRINTING. Dropping the pending marker here means the
        // restart below re-earns the sprint bonus without ever being read as a
        // deliberate W-tap. Re-arming it on the same tick made every click a
        // sprint hit and knocked targets much farther than a real player at the
        // same CPS.
        this.wtapReArmPending = false;
        dropBotSprint();
    }

    private boolean usesLegacyBotMovement() {
        return AlleyPlugin.getInstance().getService(KnockbackManager.class).usesLegacyCombat(kit);
    }

    private double approach(double current, double target, double maximumStep) {
        if (current < target) return Math.min(target, current + maximumStep);
        if (current > target) return Math.max(target, current - maximumStep);
        return target;
    }

    /**
     * Mirrors the Bot pressing/releasing its sprint key. A release here is a
     * deliberate client STOP, which is exactly what the W-tap tracker needs.
     * Forced stops (knockback, block-hit, consumables) must use
     * {@link #dropBotSprint()} instead so they never masquerade as a W-tap.
     */
    private void setBotSprinting(boolean sprinting) {
        bot.setSprinting(sprinting);
        AlleyPlugin.getInstance().getService(KnockbackManager.class)
                .updateSyntheticLegacySprint(bot, sprinting);
    }

    /**
     * Drops sprint without opening a W-tap window. Only a deliberate
     * STOP -> START must be able to grant the W-tap extra, so forced stops
     * (knockback recovery, block-hit, backing up, its own attack) use this.
     */
    private void dropBotSprint() {
        // Any forced stop invalidates a W-tap that has not been credited yet.
        this.wtapReArmPending = false;
        bot.setSprinting(false);
        AlleyPlugin.getInstance().getService(KnockbackManager.class)
                .dropSyntheticLegacySprint(bot);
    }

    /**
     * Restores sprint after the Bot's own hit. The stop above dropped the
     * synthetic client's sprint, so this is a real false -> true transition: a
     * 1.8 client re-sends START_SPRINTING here, which re-earns the sprint
     * knockback bonus but never the deliberate W-tap extra. Delaying it by the
     * sprint restart ticks keeps the per-click 0.6 motion cut meaningful, just
     * like a real player who has to re-accelerate after every click.
     */
    private void rearmBotSprint() {
        bot.setSprinting(true);
        KnockbackManager manager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        if (this.wtapReArmPending) {
            // Deliberate STOP -> START: this one may arm the W-tap extra.
            this.wtapReArmPending = false;
            manager.forceSyntheticLegacySprintStart(bot);
        } else {
            // Automatic re-sprint after a forced stop. It re-earns the sprint
            // knockback bonus, but never the W-tap extra.
            manager.restartSyntheticLegacySprint(bot);
        }
    }

    private double getCombatMovementSpeed() {
        return 1.0D;
    }

    private void applyBotMovementSpeed() {
        AttributeInstance movement = bot.getAttribute(Attribute.MOVEMENT_SPEED);
        if (movement == null) return;

        movement.setBaseValue(0.1D * difficulty.getMovementSpeed());
    }

    private void tryAttack() {
        tickAttackCadence();
        if (this.pendingAttackTick >= 0) return;
        if (this.ticks < this.itemSwitchReadyTick) return;

        // Do not spend a click while the opponent is out of swing range: a real
        // player only starts clicking once the target is actually in front of
        // them. Range is re-checked again after the latency delay.
        if (!isWithinRange(difficulty.getSwingRange()) || !hasClearLineOfSight()) return;

        boolean criticalRetry = this.legacyCritAttackReady
                && this.ticks >= this.legacyCritReadyAtTick;
        if (!criticalRetry) {
            if (this.attackProgress < 1.0D) return;
            consumeAttackClick();
        }

        if (!this.isHoldingMeleeWeapon()) return;
        if (ThreadLocalRandom.current().nextDouble() < difficulty.getMisclickChance()) {
            scheduleAttack(0.0D, true, criticalRetry);
            return;
        }

        double attackReach = rollAttackReach();
        if (!isWithinRange(attackReach) || !isTargetInView(attackReach)) {
            scheduleAttack(0.0D, true, criticalRetry);
            return;
        }
        scheduleAttack(attackReach, false, criticalRetry);
    }

    private void tickAttackCadence() {
        if (this.attackRatePerTick <= 0.0D) {
            this.attackRatePerTick = sampleAttackRate();
        }
        this.attackProgress = Math.min(1.0D, this.attackProgress + this.attackRatePerTick);
    }

    private double sampleAttackRate() {
        double cps = difficulty.getCps();
        double jitter = difficulty.getClickJitter();
        if (jitter > 0.0D) {
            cps *= 1.0D + ThreadLocalRandom.current().nextDouble(-jitter, jitter);
        }
        cps = clamp(cps, 1.0D, 20.0D);
        return cps / 20.0D;
    }

    private void consumeAttackClick() {
        this.attackProgress = 0.0D;
        this.attackRatePerTick = sampleAttackRate();
    }

    private void scheduleAttack(double reach, boolean swingOnly, boolean criticalRetry) {
        int latency = Math.max(0, difficulty.getLatencyTicks());
        this.pendingAttackReach = reach;
        this.pendingAttackSwingOnly = swingOnly;
        this.pendingAttackCritical = criticalRetry;
        this.pendingAttackTick = this.ticks + latency;
        if (latency <= 0) tickPendingAttack();
    }

    /**
     * Executes a click only after the simulated one-way latency. At that point the
     * server re-validates the target, so a moving opponent can make the delayed
     * click miss, just like a real high-ping client.
     */
    private void tickPendingAttack() {
        if (this.pendingAttackTick < 0 || this.ticks < this.pendingAttackTick) return;

        double reach = this.pendingAttackReach;
        boolean swingOnly = this.pendingAttackSwingOnly;
        boolean criticalRetry = this.pendingAttackCritical;
        this.pendingAttackTick = -1;
        this.pendingAttackSwingOnly = false;
        this.pendingAttackCritical = false;

        if (this.ended || this.bot == null || !this.bot.isValid() || this.bot.isDead()) return;

        // A hotbar switch that happened during the latency window invalidates
        // the click: the client would have attacked with the new item.
        boolean canAttack = !swingOnly
                && this.ticks >= this.itemSwitchReadyTick
                && isHoldingMeleeWeapon()
                && isWithinRange(reach)
                && hasClearLineOfSight()
                && isTargetInView(reach);
        if (!canAttack) {
            this.bot.swingMainHand();
            if (criticalRetry) this.legacyCritAttackReady = false;
            return;
        }
        attackAsPlayer();
        if (criticalRetry) this.legacyCritAttackReady = false;
    }

    private boolean isHoldingMeleeWeapon() {
        Material material = this.bot.getInventory().getItemInMainHand().getType();
        if (material.isAir()) return true;
        String name = material.name();
        return name.endsWith("_SWORD") || name.endsWith("_AXE");
    }

    /**
     * Runs after the Bot's native physics tick. This intentionally observes the
     * real fall distance/vertical velocity that the Legacy crit listener will
     * read on the next attack, rather than synthesizing either value.
     */
    private void updateLegacyKnockbackCritWindow() {
        if (!usesLegacyBotMovement()) return;
        if (this.legacyCritArmedAtTick == Integer.MIN_VALUE) return;
        if (this.ticks < this.legacyCritArmedAtTick) return;

        if (this.ticks > this.legacyCritWindowUntilTick || bot.isOnGround()
                || bot.isInWater() || bot.isClimbing()) {
            this.legacyCritWindowUntilTick = 0;
            this.legacyCritArmedAtTick = Integer.MIN_VALUE;
            this.legacyCritReadyAtTick = Integer.MIN_VALUE;
            this.legacyCritAttackReady = false;
            this.legacyCritRolled = false;
            return;
        }

        if (this.legacyCritRolled) return;
        Vector velocity = bot.getVelocity();
        if (velocity.getY() < 0.0D && bot.getFallDistance() > 0.0F) {
            // Roll once per knockback window: a human does not land every crit.
            this.legacyCritRolled = true;
            if (ThreadLocalRandom.current().nextDouble() < difficulty.getCritChance()) {
                this.legacyCritReadyAtTick = this.ticks
                        + ThreadLocalRandom.current().nextInt(0, 2);
                this.legacyCritAttackReady = true;
            }
        }
    }

    private void attackAsPlayer() {
        KnockbackManager manager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        PlayerKnockbackData data = manager.getPlayerData(bot);
        int attempt = this.debug ? ++this.attackAttemptSequence : 0;
        KnockbackProfile knockbackProfile = manager.getAppliedProfile(bot);
        boolean hasKnockbackEnchant = bot.getInventory().getItemInMainHand()
                .getEnchantmentLevel(Enchantment.KNOCKBACK) > 0;
        boolean applyLegacySlowdown = manager.isLegacyKnockback(bot)
                && knockbackProfile != null
                && (manager.hasLegacySprintKnockback(bot) || hasKnockbackEnchant);
        Vector velocityBeforeAttack = applyLegacySlowdown ? bot.getVelocity().clone() : null;
        boolean selectedCritical = ThreadLocalRandom.current().nextDouble() < difficulty.getCritChance()
                && isCriticalPosition();
        // W-tap is a Legacy-only mechanic: it grants the 1_8 profile's wtap_extra
        // through LegacySprintTracker, so other branches must not stutter for it.
        boolean useWTap = manager.isLegacyKnockback(bot)
                && difficulty.isWTap() && isInActiveTrade()
                && ThreadLocalRandom.current().nextDouble() < difficulty.getWTapRate();
        this.pendingWTap = useWTap;
        this.attackAcceptedThisSwing = false;
        this.wtapAppliedThisSwing = false;

        data.setServerSideHit(true);
        bot.setMetadata(BOT_CRITICAL_METADATA,
                new org.bukkit.metadata.FixedMetadataValue(AlleyPlugin.getInstance(), selectedCritical));
        try {
            nativeBot.attack(player);
        } finally {
            data.setServerSideHit(false);
            bot.removeMetadata(BOT_CRITICAL_METADATA, AlleyPlugin.getInstance());
        }
        // Entity damage events raised by ServerPlayer#attack are synchronous.
        // A marker left behind here belongs to a failed swing, not a later hit.
        boolean accepted = this.attackAcceptedThisSwing;
        this.pendingWTap = false;
        if (manager.isMinemenClubKnockback(bot)) finishBotBlockHit();
        if (velocityBeforeAttack != null) {
            // A ServerPlayer already received the engine's vanilla 0.6 attacker
            // cut when i > 0. The old code multiplied by the profile value on
            // top of that, so each click cost 0.36 of the Bot's motion and it
            // crawled. Detect whether the engine actually cut, and only then
            // normalise the result to exactly before * configured.
            Vector current = bot.getVelocity();
            double beforeHorizontal = Math.hypot(
                    velocityBeforeAttack.getX(), velocityBeforeAttack.getZ());
            double currentHorizontal = Math.hypot(current.getX(), current.getZ());
            boolean engineCut = beforeHorizontal > 1.0E-6D
                    && currentHorizontal > 1.0E-6D
                    && currentHorizontal < beforeHorizontal * 0.995D;
            if (engineCut) {
                double target = beforeHorizontal
                        * knockbackProfile.getLegacyAttackerHorizontalSlowdown();
                if (Math.abs(currentHorizontal - target) > 1.0E-4D) {
                    double scale = target / currentHorizontal;
                    bot.setVelocity(new Vector(
                            current.getX() * scale, current.getY(), current.getZ() * scale));
                }
            }
        }
        // W-tap and block-hit are mutually exclusive: releasing W and slowing the
        // Bot to the block-hit movement scale at the same time used to stack into
        // an almost stationary Bot in the middle of the path.
        if (accepted && !this.wtapAppliedThisSwing && this.pendingWTapStartTick < 0
                && shouldStartBlockHit()) {
            scheduleBotBlockHit();
        }
        if (!this.wtapAppliedThisSwing && !ended) {
            if (usesLegacyBotMovement()) {
                // 1.8 halves the attacker's motion and clears sprint only when
                // the hit was accepted and i > 0. A rejected click (hurt window)
                // leaves sprint and eligibility intact.
                if (accepted && applyLegacySlowdown) beginLegacyMovementRecovery(false, false);
            } else {
                rearmBotSprint();
            }
        }
        verifyAttackAttempt(attempt, data);
    }

    private boolean isCriticalPosition() {
        return bot.getFallDistance() > 0.0F
                && !bot.isOnGround()
                && !bot.isClimbing()
                && !bot.isInWater()
                && !bot.hasPotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS)
                && bot.getVehicle() == null;
    }

    public static Boolean getCriticalOverride(Player player) {
        return player.getMetadata(BOT_CRITICAL_METADATA).stream()
                .filter(metadata -> metadata.getOwningPlugin() == AlleyPlugin.getInstance())
                .map(org.bukkit.metadata.MetadataValue::asBoolean)
                .findFirst()
                .orElse(null);
    }

    public void confirmBotAttack() {
        if (this.debug) this.acceptedAttackSequence = this.attackAttemptSequence;
        boolean requestedWTap = this.pendingWTap;
        this.pendingWTap = false;
        this.attackAcceptedThisSwing = true;
        if (!requestedWTap || ended || bot == null || nativeBot == null) return;
        if (!isInActiveTrade()) return;
        if (this.blockHitActive || this.pendingBlockHitStartTick >= 0) return;
        if (this.lastWTapTick != Integer.MIN_VALUE
                && this.ticks - this.lastWTapTick < WTAP_MIN_INTERVAL_TICKS) return;
        if (this.pendingWTapStartTick >= 0) return;

        // Reaction time is the delay before the tap. The release itself stays a
        // short two-tick stop so a slower configured reaction does not freeze the Bot.
        int reactionTicks = (difficulty.getWTapReactionTimeMs() + 49) / 50;
        this.pendingWTapStartTick = this.ticks + reactionTicks;
        if (reactionTicks == 0) beginScheduledWTap();
    }

    private void beginScheduledWTap() {
        if (this.pendingWTapStartTick < 0 || this.ticks < this.pendingWTapStartTick) return;
        this.pendingWTapStartTick = -1;
        if (this.blockHitActive || this.pendingBlockHitStartTick >= 0 || ended) return;

        this.lastWTapTick = this.ticks;
        this.wtapAppliedThisSwing = true;
        this.wtapReArmPending = true;
        this.wTapReleaseUntilTick = this.ticks + WTAP_RELEASE_TICKS;
        setBotSprinting(false);
        if (usesLegacyBotMovement()) {
            initializeLegacyMovement();
            this.legacyForwardInput = 0.0D;
            this.legacyStrafeInput = 0.0D;
            this.legacySprintResumeTick = Math.max(this.legacySprintResumeTick,
                    this.ticks + this.legacySprintRestartDelayTicks);
        }
        nativeBot.clearMovementInput();
    }

    /**
     * A W-tap only makes sense inside an actual trade: the Bot was hit recently
     * or the opponent is close enough to hit back. Sprint-resetting in open
     * space just makes the Bot stutter without changing the knockback.
     */
    private boolean isInActiveTrade() {
        if (this.lastBotDamagedTick != Integer.MIN_VALUE
                && this.ticks - this.lastBotDamagedTick <= TRADE_WINDOW_TICKS) {
            return true;
        }
        double distanceSquared = bot.getLocation().distanceSquared(player.getLocation());
        return distanceSquared <= TRADE_DISTANCE_SQUARED && isOpponentFacingBot();
    }

    private boolean isOpponentFacingBot() {
        Vector look = player.getLocation().getDirection().setY(0.0D);
        Vector towardBot = bot.getLocation().toVector()
                .subtract(player.getLocation().toVector()).setY(0.0D);
        if (look.lengthSquared() < 1.0E-8D || towardBot.lengthSquared() < 1.0E-8D) return false;
        return look.normalize().dot(towardBot.normalize()) > 0.35D;
    }

    private boolean isWTapReleasing() {
        return this.ticks < this.wTapReleaseUntilTick;
    }

    private double rollAttackReach() {
        double minimum = difficulty.getMinReach();
        double maximum = difficulty.getMaxReach();
        if (maximum - minimum < 1.0E-6D) return maximum;
        // Triangular distribution with its mode at the minimum: most clicks land
        // close and only a few reach the configured maximum.
        double first = ThreadLocalRandom.current().nextDouble();
        double second = ThreadLocalRandom.current().nextDouble();
        return minimum + (maximum - minimum) * Math.min(first, second);
    }

    private boolean shouldStartBlockHit() {
        if (!usesLegacyBotMovement() || !difficulty.isBlockHit() || this.blockHitActive) return false;
        if (isWTapReleasing()) return false;

        boolean closeTrade = bot.getLocation().distanceSquared(player.getLocation()) <= 6.25D;
        return closeTrade && ThreadLocalRandom.current().nextDouble() < difficulty.getBlockHitRate();
    }

    private void scheduleBotBlockHit() {
        if (this.pendingBlockHitStartTick >= 0 || isWTapReleasing()) return;
        this.pendingBlockHitStartTick = this.ticks
                + ThreadLocalRandom.current().nextInt(0, 2);
    }

    private void tickPendingBlockHit() {
        if (this.pendingBlockHitStartTick < 0
                || this.ticks < this.pendingBlockHitStartTick) return;
        this.pendingBlockHitStartTick = -1;
        // Never start a block-hit inside a W-tap release or a knockback flinch:
        // both reduce movement input and together made the Bot look frozen.
        if (this.blockHitActive || this.pausedForOpponent || isWTapReleasing()
                || !usesLegacyBotMovement()) return;
        if (this.ticks < this.legacyInputRecoveryTick) return;
        startBotBlockHit();
    }

    private void startBotBlockHit() {
        LegacyCombatService legacyCombat = getLegacyCombatService();
        if (legacyCombat == null || bot == null) return;

        this.blockHitActive = true;
        this.blockHitUntilTick = this.ticks + BLOCK_HIT_USE_TICKS;
        this.blockHitMovementScale = BLOCK_HIT_MOVEMENT_SCALE;
        nativeBot.scaleMovementInput(BLOCK_HIT_MOVEMENT_SCALE);
        // finishBotBlockHit arms the W-tap extra explicitly; a tracker stop here
        // would count the same reset twice and inflate the next hit's knockback.
        dropBotSprint();
        this.legacySprintResumeTick = Math.max(this.legacySprintResumeTick,
                this.ticks + this.legacySprintRestartDelayTicks);
        legacyCombat.setBlocking(bot.getUniqueId(), true);
        try {
            bot.startUsingItem(EquipmentSlot.HAND);
        } catch (IllegalStateException ignored) {
            finishBotBlockHit();
        }
    }

    private void tickBotBlockHit() {
        tickPendingBlockHit();
        if (this.blockHitActive && (!usesLegacyBotMovement() || this.ticks >= this.blockHitUntilTick)) {
            finishBotBlockHit();
        }

        this.blockHitMovementScale = this.blockHitActive ? BLOCK_HIT_MOVEMENT_SCALE : 1.0D;
    }

    private void finishBotBlockHit() {
        this.pendingBlockHitStartTick = -1;
        if (!this.blockHitActive) return;

        boolean completedReset = this.ticks >= this.blockHitUntilTick;
        this.blockHitActive = false;
        this.blockHitMovementScale = 1.0D;
        this.blockHitUntilTick = 0;
        LegacyCombatService legacyCombat = getLegacyCombatService();
        if (legacyCombat != null && bot != null) {
            legacyCombat.setBlocking(bot.getUniqueId(), false);
        }
        if (bot != null && bot.hasActiveItem()) bot.clearActiveItem();
        if (completedReset && bot != null) {
            AlleyPlugin.getInstance().getService(KnockbackManager.class)
                    .armLegacyWTapExtra(bot);
        }
    }

    private LegacyCombatService getLegacyCombatService() {
        MatchService matchService = AlleyPlugin.getInstance().getService(MatchService.class);
        return matchService instanceof MatchServiceImpl impl ? impl.getLegacyCombatService() : null;
    }

    private void verifyAttackAttempt(int attempt, PlayerKnockbackData data) {
        if (!this.debug || attempt == 0) return;

        Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> {
            if (this.ended || this.acceptedAttackSequence >= attempt) return;
            trace("Attack produced no accepted damage event: matchState=" + matchContext.getState()
                    + " profile=" + data.getProfileName()
                    + " distance=" + String.format(java.util.Locale.ROOT, "%.3f",
                    bot.getLocation().distance(player.getLocation())));
        });
    }

    private Location getAimTarget() {
        AimSnapshot snapshot = getPerceivedAimSnapshot();
        Location eye = snapshot.eye().clone();
        BoundingBox box = snapshot.box();
        double eyeY = clamp(eye.getY(), box.getMinY(), box.getMaxY());
        double aimY = Math.min(eyeY, box.getMinY() + box.getHeight() * 0.68D);

        double error = difficulty.getAimError();
        double smoothing = difficulty.getAimSmoothing();
        // Keep the steady-state noise amplitude comparable to the old white-noise
        // model while correlating it across ticks, so smoothing changes the shape
        // of the aim path rather than secretly making the Bot more accurate.
        double fresh = Math.sqrt(Math.max(0.0D, 1.0D - smoothing * smoothing));
        this.aimOffsetX = this.aimOffsetX * smoothing + random(error) * fresh;
        this.aimOffsetZ = this.aimOffsetZ * smoothing + random(error) * fresh;
        this.aimOffsetY = this.aimOffsetY * smoothing + random(error * 0.2D) * fresh;

        eye.add(this.aimOffsetX, 0.0D, this.aimOffsetZ);
        eye.setY(clamp(aimY + this.aimOffsetY, box.getMinY() + box.getHeight() * 0.62D, eyeY));
        return eye;
    }

    private void recordAimSnapshot() {
        this.aimHistory.addLast(new AimSnapshot(
                player.getEyeLocation().clone(), player.getBoundingBox().clone()));
        while (this.aimHistory.size() > AIM_HISTORY_SIZE) {
            this.aimHistory.removeFirst();
        }
    }

    private AimSnapshot getPerceivedAimSnapshot() {
        if (this.aimHistory.isEmpty()) {
            return new AimSnapshot(player.getEyeLocation().clone(), player.getBoundingBox().clone());
        }
        int offset = Math.min(Math.max(0, difficulty.getLatencyTicks()),
                this.aimHistory.size() - 1);
        Iterator<AimSnapshot> iterator = this.aimHistory.descendingIterator();
        AimSnapshot snapshot = iterator.next();
        for (int index = 0; index < offset && iterator.hasNext(); index++) {
            snapshot = iterator.next();
        }
        return snapshot;
    }

    private void faceTarget(Location target) {
        Vector direction = target.toVector().subtract(bot.getEyeLocation().toVector());
        if (direction.lengthSquared() < 1.0E-8D) return;
        nativeBot.face(target, (float) difficulty.getAimSpeed());
    }

    private boolean isWithinRange(double reach) {
        BoundingBox box = getCombatTargetBox();
        Vector eye = bot.getEyeLocation().toVector();
        double x = clamp(eye.getX(), box.getMinX(), box.getMaxX());
        double y = clamp(eye.getY(), box.getMinY(), box.getMaxY());
        double z = clamp(eye.getZ(), box.getMinZ(), box.getMaxZ());
        return eye.distanceSquared(new Vector(x, y, z)) <= reach * reach;
    }

    private BoundingBox getCombatTargetBox() {
        if (usesLegacyBotMovement()) {
            return LegacyHitboxes.meleeTarget(player);
        }

        BoundingBox box = player.getBoundingBox().clone();
        KnockbackManager manager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        KnockbackProfile profile = manager.getProfile(manager.getPlayerData(bot).getProfileName());
        if (profile == null) return box;

        double width = Math.max(box.getWidthX(), box.getWidthZ());
        double horizontalExpansion = Math.max(0.0D, (profile.getHitboxLength() - width) * 0.5D);
        double verticalExpansion = Math.max(0.0D, (profile.getHitboxHeight() - box.getHeight()) * 0.5D);
        return box.expand(horizontalExpansion, verticalExpansion, horizontalExpansion);
    }

    private boolean hasClearLineOfSight() {
        if (bot.hasLineOfSight(player)) return true;

        Location start = bot.getEyeLocation();
        Vector direction = player.getEyeLocation().toVector().subtract(start.toVector());
        double distance = direction.length();
        return distance < 1.0E-6D || bot.getWorld().rayTraceBlocks(
                start, direction.normalize(), distance, FluidCollisionMode.NEVER, true) == null;
    }

    /**
     * Player#attack is a server-side convenience call and does not know which
     * entity the synthetic player's crosshair is over. Require the same
     * eye-direction entity ray that a real client would use before applying a
     * melee hit, so targets behind or outside the bot's view cannot be hit.
     */
    private boolean isTargetInView(double reach) {
        Location eye = bot.getEyeLocation();
        Vector direction = eye.getDirection();
        if (direction.lengthSquared() < 1.0E-8D) return false;

        RayTraceResult hit = getCombatTargetBox().rayTrace(
                eye.toVector(), direction.normalize(), reach);
        if (hit == null) return false;

        RayTraceResult block = bot.getWorld().rayTraceBlocks(
                eye, direction.normalize(), hit.getHitPosition().distance(eye.toVector()),
                FluidCollisionMode.NEVER, true);
        return block == null;
    }

    private double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private boolean tryHeal() {
        if (this.healingPotionSlot >= 0) {
            tickHealingAction();
            return true;
        }
        if (this.healingRecoveryTick > 0) {
            if (this.ticks < this.healingRecoveryTick) return true;
            this.healingRecoveryTick = 0;
            selectCombatItem();
            restoreCombatNavigation();
        }
        if (difficulty.getHealHealth() <= 0.0 || bot.getHealth() > difficulty.getHealHealth()
                || ticks < nextHealTick) return false;
        ItemStack[] contents = bot.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!PotionUtil.isSplashHealthPotion(item)) continue;

            beginHealingAction(slot);
            return true;
        }
        return false;
    }

    private void beginHealingAction(int slot) {
        this.healingPotionSlot = holdItem(slot);
        ItemStack heldPotion = bot.getInventory().getItem(this.healingPotionSlot);
        this.healingPotion = heldPotion == null ? null : heldPotion.clone();
        if (this.healingPotion != null) this.healingPotion.setAmount(1);

        this.turnHealing = ThreadLocalRandom.current().nextBoolean();
        this.healingEscapeDirection = bot.getLocation().toVector()
                .subtract(player.getLocation().toVector()).setY(0.0D);
        if (this.healingEscapeDirection.lengthSquared() < 1.0E-6D) {
            this.healingEscapeDirection = bot.getLocation().getDirection().multiply(-1.0D).setY(0.0D);
        }
        this.healingEscapeDirection.normalize();
        this.healingThrowTick = this.ticks + (this.turnHealing
                ? TURN_HEAL_WINDUP_TICKS : DOWNWARD_HEAL_WINDUP_TICKS);
        this.healingActionDeadlineTick = this.ticks + HEAL_ACTION_TIMEOUT_TICKS;
        this.nativeBot.clearMovementInput();
        this.bot.updateInventory();
        updateHealingPose();
    }

    private void tickHealingAction() {
        if (this.ticks > this.healingActionDeadlineTick) {
            cancelHealingAction();
            return;
        }
        ItemStack heldItem = bot.getInventory().getItem(this.healingPotionSlot);
        if (this.healingPotion == null || !PotionUtil.isSplashHealthPotion(heldItem)) {
            cancelHealingAction();
            return;
        }

        updateHealingPose();
        if (this.ticks < this.healingThrowTick) return;

        Vector velocity;
        if (this.turnHealing) {
            velocity = this.healingEscapeDirection.clone().setY(-0.32D).normalize().multiply(0.85D);
        } else {
            Location landing = bot.getLocation().clone()
                    .add(this.healingEscapeDirection.clone().multiply(0.65D))
                    .add(0.0D, 0.05D, 0.0D);
            velocity = landing.toVector().subtract(bot.getEyeLocation().toVector())
                    .normalize().multiply(0.85D);
        }
        nativeBot.face(bot.getEyeLocation().clone().add(velocity.clone().multiply(5.0D)), 180.0F);

        KnockbackManager knockbackManager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        if (!knockbackManager.isKnockbackApplied(bot, kit)) {
            knockbackManager.applyKnockback(bot, kit);
        }
        PotionMotionListener potionMotionListener = knockbackManager.getPotionMotionListener();
        ThrownPotion potion;
        if (potionMotionListener != null) potionMotionListener.beginCustomLaunch(bot);
        try {
            bot.swingMainHand();
            potion = bot.launchProjectile(ThrownPotion.class, velocity);
        } catch (RuntimeException exception) {
            cancelHealingAction();
            return;
        } finally {
            if (potionMotionListener != null) potionMotionListener.endCustomLaunch(bot);
        }
        potion.setItem(this.healingPotion);
        if (potionMotionListener != null) potionMotionListener.applyCustomLaunch(potion, bot);
        this.spawnedProjectiles.add(potion);
        consumeOne(this.healingPotionSlot);
        syncHeldItem();
        bot.updateInventory();

        this.nextHealTick = this.ticks + 30;
        this.healingRecoveryTick = this.ticks
                + (this.turnHealing ? TURN_HEAL_RECOVERY_TICKS : HEAL_RECOVERY_TICKS);
        this.healingPotionSlot = -1;
        this.healingPotion = null;
        this.healingEscapeDirection = null;
    }

    private void updateHealingPose() {
        Location eye = bot.getEyeLocation();
        if (this.turnHealing) {
            nativeBot.face(eye.clone().add(this.healingEscapeDirection.clone().multiply(5.0D)), 180.0F);
            setBotSprinting(true);
            nativeBot.moveToward(bot.getLocation().clone().add(this.healingEscapeDirection),
                    getCombatMovementSpeed(), 0.0D, 0.0D);
            return;
        }

        Location lookAt = bot.getLocation().clone()
                .add(this.healingEscapeDirection.clone().multiply(0.65D))
                .add(0.0D, 0.05D, 0.0D);
        nativeBot.face(lookAt, 180.0F);
    }

    private void cancelHealingAction() {
        this.healingPotionSlot = -1;
        this.healingPotion = null;
        this.healingEscapeDirection = null;
        this.healingRecoveryTick = 0;
        selectCombatItem();
        restoreCombatNavigation();
    }

    private boolean tryBuildUhcAction() {
        if (this.buildingSlot >= 0) {
            tickBlockPlacement();
            return true;
        }
        if (this.bowSlot >= 0) {
            tickBowCharge();
            return true;
        }
        tickRodProjectile();
        if (this.holdingRod) return true;

        if (tryGoldenApple()) return true;
        double distanceSquared = bot.getLocation().distanceSquared(player.getLocation());
        if (distanceSquared <= 12.25D && this.ticks >= this.nextBlockTick
                && ThreadLocalRandom.current().nextInt(20) == 0 && placeBlockingBlocks()) return true;
        if (difficulty.isLava() && distanceSquared <= 9.0
                && this.ticks >= this.nextLavaTick && placeTemporaryLava()) return true;
        if (difficulty.isBow() && distanceSquared >= 49.0
                && this.ticks >= this.nextBowTick && beginBowCharge()) return true;
        return difficulty.isRod() && distanceSquared >= 12.25 && distanceSquared <= 100.0
                && this.ticks >= this.nextRodTick && castRod();
    }

    private boolean tryDebuffPotion() {
        double distanceSquared = bot.getLocation().distanceSquared(player.getLocation());
        if (distanceSquared > 16.0D || this.ticks < this.nextDebuffTick
                || ThreadLocalRandom.current().nextInt(12) != 0) return false;

        ItemStack[] contents = bot.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType() != Material.SPLASH_POTION
                    || PotionUtil.isSplashHealthPotion(item)) continue;
            List<PotionEffect> effects = PotionUtil.getPotionEffects(item);
            if (effects.isEmpty() || effects.stream().noneMatch(this::isDebuff)) continue;
            if (effects.stream().anyMatch(effect -> {
                PotionEffect active = player.getPotionEffect(effect.getType());
                return active != null && active.getDuration() > 100;
            })) continue;

            int heldSlot = holdItem(slot);
            ItemStack thrownItem = bot.getInventory().getItem(heldSlot).clone();
            thrownItem.setAmount(1);
            Location target = player.getLocation().clone().add(player.getVelocity().clone().multiply(3.0D));
            Vector velocity = target.toVector().subtract(bot.getEyeLocation().toVector())
                    .normalize().multiply(0.9D);
            nativeBot.face(target, 180.0F);
            bot.swingMainHand();
            KnockbackManager knockbackManager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
            PotionMotionListener potionMotionListener = knockbackManager.getPotionMotionListener();
            ThrownPotion potion;
            if (potionMotionListener != null) potionMotionListener.beginCustomLaunch(bot);
            try {
                potion = bot.launchProjectile(ThrownPotion.class, velocity);
            } finally {
                if (potionMotionListener != null) potionMotionListener.endCustomLaunch(bot);
            }
            potion.setItem(thrownItem);
            if (potionMotionListener != null) potionMotionListener.applyCustomLaunch(potion, bot);
            spawnedProjectiles.add(potion);
            consumeOne(heldSlot);
            nextDebuffTick = ticks + 60;
            selectCombatItem();
            return true;
        }
        return false;
    }

    private boolean isDebuff(PotionEffect effect) {
        return switch (effect.getType().getKey().getKey()) {
            case "slowness", "poison", "weakness", "blindness", "mining_fatigue", "nausea",
                    "wither", "levitation", "unluck", "darkness" -> true;
            default -> false;
        };
    }

    private boolean placeBlockingBlocks() {
        if (!canBuild()) return false;
        int blockSlot = findPlaceableBlockSlot();
        if (blockSlot < 0) return false;

        Vector towardBot = bot.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0.0D);
        if (towardBot.lengthSquared() < 1.0E-6D) return false;
        BlockFace direction = cardinalFace(towardBot);
        Block base = player.getLocation().getBlock().getRelative(direction);
        List<Location> targets = new ArrayList<>(2);
        for (int height = 0; height < 2; height++) {
            Block block = base.getRelative(0, height, 0);
            if (canPlaceBlockAt(block, targets)) targets.add(block.getLocation());
        }
        if (targets.isEmpty()) return false;

        this.buildingSlot = holdItem(blockSlot);
        this.buildTargets = List.copyOf(targets);
        this.buildTargetIndex = 0;
        this.nextBuildPlacementTick = this.ticks + BLOCK_AIM_TICKS;
        this.buildWeaponReturnTick = 0;
        nextBlockTick = ticks + 50;
        nativeBot.clearMovementInput();
        faceBlock(this.buildTargets.getFirst());
        return true;
    }

    private void tickBlockPlacement() {
        nativeBot.clearMovementInput();
        if (this.buildTargetIndex < this.buildTargets.size()) {
            Location target = this.buildTargets.get(this.buildTargetIndex);
            faceBlock(target);
            if (this.ticks < this.nextBuildPlacementTick) return;

            Block block = target.getBlock();
            ItemStack heldBlock = bot.getInventory().getItem(this.buildingSlot);
            if (heldBlock == null || !heldBlock.getType().isBlock()
                    || !canPlaceBlockAt(block, this.buildTargets.subList(0, this.buildTargetIndex))) {
                finishBlockPlacement();
                return;
            }

            recordPlacedBlock(block.getState());
            block.setType(heldBlock.getType(), false);
            bot.swingMainHand();
            SoundGroup sounds = block.getBlockData().getSoundGroup();
            bot.getWorld().playSound(block.getLocation().add(0.5D, 0.5D, 0.5D),
                    sounds.getPlaceSound(), sounds.getVolume(), sounds.getPitch() * 0.8F);
            consumeOne(this.buildingSlot);
            syncHeldItem();
            bot.updateInventory();
            this.buildTargetIndex++;
            this.nextBuildPlacementTick = this.ticks + BLOCK_PLACE_INTERVAL_TICKS;
            if (this.buildTargetIndex >= this.buildTargets.size()) {
                this.buildWeaponReturnTick = this.ticks + BLOCK_WEAPON_RETURN_TICKS;
            }
            return;
        }

        if (this.ticks >= this.buildWeaponReturnTick) finishBlockPlacement();
    }

    private boolean canPlaceBlockAt(Block block, List<Location> plannedSupports) {
        if (!block.getType().isAir()) return false;
        Location eye = bot.getEyeLocation();
        Location center = block.getLocation().add(0.5D, 0.5D, 0.5D);
        Vector sightLine = center.toVector().subtract(eye.toVector());
        double distance = sightLine.length();
        if (distance > 4.5D) return false;
        RayTraceResult obstruction = bot.getWorld().rayTraceBlocks(
                eye, sightLine.normalize(), distance, FluidCollisionMode.NEVER, true);
        if (obstruction != null && obstruction.getHitBlock() != null
                && !obstruction.getHitBlock().equals(block)
                && !isAdjacentSupport(block, obstruction.getHitBlock(), plannedSupports)) return false;

        BoundingBox blockBox = new BoundingBox(block.getX(), block.getY(), block.getZ(),
                block.getX() + 1.0D, block.getY() + 1.0D, block.getZ() + 1.0D);
        if (blockBox.overlaps(player.getBoundingBox()) || blockBox.overlaps(bot.getBoundingBox())) return false;

        for (BlockFace face : new BlockFace[]{BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
                BlockFace.EAST, BlockFace.WEST, BlockFace.UP}) {
            Block support = block.getRelative(face);
            if (support.getType().isSolid() || plannedSupports.stream().anyMatch(location ->
                    location.getBlockX() == support.getX() && location.getBlockY() == support.getY()
                            && location.getBlockZ() == support.getZ())) return true;
        }
        return false;
    }

    private boolean isAdjacentSupport(Block target, Block support, List<Location> plannedSupports) {
        for (BlockFace face : new BlockFace[]{BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH,
                BlockFace.EAST, BlockFace.WEST, BlockFace.UP}) {
            Block adjacent = target.getRelative(face);
            if (!adjacent.equals(support)) continue;
            return support.getType().isSolid() || plannedSupports.stream().anyMatch(location ->
                    location.getBlockX() == support.getX() && location.getBlockY() == support.getY()
                            && location.getBlockZ() == support.getZ());
        }
        return false;
    }

    private BlockFace cardinalFace(Vector direction) {
        if (Math.abs(direction.getX()) > Math.abs(direction.getZ())) {
            return direction.getX() >= 0.0D ? BlockFace.EAST : BlockFace.WEST;
        }
        return direction.getZ() >= 0.0D ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    private void faceBlock(Location blockLocation) {
        nativeBot.face(blockLocation.clone().add(0.5D, 0.5D, 0.5D), 180.0F);
    }

    private void finishBlockPlacement() {
        this.buildingSlot = -1;
        this.buildTargets = List.of();
        this.buildTargetIndex = 0;
        this.nextBuildPlacementTick = 0;
        this.buildWeaponReturnTick = 0;
        selectCombatItem();
        restoreCombatNavigation();
    }

    private int findPlaceableBlockSlot() {
        ItemStack[] contents = bot.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || !item.getType().isBlock() || item.getType().hasGravity()) continue;
            if (item.getType() == Material.BEDROCK || item.getType() == Material.BARRIER) continue;
            return slot;
        }
        return -1;
    }

    private boolean needsPriorityHealing() {
        if (difficulty.getHealHealth() <= 0.0D || bot.getHealth() > difficulty.getHealHealth()) return false;
        // Low health alone must not cancel food/buffs every tick after healing
        // supplies run out (or while the previous heal is still on cooldown).
        if (this.goldenAppleSlot >= 0 || this.healingPotionSlot >= 0 || this.healingRecoveryTick > 0) return true;
        if (this.ticks >= this.nextGoldenAppleTick && findSlot(Material.GOLDEN_APPLE) >= 0) return true;
        if (this.aiMode != BotAiMode.POTPVP || this.ticks < this.nextHealTick) return false;
        for (ItemStack item : bot.getInventory().getStorageContents()) {
            if (PotionUtil.isSplashHealthPotion(item)) return true;
        }
        return false;
    }

    private void interruptForPriorityHealing() {
        this.pendingAttackTick = -1;
        this.pendingBlockHitStartTick = -1;
        finishBotBlockHit();
        boolean restoreWeapon = this.buildingSlot >= 0 || this.holdingRod;
        if (this.foodSlot >= 0) finishFoodUse(false);
        if (this.buffPotionSlot >= 0) finishBuffPotionUse(false);
        if (this.bowSlot >= 0) finishBowCharge(false);
        if (this.buildingSlot >= 0) clearBlockPlacement();
        if (this.activeRodProjectile != null) {
            if (this.activeRodProjectile.isValid()) this.activeRodProjectile.remove();
            this.activeRodProjectile = null;
        }
        this.holdingRod = false;
        this.rodWeaponReturnTick = 0;
        if (restoreWeapon) selectCombatItem();
    }

    private void clearBlockPlacement() {
        this.buildingSlot = -1;
        this.buildTargets = List.of();
        this.buildTargetIndex = 0;
        this.nextBuildPlacementTick = 0;
        this.buildWeaponReturnTick = 0;
    }

    private boolean tryExtinguishFire() {
        if (!difficulty.isAntiFire() || !canBuild() || bot.getFireTicks() <= 0) return false;
        int waterSlot = findSlot(Material.WATER_BUCKET);
        Block feet = bot.getLocation().getBlock();
        if (waterSlot < 0 || !feet.getType().isAir()
                || !feet.getRelative(BlockFace.DOWN).getType().isSolid()) return false;

        BlockState original = feet.getState();
        recordPlacedBlock(original);
        holdItem(waterSlot);
        bot.swingMainHand();
        feet.setType(Material.WATER, false);
        bot.setFireTicks(0);
        Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), () -> {
            if (feet.getType() == Material.WATER) original.update(true, false);
            if (!ended) selectCombatItem();
        }, 4L);
        return true;
    }

    private boolean beginFoodUse() {
        if (bot.getFoodLevel() >= 20) return false;

        ItemStack[] contents = bot.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!isOrdinaryFood(item)) continue;

            Consumable consumable = item.getData(DataComponentTypes.CONSUMABLE);
            int useTicks = Math.max(1, (int) (consumable.consumeSeconds() * 20.0F));
            this.foodSlot = holdItem(slot);
            this.foodFinishTick = this.ticks + useTicks;
            dropBotSprint();
            setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
            startUsingHeldItem(useTicks);
            bot.updateInventory();
            return true;
        }
        return false;
    }

    private boolean isOrdinaryFood(ItemStack item) {
        if (item == null || item.isEmpty()
                || item.getType() == Material.GOLDEN_APPLE
                || item.getType() == Material.ENCHANTED_GOLDEN_APPLE) return false;

        FoodProperties food = item.getData(DataComponentTypes.FOOD);
        Consumable consumable = item.getData(DataComponentTypes.CONSUMABLE);
        return food != null && consumable != null && consumable.animation() == ItemUseAnimation.EAT;
    }

    private void tickFoodUse() {
        ItemStack heldItem = bot.getInventory().getItem(this.foodSlot);
        if (!isOrdinaryFood(heldItem) || bot.getFoodLevel() >= 20) {
            finishFoodUse(false);
            return;
        }

        dropBotSprint();
        setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
        if (this.ticks < this.foodFinishTick) {
            keepUsingHeldItem(this.foodFinishTick - this.ticks + 1);
            return;
        }
        finishFoodUse(true);
    }

    private void finishFoodUse(boolean completeUse) {
        if (completeUse && bot.hasActiveItem()) bot.completeUsingActiveItem();
        stopUsingHeldItem();
        this.foodSlot = -1;
        this.foodFinishTick = 0;
        syncHeldItem();
        bot.updateInventory();
        selectCombatItem();
        restoreCombatNavigation();
    }

    private boolean placeTemporaryLava() {
        if (!canBuild()) return false;
        int lavaSlot = findSlot(Material.LAVA_BUCKET);
        Block target = player.getLocation().getBlock();
        if (lavaSlot < 0 || !target.getType().isAir()
                || !target.getRelative(BlockFace.DOWN).getType().isSolid()) return false;

        // A bucket must reach the exposed top face of the support block. The
        // target player's feet alone do not prove that this face is visible.
        Block support = target.getRelative(BlockFace.DOWN);
        Location placement = support.getLocation().add(0.5D, 1.0D, 0.5D);
        Location eye = bot.getEyeLocation();
        Vector ray = placement.toVector().subtract(eye.toVector());
        double reach = ray.length();
        if (reach < 1.0E-6D || reach > 4.5D) return false;
        RayTraceResult hit = bot.getWorld().rayTraceBlocks(eye, ray.multiply(1.0D / reach),
                reach + 0.01D, FluidCollisionMode.ALWAYS, true);
        if (hit == null || !support.equals(hit.getHitBlock()) || hit.getHitBlockFace() != BlockFace.UP) return false;

        BlockState original = target.getState();
        recordPlacedBlock(original);
        nativeBot.face(placement, 180.0F);
        holdItem(lavaSlot);
        bot.swingMainHand();
        target.setType(Material.LAVA, false);
        this.nextLavaTick = this.ticks + 120;
        this.nextBowTick = this.ticks + 15;
        this.nextRodTick = this.ticks + 15;
        Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), () -> {
            if (!this.ended && target.getType() == Material.LAVA) original.update(true, false);
            if (!this.ended) selectCombatItem();
        }, difficulty.getLavaTicks());
        return true;
    }

    private boolean tryGoldenApple() {
        if (bot.getHealth() > difficulty.getHealHealth() || this.ticks < this.nextGoldenAppleTick) return false;
        int slot = findSlot(Material.GOLDEN_APPLE);
        if (slot < 0) return false;

        this.goldenAppleSlot = holdItem(slot);
        this.goldenAppleFinishTick = this.ticks + GOLDEN_APPLE_USE_TICKS;
        this.nextBowTick = this.ticks + 20;
        this.nextRodTick = this.ticks + 20;
        dropBotSprint();
        setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
        startUsingHeldItem(GOLDEN_APPLE_USE_TICKS);
        bot.updateInventory();
        return true;
    }

    private void tickGoldenAppleUse() {
        ItemStack heldItem = bot.getInventory().getItem(this.goldenAppleSlot);
        if (heldItem == null || heldItem.getType() != Material.GOLDEN_APPLE) {
            finishGoldenAppleUse(false);
            return;
        }

        dropBotSprint();
        setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
        if (this.ticks < this.goldenAppleFinishTick) {
            keepUsingHeldItem(Math.min(GOLDEN_APPLE_USE_TICKS,
                    this.goldenAppleFinishTick - this.ticks + 1));
            return;
        }

        finishGoldenAppleUse(true);
    }

    private void finishGoldenAppleUse(boolean completeUse) {
        if (completeUse && bot.hasActiveItem()) {
            bot.completeUsingActiveItem();
        }
        stopUsingHeldItem();
        if (completeUse) {
            this.nextGoldenAppleTick = this.ticks + GOLDEN_APPLE_REUSE_DELAY_TICKS;
        }
        this.goldenAppleSlot = -1;
        this.goldenAppleFinishTick = 0;
        syncHeldItem();
        bot.updateInventory();
        selectCombatItem();
        restoreCombatNavigation();
    }

    private void startUsingHeldItem(int remainingTicks) {
        bot.startUsingItem(EquipmentSlot.HAND);
        this.activeItemUseDuration = bot.hasActiveItem()
                ? Math.max(0, bot.getActiveItemRemainingTime()) : 0;
        keepUsingHeldItem(remainingTicks);
    }

    private void keepUsingHeldItem(int remainingTicks) {
        if (!bot.hasActiveItem() || this.activeItemUseDuration <= 0) return;
        bot.setActiveItemRemainingTime(Math.min(this.activeItemUseDuration, Math.max(1, remainingTicks)));
    }

    private void stopUsingHeldItem() {
        if (bot.hasActiveItem()) bot.clearActiveItem();
        this.activeItemUseDuration = 0;
    }

    private boolean beginBowCharge() {
        int bowSlot = findSlot(Material.BOW);
        if (bowSlot < 0 || findSlot(Material.ARROW) < 0) return false;

        ItemStack bow = bot.getInventory().getItem(bowSlot);
        this.bowSlot = holdItem(bowSlot);
        this.bowReleaseTick = this.ticks + BOW_CHARGE_TICKS;
        this.chargingBow = bow == null ? null : bow.clone();
        dropBotSprint();
        setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
        startUsingHeldItem(BOW_USE_DURATION_TICKS);
        bot.updateInventory();
        return true;
    }

    private void tickBowCharge() {
        ItemStack heldItem = bot.getInventory().getItem(this.bowSlot);
        if (heldItem == null || heldItem.getType() != Material.BOW || findSlot(Material.ARROW) < 0) {
            finishBowCharge(false);
            return;
        }

        dropBotSprint();
        setNavigationSpeed(getCombatMovementSpeed() * EATING_SPEED_MULTIPLIER);
        Location origin = bot.getEyeLocation();
        nativeBot.face(origin.clone().add(solveArrowVelocity(origin, getBowArrowSpeed())),
                (float) difficulty.getAimSpeed());
        if (this.ticks < this.bowReleaseTick) return;
        finishBowCharge(true);
    }

    private void finishBowCharge(boolean releaseArrow) {
        stopUsingHeldItem();
        if (!releaseArrow) {
            clearBowCharge();
            return;
        }

        int arrowSlot = findSlot(Material.ARROW);
        if (arrowSlot < 0) {
            clearBowCharge();
            return;
        }
        double arrowSpeed = getBowArrowSpeed();
        Location origin = bot.getEyeLocation();
        Vector velocity = solveArrowVelocity(origin, arrowSpeed);
        nativeBot.face(origin.clone().add(velocity), 180.0F);
        Arrow arrow = bot.launchProjectile(Arrow.class, velocity);
        this.spawnedProjectiles.add(arrow);
        int punch = this.chargingBow == null ? 0 : this.chargingBow.getEnchantmentLevel(Enchantment.PUNCH);
        int powerLevel = this.chargingBow == null ? 0 : this.chargingBow.getEnchantmentLevel(Enchantment.POWER);
        arrow.setCritical(BOW_CHARGE_TICKS >= 20);
        arrow.setDamage(2.0 + powerLevel * 0.5);
        if (usesLegacyBotMovement()) {
            LegacyProjectileData.markArrow(arrow, punch, powerLevel);
        } else {
            LegacyProjectileData.storeBowPunch(arrow, punch);
        }
        consumeOne(arrowSlot);
        bot.getWorld().playSound(bot.getLocation(), Sound.ENTITY_ARROW_SHOOT, 1.0F, 1.0F);
        this.nextBowTick = this.ticks + 35;
        this.nextRodTick = this.ticks + 15;
        clearBowCharge();
    }

    private void clearBowCharge() {
        this.bowSlot = -1;
        this.bowReleaseTick = 0;
        this.chargingBow = null;
        syncHeldItem();
        bot.updateInventory();
        selectCombatItem();
        restoreCombatNavigation();
    }

    private double getBowArrowSpeed() {
        double charge = Math.min(1.0D, BOW_CHARGE_TICKS / 20.0D);
        double power = (charge * charge + charge * 2.0D) / 3.0D;
        return Math.min(1.0D, power) * 3.0D;
    }

    private boolean castRod() {
        int rodSlot = findSlot(Material.FISHING_ROD);
        if (rodSlot < 0 || this.activeRodProjectile != null) return false;

        holdItem(rodSlot);
        nativeBot.face(player.getEyeLocation(), 180.0F);
        bot.swingMainHand();
        Vector velocity = player.getEyeLocation().toVector().subtract(bot.getEyeLocation().toVector())
                .normalize().multiply(1.5);
        try {
            this.activeRodProjectile = bot.launchProjectile(FishHook.class, velocity);
        } catch (IllegalArgumentException unsupportedHook) {
            this.activeRodProjectile = bot.launchProjectile(Snowball.class, velocity);
        }
        this.spawnedProjectiles.add(this.activeRodProjectile);
        bot.getWorld().playSound(bot.getLocation(), Sound.ENTITY_FISHING_BOBBER_THROW, 1.0F, 1.0F);
        this.holdingRod = true;
        this.rodWeaponReturnTick = this.ticks + ROD_WEAPON_RETURN_TICKS;
        this.removeRodTick = this.ticks + ROD_MAX_LIFETIME_TICKS;
        this.nextRodTick = this.ticks + 32;
        this.nextBowTick = this.ticks + 12;
        return true;
    }

    private void tickRodProjectile() {
        if (this.activeRodProjectile == null) return;

        boolean hit = !this.activeRodProjectile.isValid()
                || this.activeRodProjectile instanceof FishHook hook && hook.getHookedEntity() != null;
        if (hit) {
            finishRodHold(true);
            if (this.activeRodProjectile != null) {
                if (this.activeRodProjectile.isValid()) this.activeRodProjectile.remove();
                this.activeRodProjectile = null;
            }
            return;
        }
        if (this.ticks >= this.rodWeaponReturnTick) finishRodHold(false);
        if (this.activeRodProjectile != null && this.ticks >= this.removeRodTick) {
            if (this.activeRodProjectile.isValid()) this.activeRodProjectile.remove();
            this.activeRodProjectile = null;
        }
    }

    private void finishRodHold(boolean retract) {
        if (retract && this.activeRodProjectile != null) {
            if (this.activeRodProjectile.isValid()) this.activeRodProjectile.remove();
            this.activeRodProjectile = null;
        }
        if (!this.holdingRod) return;
        this.holdingRod = false;
        this.rodWeaponReturnTick = 0;
        selectCombatItem();
        restoreCombatNavigation();
    }

    private Vector solveArrowVelocity(Location origin, double speed) {
        Vector targetOrigin = player.getEyeLocation().toVector();
        Vector targetMotion = player.getVelocity().clone();
        Vector best = targetOrigin.clone().subtract(origin.toVector()).normalize().multiply(speed);
        double bestError = Double.MAX_VALUE;

        for (int flightTicks = 1; flightTicks <= 60; flightTicks++) {
            double dragPower = Math.pow(ARROW_DRAG, flightTicks);
            double dragSum = (1.0D - dragPower) / (1.0D - ARROW_DRAG);
            double leadTicks = Math.min(flightTicks, 12) * 0.8D;
            Vector target = targetOrigin.clone().add(targetMotion.clone().multiply(leadTicks));
            Vector displacement = target.subtract(origin.toVector());
            double gravityDrop = ARROW_GRAVITY / (1.0D - ARROW_DRAG) * (flightTicks - dragSum);
            Vector required = new Vector(displacement.getX() / dragSum,
                    (displacement.getY() + gravityDrop) / dragSum,
                    displacement.getZ() / dragSum);
            double requiredSpeed = required.length();
            double error = Math.abs(requiredSpeed - speed);
            if (required.getY() > speed * 0.85D) error += required.getY();
            if (error < bestError && requiredSpeed > 1.0E-6D) {
                bestError = error;
                best = required.multiply(speed / requiredSpeed);
            }
        }
        return best;
    }

    private int findSlot(Material material) {
        ItemStack[] contents = bot.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (contents[slot] != null && contents[slot].getType() == material) return slot;
        }
        return -1;
    }

    private void consumeOne(int slot) {
        ItemStack item = bot.getInventory().getItem(slot);
        if (item == null) return;
        if (item.getAmount() <= 1) bot.getInventory().setItem(slot, null);
        else item.setAmount(item.getAmount() - 1);
    }

    private int holdItem(int slot) {
        int previousSlot = bot.getInventory().getHeldItemSlot();
        ItemStack previousItem = bot.getInventory().getItemInMainHand().clone();

        int heldSlot;
        if (slot <= 8) {
            bot.getInventory().setHeldItemSlot(slot);
            syncHeldItem();
            heldSlot = slot;
        } else {
            int hotbarSlot = 1;
            ItemStack hotbarItem = bot.getInventory().getItem(hotbarSlot);
            bot.getInventory().setItem(hotbarSlot, bot.getInventory().getItem(slot));
            bot.getInventory().setItem(slot, hotbarItem);
            bot.getInventory().setHeldItemSlot(hotbarSlot);
            syncHeldItem();
            heldSlot = hotbarSlot;
        }

        ItemStack heldItem = bot.getInventory().getItemInMainHand();
        if (previousSlot != heldSlot || !sameItem(previousItem, heldItem)) {
            this.itemSwitchReadyTick = this.ticks + difficulty.getSwitchDelayTicks();
        }
        return heldSlot;
    }

    private boolean sameItem(ItemStack first, ItemStack second) {
        boolean firstEmpty = first == null || first.getType().isAir();
        boolean secondEmpty = second == null || second.getType().isAir();
        if (firstEmpty || secondEmpty) return firstEmpty && secondEmpty;
        return first.isSimilar(second);
    }

    private void syncBotEquipment() {
        EntityEquipment equipment = bot.getEquipment();
        if (equipment == null) return;

        ItemStack[] armor = bot.getInventory().getArmorContents();
        ItemStack boots = armor.length > 0 ? armor[0] : null;
        ItemStack leggings = armor.length > 1 ? armor[1] : null;
        ItemStack chestplate = armor.length > 2 ? armor[2] : null;
        ItemStack helmet = armor.length > 3 ? armor[3] : null;
        equipment.setBoots(boots);
        equipment.setLeggings(leggings);
        equipment.setChestplate(chestplate);
        equipment.setHelmet(helmet);
        equipment.setItemInOffHand(bot.getInventory().getItemInOffHand());

        syncHeldItem();
        bot.updateInventory();
    }

    private void syncHeldItem() {
        ItemStack heldItem = bot.getInventory().getItemInMainHand();
        EntityEquipment equipment = bot.getEquipment();
        if (equipment != null) {
            equipment.setItemInMainHand(heldItem);
        }
    }

    public boolean handleGomokuPlacement(Player player) {
        return this.gomokuGame != null && this.gomokuGame.handlePlacement(player);
    }

    public void surrenderGomoku() {
        if (this.gomokuGame != null) this.gomokuGame.surrender();
    }

    public String getGomokuPlayerColorName() {
        return this.gomokuGame == null ? "&7Waiting" : this.gomokuGame.getPlayerColorName();
    }

    public String getGomokuCurrentPlayerName() {
        return this.gomokuGame == null ? "Waiting" : this.gomokuGame.getCurrentPlayerName();
    }

    public int getGomokuRemainingTurnSeconds() {
        return this.gomokuGame == null ? 30 : this.gomokuGame.getRemainingTurnSeconds();
    }

    public int getGomokuPlacedStones() {
        return this.gomokuGame == null ? 0 : this.gomokuGame.getPlacedStones();
    }

    private void selectCombatItem() {
        ItemStack[] storage = bot.getInventory().getStorageContents();
        for (int slot = 0; slot < storage.length; slot++) {
            ItemStack item = storage[slot];
            if (item == null) continue;
            String name = item.getType().name();
            if (name.endsWith("_SWORD") || name.endsWith("_AXE")) {
                holdItem(slot);
                return;
            }
        }
    }

    public void finish(boolean playerWon) {
        if (this.ended) return;
        if (playerWon && beginNaturalBotDeath()) return;
        finish(playerWon, false);
    }

    private boolean beginNaturalBotDeath() {
        if (this.forcingBotDeath || this.bot == null || this.bot.isDead() || this.bot.getHealth() <= 0.0D) {
            return false;
        }

        this.forcingBotDeath = true;
        this.running = false;
        if (this.task != null) this.task.cancel();
        if (this.nativeBot != null) this.nativeBot.stopMoving();
        this.bot.playHurtAnimation(0.0F);
        this.bot.setHealth(0.0D);
        Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), () -> {
            if (!this.ended) finish(true, false);
        }, 2L);
        return true;
    }

    public void onBotLifeRespawn() {
        bot.getInventory().setArmorContents(cloneItems(kit.getArmor()));
        matchContext.applyColorKit(bot);
        selectCombatItem();
        syncBotEquipment();
        this.legacyMovementInitialized = false;
        this.legacyKnockbackReactionAtTick = Integer.MIN_VALUE;
        this.legacyCritWindowUntilTick = 0;
        this.legacyCritAttackReady = false;
        this.lastBotDamagedTick = Integer.MIN_VALUE;
        dropBotSprint();
        nativeBot.refreshTrackingFor(player);
    }

    public boolean shouldKeepBotAliveAfterDeath(Player victim) {
        if (this.ended || this.forcingBotDeath || !victim.getUniqueId().equals(getBotId())
                || !(this.matchContext instanceof LivesMatch lives)
                || lives.getState() != MatchState.RUNNING) return false;

        MatchGamePlayer fallen = lives.getFromAllGamePlayers(victim);
        if (fallen == null || fallen.isEliminated()) return false;
        if (this.kit.isSettingEnabled(KitSettingBed.class)) {
            var participant = lives.getParticipant(victim);
            return participant != null && !participant.isBedBroken();
        }
        return fallen.getData().getLives() > 1;
    }

    public void handleNaturalDeath(Player victim, EntityDamageEvent.DamageCause cause) {
        if (this.ended) return;
        boolean playerWon = victim.getUniqueId().equals(getBotId());
        if (!(this.matchContext instanceof LivesMatch lives) || this.forcingBotDeath) {
            finish(playerWon, true);
            return;
        }

        // Keep the death transition and its result check on the same thread.
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(AlleyPlugin.getInstance(), () -> handleNaturalDeath(victim, cause));
            return;
        }
        if (lives.getState() != MatchState.RUNNING) return;
        MatchGamePlayer fallen = lives.getFromAllGamePlayers(victim);
        if (fallen == null || fallen.isDead() || fallen.isEliminated()) return;

        this.pendingAttackTick = -1;
        this.pendingBlockHitStartTick = -1;
        this.pendingWTapStartTick = -1;
        this.wTapReleaseUntilTick = 0;
        this.attackProgress = 0.0D;
        this.aimHistory.clear();
        this.nativeBot.clearMovementInput();
        if (playerWon && fallen.getData().getLives() > 1) {
            interruptForPriorityHealing();
            if (this.healingPotionSlot >= 0 || this.healingRecoveryTick > 0) cancelHealingAction();
            if (this.goldenAppleSlot >= 0) finishGoldenAppleUse(false);
        }

        lives.handleDeath(victim, cause);
        if (lives.getState() == MatchState.ENDING_MATCH) {
            finish(playerWon, victim.isDead() || victim.getHealth() <= 0.0D, true);
        }
    }

    private void finish(boolean playerWon, boolean naturalDeath) {
        finish(playerWon, naturalDeath, false);
    }

    private void finish(boolean playerWon, boolean naturalDeath, boolean matchAlreadyConcluded) {
        if (ended) return;
        ended = true;
        running = false;
        if (task != null) task.cancel();
        // Arm cleanup before result cosmetics/messages, which may throw in hooks.
        returnTask = Bukkit.getScheduler().runTaskLater(
                AlleyPlugin.getInstance(), this::returnToLobby,
                Math.max(returnDelayTicks, BOT_REMOVE_DELAY_TICKS));
        if (this.matchContext != null && this.matchContext.getRunnable() != null) {
            this.matchContext.getRunnable().cancel();
        }
        this.pendingAttackTick = -1;
        this.pendingBlockHitStartTick = -1;
        finishBotBlockHit();
        if (bot != null) stopUsingHeldItem();
        if (nativeBot != null) nativeBot.stopMoving();
        if (!naturalDeath || !playerWon) freezeBotForResults();

        if (playerWon && !naturalDeath && bot != null) {
            bot.playHurtAnimation(0.0F);
        }
        if (!matchAlreadyConcluded) concludeMatchContext(playerWon);
        if (playerWon && !naturalDeath && bot != null) {
            Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), () -> {
                if (this.nativeBot != null && this.nativeBot.isSpawned() && this.bot != null) {
                    this.bot.playEffect(EntityEffect.DEATH);
                }
            }, DEATH_EFFECT_DELAY_TICKS);
        }
        Bukkit.getScheduler().runTaskLater(AlleyPlugin.getInstance(), this::removeBotNpc, BOT_REMOVE_DELAY_TICKS);
    }

    private void freezeBotForResults() {
        if (bot == null) return;
        if (botSpawnLocation != null && (bot.getWorld() != botSpawnLocation.getWorld() || isBelowArena(bot))) {
            bot.teleport(botSpawnLocation);
        }
        bot.setGravity(false);
        bot.setVelocity(new Vector());
        bot.setFallDistance(0.0F);
    }

    private void concludeMatchContext(boolean playerWon) {
        if (this.matchContext == null || this.bot == null) return;

        MatchGamePlayer human = this.matchContext.getGamePlayer(this.player);
        MatchGamePlayer computer = this.matchContext.getGamePlayer(this.bot);
        if (human == null || computer == null) return;

        MatchGamePlayer winner = playerWon ? human : computer;
        MatchGamePlayer loser = playerWon ? computer : human;
        loser.setDead(true);
        loser.getData().incrementDeaths();
        if (this.matchContext.supportsMatchRating()) {
            // Capture the loser before result presentation can change health or inventory.
            loser.setRatingSnapshot(new Snapshot(playerWon ? this.bot : this.player, false));
        }
        if (playerWon) {
            this.matchContext.announceDeath(this.bot, this.player, EntityDamageEvent.DamageCause.CUSTOM);
        } else {
            winner.getData().incrementKills();
        }

        this.matchContext.playDeathCosmetics(
                playerWon ? this.bot : this.player,
                playerWon ? this.player : this.bot);
        this.matchContext.setState(MatchState.ENDING_ROUND);
        this.matchContext.handleFinalRoundEnd();

        int snapshotCount = this.matchContext.getSnapshots().size();
        // Only use the fallback if the native player was not visible during setup.
        if (!this.matchContext.isPlayerInitialized(this.bot.getUniqueId())) {
            this.matchContext.createSnapshot(this.bot);
        }
        SnapshotService snapshots = AlleyPlugin.getInstance().getService(SnapshotService.class);
        for (int index = snapshotCount; index < this.matchContext.getSnapshots().size(); index++) {
            snapshots.addSnapshot(this.matchContext.getSnapshots().get(index));
        }
        this.matchContext.setState(MatchState.ENDING_MATCH);
    }

    private void returnToLobby() {
        if (!beginCleanup()) return;
        try {
            runCleanup("combat state", this::clearCombatSystems);
            runCleanup("changed blocks", this::restoreBlocks);
            if (this.matchContext != null) {
                if (!runCleanup("match context", this.matchContext::endMatch)) {
                    runCleanup("player lobby state", this::restorePlayerToLobby);
                    runCleanup("discard match context", this::discardMatchContext);
                }
            } else {
                runCleanup("player lobby state", this::restorePlayerToLobby);
                runCleanup("temporary arena", this::deleteTemporaryArena);
            }
        } finally {
            runCleanup("bot player", this::cleanupBot);
            service.complete(this);
        }
    }

    /** A voluntary leave skips the result display timer and returns immediately. */
    public void leave() {
        if (this.cleanedUp) return;
        try {
            if (!this.ended) {
                if (this.matchContext != null) {
                    this.matchContext.setRatingEndReason(MatchRatingEndReason.FORFEIT);
                    Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class)
                            .getProfile(player.getUniqueId());
                    this.matchContext.sendMessage((profile == null ? player.getName() : profile.getFancyName())
                            + " &fdisconnected.");
                }
                finish(false);
            }
        } finally {
            runCleanup("player lobby state", this::restorePlayerToLobby);
            returnToLobby();
        }
    }

    /** Called after Play Again has released the human from the ending match. */
    public boolean closeForRematch() {
        if (!this.ended) return false;
        returnToLobby();
        return true;
    }

    private boolean beginCleanup() {
        if (this.cleanedUp) return false;
        this.cleanedUp = true;
        this.ended = true;
        this.running = false;
        if (task != null) task.cancel();
        if (returnTask != null) returnTask.cancel();
        this.pendingAttackTick = -1;
        this.pendingBlockHitStartTick = -1;
        return true;
    }

    public void abortStart() {
        if (!beginCleanup()) return;
        try {
            runCleanup("combat state", this::clearCombatSystems);
            runCleanup("bot player", this::cleanupBot);
            runCleanup("changed blocks", this::restoreBlocks);
            runCleanup("player lobby state", this::restorePlayerToLobby);
            runCleanup("match context", this::discardMatchContext);
            runCleanup("temporary arena", this::deleteTemporaryArena);
        } finally {
            service.complete(this);
        }
    }

    private boolean runCleanup(String step, Runnable cleanup) {
        try {
            cleanup.run();
            return true;
        } catch (RuntimeException exception) {
            AlleyPlugin.getInstance().getLogger().log(java.util.logging.Level.WARNING,
                    "Could not clean up bot match " + step + " for " + player.getName(), exception);
            return false;
        }
    }

    public void shutdown() {
        if (!beginCleanup()) return;
        try {
            runCleanup("combat state", this::clearCombatSystems);
            runCleanup("bot player", this::cleanupBot);
            runCleanup("changed blocks", this::restoreBlocks);
            runCleanup("player lobby state", () -> {
                Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class)
                        .getProfile(player.getUniqueId());
                if (profile != null && profile.getMatch() == this.matchContext) {
                    profile.setMatch(null);
                    profile.setState(ProfileState.LOBBY);
                }
            });
            runCleanup("match context", this::discardMatchContext);
            runCleanup("temporary arena", this::deleteTemporaryArena);
        } finally {
            service.complete(this);
        }
    }

    private void discardMatchContext() {
        if (this.matchContext == null) return;
        if (this.matchContext.getRunnable() != null) this.matchContext.getRunnable().cancel();
        AlleyPlugin.getInstance().getService(MatchService.class).removeMatch(this.matchContext);
        this.matchContext = null;
    }

    private void restorePlayerToLobby() {
        if (!player.isOnline()) return;

        Match.clearBuildInteractionRange(player);

        Profile profile = AlleyPlugin.getInstance().getService(ProfileService.class).getProfile(player.getUniqueId());
        if (profile == null || profile.getMatch() != this.matchContext) return;

        // A player who clicked Play Again before returning was already released and queued;
        // keep their queue state and the queue hotbar instead of forcing the lobby state.
        // 在返回大厅前点击"再来一局"的玩家已被释放并入队：保持其排队状态和排队hotbar。
        boolean queued = profile.getQueueProfile() != null;

        if (!queued) {
            profile.setState(ProfileState.LOBBY);
        }
        profile.setMatch(null);
        MatchResultFlight.clear(player);
        PlayerUtil.reset(player, true, true);
        player.setWalkSpeed(originalWalkSpeed <= 0.0F ? 0.2F : originalWalkSpeed);
        Party party = AlleyPlugin.getInstance().getService(PartyService.class).getParty(player);
        profile.setParty(party);
        AlleyPlugin.getInstance().getService(SpawnService.class).teleportToSpawn(player);
        MatchListener.clearDeadPlayerPickupBlock(player);
        AlleyPlugin.getInstance().getService(HotbarService.class)
                .applyHotbarItems(player, queued ? HotbarType.QUEUE
                        : (party == null ? HotbarType.LOBBY : HotbarType.PARTY));
        // Play Again is handed out by the match itself; this only clears leftover
        // arena items. The paper itself survives via PlayerUtil.reset.
        AlleyPlugin.getInstance().getService(VisibilityService.class).updateVisibility(player);
        AlleyPlugin.getInstance().getService(MusicService.class).startMusic(player);
    }

    private void cleanupBot() {
        if (this.gomokuGame != null) runCleanup("Gomoku board", this.gomokuGame::shutdown);
        runCleanup("projectiles", () -> {
            if (this.activeRodProjectile != null && this.activeRodProjectile.isValid()) {
                this.activeRodProjectile.remove();
            }
            for (Projectile projectile : this.spawnedProjectiles) {
                if (projectile != null && projectile.isValid()) projectile.remove();
            }
            this.spawnedProjectiles.clear();
        });
        UUID botId = bot == null ? null : bot.getUniqueId();
        if (bot != null) runCleanup("bot combat tag", () ->
                AlleyPlugin.getInstance().getService(CombatService.class).removeLastAttacker(bot, true));
        if (botId != null) {
            runCleanup("bot knockback state", () ->
                    AlleyPlugin.getInstance().getService(KnockbackManager.class).removePlayer(botId));
        }
        runCleanup("native bot entity", this::removeBotNpc);
        if (botId != null) {
            AlleyPlugin.getInstance().getService(ProfileService.class).getProfiles().remove(botId);
        }
    }

    private void removeBotNpc() {
        if (this.nativeBot == null) return;
        this.nativeBot.remove();
        this.nativeBot = null;
    }

    private void clearCombatSystems() {
        finishBotBlockHit();
        KnockbackManager manager = AlleyPlugin.getInstance().getService(KnockbackManager.class);
        manager.clearKnockback(player);
        if (bot != null) manager.clearKnockback(bot);

        MatchService matchService = AlleyPlugin.getInstance().getService(MatchService.class);
        if (matchService instanceof MatchServiceImpl impl && impl.getLegacyCombatService() != null) {
            impl.getLegacyCombatService().removeAll(player);
            if (bot != null) impl.getLegacyCombatService().removeAll(bot);
        }
    }

    public void recordPlacedBlock(BlockState originalState) {
        changedBlocks.putIfAbsent(originalState.getLocation(), originalState);
        playerPlacedBlocks.add(originalState.getLocation());
    }

    public boolean isPlayerPlacedBlock(Block block) {
        return playerPlacedBlocks.contains(block.getLocation());
    }

    public void removePlayerPlacedBlock(Block block) {
        playerPlacedBlocks.remove(block.getLocation());
    }

    public boolean canBreak(Block block) {
        Location location = block.getLocation();
        if (changedBlocks.containsKey(location)) return true;
        Material type = block.getType();
        if (kit.isSettingEnabled(KitSettingBed.class)
                && (type == Material.END_STONE
                || type.name().endsWith("_PLANKS")
                || type.name().endsWith("_WOOL")
                || type.name().endsWith("_BED"))) {
            changedBlocks.put(location, block.getState());
            return true;
        }
        if (!kit.isSettingEnabled(KitSettingBreakArenaBlocksImpl.class)) return false;
        changedBlocks.put(location, block.getState());
        return true;
    }

    public boolean canBuild() {
        return kit.isSettingEnabled(KitSettingBuildImpl.class);
    }

    private void restoreBlocks() {
        changedBlocks.values().stream().toList().reversed().forEach(state -> state.update(true, false));
        changedBlocks.clear();
        playerPlacedBlocks.clear();
    }

    private void deleteTemporaryArena() {
        if (arena instanceof StandAloneArena standAloneArena) {
            AlleyPlugin.getInstance().getService(ArenaService.class).deleteTemporaryArena(standAloneArena);
        }
    }

    private boolean isBelowArena(Player target) {
        double minimumY = arena.getMinimum() == null ? arena.getPos1().getY() - 20.0 : arena.getMinimum().getY() - 10.0;
        return target.getLocation().getY() < minimumY;
    }

    private ItemStack[] cloneItems(ItemStack[] items) {
        if (items == null) return new ItemStack[0];
        ItemStack[] clone = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) clone[i] = items[i] == null ? null : items[i].clone();
        return clone;
    }

    private double random(double amount) {
        return amount <= 0.0 ? 0.0 : ThreadLocalRandom.current().nextDouble(-amount, amount);
    }

    private void trace(String message) {
        if (!this.debug) return;
        AlleyPlugin.getInstance().getLogger().info(
                "[BotDebug:" + player.getName() + "] " + message);
    }

    private String formatVector(Vector vector) {
        return String.format(java.util.Locale.ROOT, "(%.4f, %.4f, %.4f)",
                vector.getX(), vector.getY(), vector.getZ());
    }

    public UUID getPlayerId() {
        return player.getUniqueId();
    }

    public UUID getBotId() {
        return bot == null ? null : bot.getUniqueId();
    }

    private record AimSnapshot(Location eye, BoundingBox box) {
    }
}
