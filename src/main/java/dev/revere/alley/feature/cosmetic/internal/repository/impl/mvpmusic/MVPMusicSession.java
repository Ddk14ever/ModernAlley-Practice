package dev.revere.alley.feature.cosmetic.internal.repository.impl.mvpmusic;

import dev.revere.alley.AlleyPlugin;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks MVP music playback and sends sound events directly to players.
 */
public final class MVPMusicSession {
    private static final long PLAYBACK_TICKS = 140L;

    private static final Map<UUID, Long> ACTIVE_UNTIL = new ConcurrentHashMap<>();

    public static void play(Player player, String song) {
        if (player == null || song == null || !player.isOnline()) return;

        long delay = player.isDead() ? 3L : 0L;
        ACTIVE_UNTIL.put(player.getUniqueId(),
                System.currentTimeMillis() + (PLAYBACK_TICKS + delay) * 50L);

        Runnable playback = () -> {
            if (!player.isOnline()) return;
            player.stopSound(song, SoundCategory.RECORDS);
            player.playSound(player, song, SoundCategory.RECORDS, 0.7f, 1.0f);
        };

        if (delay == 0L) {
            playback.run();
        } else {
            AlleyPlugin.getInstance().getServer().getScheduler().runTaskLater(
                    AlleyPlugin.getInstance(), playback, delay);
        }
    }

    public static long getRemainingTicks(UUID playerId) {
        Long until = ACTIVE_UNTIL.get(playerId);
        if (until == null) return 0L;

        long remainingMillis = until - System.currentTimeMillis();
        if (remainingMillis <= 0L) {
            ACTIVE_UNTIL.remove(playerId, until);
            return 0L;
        }
        return Math.max(1L, (remainingMillis + 49L) / 50L);
    }
}
