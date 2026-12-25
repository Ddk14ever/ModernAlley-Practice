package dev.revere.alley.feature.item;

import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Sound events provided by the shared Alley resource pack. */
public enum WeaponSound {
    AK47_PICK(true),
    AK47_RELOAD(true),
    AK47_SHOT(false),
    AWP_PICK(true),
    AWP_RELOAD(true),
    AWP_SHOT(false),
    AWP_SNIPESCOPE(true),
    HEADSHOT(false);

    /** The resource pack contains this many aliases for each interruptible sound. */
    public static final int INTERRUPTIBLE_CHANNELS = 256;
    private final String id = name().toLowerCase(Locale.ROOT);
    private final String key = "alley:" + eventName();
    private final boolean interruptible;
    private final Map<UUID, Integer> activeChannels = new ConcurrentHashMap<>();
    private final Set<Integer> allocatedChannels = ConcurrentHashMap.newKeySet();
    private int nextChannel;

    WeaponSound(boolean interruptible) {
        this.interruptible = interruptible;
    }

    public String eventName() {
        return "weapon." + this.id;
    }

    public String assetName() {
        return this.id;
    }

    public boolean isInterruptible() {
        return this.interruptible;
    }

    public int channelCount() {
        return this.interruptible ? INTERRUPTIBLE_CHANNELS : 0;
    }

    public String channelEventName(int channel) {
        if (!this.interruptible) {
            throw new IllegalStateException("Non-interruptible sound has no channel aliases: " + this);
        }
        if (channel < 0 || channel >= INTERRUPTIBLE_CHANNELS) {
            throw new IllegalArgumentException("Invalid weapon sound channel " + channel);
        }
        return eventName() + ".channel" + channel;
    }

    /** Plays directly on the listener so the sound follows the player while they move. */
    public void playFor(Player player, float volume) {
        player.playSound(player, this.key, SoundCategory.PLAYERS, amplified(volume), 1.0F);
    }

    /**
     * Sends an entity-sourced sound packet to every online player in the source's
     * world.  Using the listener overload avoids the server's default world sound
     * radius filter, while the client still treats the source as an entity and
     * applies the resource-pack attenuation distance.
     */
    public void playAt(Player player, float volume) {
        playToWorldListeners(player, this.key, amplified(volume));
    }

    /**
     * Starts a broadcast action sound with a source-specific event alias. A unique
     * alias lets a later stop packet cancel this player's action without touching
     * another player's identical reload, equip, or scope sound.
     */
    public void playBroadcast(Player player, float volume) {
        if (!this.interruptible) {
            playAt(player, volume);
            return;
        }

        stopBroadcast(player);
        int channel = allocateChannel(player.getUniqueId());
        this.activeChannels.put(player.getUniqueId(), channel);
        playToWorldListeners(player, "alley:" + channelEventName(channel), amplified(volume));
    }

    public void stopFor(Player player) {
        player.stopSound(this.key, SoundCategory.PLAYERS);
    }

    /** Stops the source-specific action for every listener who could have heard it. */
    public void stopBroadcast(Player player) {
        if (!this.interruptible) return;
        Integer channel = this.activeChannels.remove(player.getUniqueId());
        if (channel == null) return;

        String soundKey = "alley:" + channelEventName(channel);
        for (Player listener : Bukkit.getOnlinePlayers()) {
            listener.stopSound(soundKey, SoundCategory.PLAYERS);
        }
        synchronized (this) {
            this.allocatedChannels.remove(channel);
        }
    }

    /** Releases all aliases owned by a disconnected source. */
    public void clearSource(UUID source) {
        if (!this.interruptible) return;
        Integer channel = this.activeChannels.remove(source);
        if (channel != null) {
            synchronized (this) {
                this.allocatedChannels.remove(channel);
            }
        }
    }

    private synchronized int allocateChannel(UUID source) {
        for (int attempt = 0; attempt < INTERRUPTIBLE_CHANNELS; attempt++) {
            int channel = (this.nextChannel + attempt) % INTERRUPTIBLE_CHANNELS;
            if (this.allocatedChannels.add(channel)) {
                this.nextChannel = (channel + 1) % INTERRUPTIBLE_CHANNELS;
                return channel;
            }
        }
        // This is only reachable with more active actions than the generated alias
        // pool. Reuse the source's previous channel if one exists, otherwise fail
        // loudly instead of stopping another player's action by accident.
        Integer previous = this.activeChannels.get(source);
        if (previous != null) return previous;
        throw new IllegalStateException("No free weapon sound channel for " + this);
    }

    private float amplified(float volume) {
        return Math.max(0.0F, volume * 1.4F);
    }

    private void playToWorldListeners(Player source, String soundKey, float volume) {
        for (Player listener : source.getWorld().getPlayers()) {
            listener.playSound(source, soundKey, SoundCategory.PLAYERS, volume, 1.0F);
        }
    }
}
