package dev.revere.alley.feature.duel;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.bootstrap.AlleyContext;
import dev.revere.alley.bootstrap.annotation.Service;
import dev.revere.alley.common.text.CC;
import dev.revere.alley.core.profile.Profile;
import dev.revere.alley.core.profile.ProfileService;
import dev.revere.alley.core.profile.enums.ProfileState;
import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.kit.KitService;
import dev.revere.alley.feature.match.Match;
import dev.revere.alley.feature.match.MatchState;
import dev.revere.alley.feature.match.model.internal.MatchGamePlayer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Owns the short-lived rematch actions awarded by an explicit solo player duel. */
@Service(provides = DuelRematchService.class, priority = 270)
public final class DuelRematchService implements dev.revere.alley.bootstrap.lifecycle.Service, Listener {
    private static final String TOKEN_KEY = "duel_rematch";
    private static final String OWNER_KEY = "duel_rematch_owner";
    private record Context(UUID token, UUID opponent, String opponentName, String kitName) {}

    private final AlleyPlugin plugin;
    private final ProfileService profiles;
    private final DuelRequestService requests;
    private final KitService kits;
    private final Map<UUID, Context> contexts = new HashMap<>();
    private BukkitTask refreshTask;

    public DuelRematchService(AlleyPlugin plugin, ProfileService profiles, DuelRequestService requests, KitService kits) {
        this.plugin = plugin;
        this.profiles = profiles;
        this.requests = requests;
        this.kits = kits;
    }

    @Override
    public void initialize(AlleyContext context) {
        this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
        Bukkit.getOnlinePlayers().forEach(this::removeItems);
        this.refreshTask = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            for (UUID uuid : List.copyOf(this.contexts.keySet())) {
                Player player = Bukkit.getPlayer(uuid);
                Context current = this.contexts.get(uuid);
                if (player == null || !isReady(player, current)) clear(uuid);
                else refreshItem(player);
            }
        }, 20L, 20L);
    }

    @Override
    public void shutdown(AlleyContext context) {
        if (this.refreshTask != null) this.refreshTask.cancel();
        Bukkit.getOnlinePlayers().forEach(this::removeItems);
        this.contexts.clear();
    }

    public void prepareResult(Match match) {
        if (!match.isDirectDuel() || match.isTeamMatch() || match.getParticipants().size() != 2
                || !match.canEndMatch() || match.getTournament() != null || match.getDuelRematchToken() != null) return;
        List<MatchGamePlayer> players = match.getParticipants().stream()
                .flatMap(participant -> participant.getAllPlayers().stream()).toList();
        if (players.size() != 2) return;
        for (MatchGamePlayer gamePlayer : players) {
            Player player = gamePlayer.getTeamPlayer();
            Profile profile = this.profiles.getProfile(gamePlayer.getUuid());
            if (player == null || !player.isOnline() || gamePlayer.isDisconnected() || profile == null
                    || profile.getMatch() != match || profile.getGameEvent() != null || profile.getParty() != null) return;
        }
        UUID token = UUID.randomUUID();
        match.setDuelRematchToken(token);
        for (int i = 0; i < 2; i++) {
            MatchGamePlayer owner = players.get(i);
            MatchGamePlayer opponent = players.get(1 - i);
            clear(owner.getUuid());
            this.contexts.put(owner.getUuid(), new Context(token, opponent.getUuid(), opponent.getUsername(),
                    match.getKit().getName()));
        }
    }

    public boolean canRematch(Player sender, Player target, Kit kit, UUID token) {
        if (sender == null || target == null || kit == null || token == null || sender.equals(target)) return false;
        Context first = this.contexts.get(sender.getUniqueId());
        Context second = this.contexts.get(target.getUniqueId());
        return first != null && second != null && first.token().equals(token) && second.token().equals(token)
                && first.opponent().equals(target.getUniqueId()) && second.opponent().equals(sender.getUniqueId())
                && first.kitName().equals(kit.getName()) && second.kitName().equals(kit.getName())
                && isReady(sender, first) && isReady(target, second);
    }

    private boolean isReady(Player player, Context context) {
        if (player == null || !player.isOnline() || context == null) return false;
        Kit kit = this.kits.getKit(context.kitName());
        if (kit == null || !kit.isEnabled()) return false;
        Profile profile = this.profiles.getProfile(player.getUniqueId());
        if (profile == null || profile.getParty() != null || profile.getGameEvent() != null
                || profile.getTournament() != null || profile.getFfaMatch() != null || profile.getQueueProfile() != null) return false;
        if (profile.getMatch() == null) return profile.getState() == ProfileState.LOBBY;
        Match match = profile.getMatch();
        return context.token().equals(match.getDuelRematchToken()) && match.isDirectDuel() && match.canEndMatch()
                && (match.getState() == MatchState.ENDING_MATCH || match.getState() == MatchState.ENDING_ROUND);
    }

    /** Validation finishes before either player is released from their result screen. */
    public boolean releaseForAcceptance(DuelRequest request) {
        if (!canRematch(request.getSender(), request.getTarget(), request.getKit(), request.getRematchToken())) return false;
        for (Player player : List.of(request.getSender(), request.getTarget())) {
            Profile profile = this.profiles.getProfile(player.getUniqueId());
            if (profile.getMatch() != null && !profile.getMatch().releasePlayerForPlayAgain(player)) return false;
        }
        return true;
    }

    public void clearForMatch(Match match) {
        match.getParticipants().forEach(participant -> participant.getAllPlayers().forEach(player -> clear(player.getUuid())));
    }

    public void giveItem(Match source, Player player, int slot) {
        Context context = this.contexts.get(player.getUniqueId());
        if (context == null || !context.token().equals(source.getDuelRematchToken())) return;
        giveItem(player, context, slot);
    }

    private void giveItem(Player player, Context context, int slot) {
        if (!isReady(player, context)) return;
        ItemStack item = createItem(player, context);
        removeItems(player);
        player.getInventory().setItem(slot, item);
        player.updateInventory();
    }

    public void restoreLobbyItem(Player player) {
        Context context = this.contexts.get(player.getUniqueId());
        Profile profile = this.profiles.getProfile(player.getUniqueId());
        if (context != null && profile != null && profile.getState() == ProfileState.LOBBY) {
            giveItem(player, context, 3);
        }
    }

    private DuelRequest incoming(Player player, Context context) {
        return this.requests.getDuelRequests().stream()
                .filter(request -> !request.isParty() && !request.hasExpired()
                        && context.token().equals(request.getRematchToken())
                        && request.getTarget().getUniqueId().equals(player.getUniqueId())
                        && request.getSender().getUniqueId().equals(context.opponent())
                        && request.getKit().getName().equals(context.kitName()))
                .findFirst().orElse(null);
    }

    private ItemStack createItem(Player player, Context context) {
        boolean accept = incoming(player, context) != null;
        ItemStack item = new ItemStack(accept ? Material.DIAMOND : Material.EMERALD);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(CC.translate(accept ? "&6&lAccept Rematch" : "&6&lRematch"));
        Kit kit = this.kits.getKit(context.kitName());
        meta.setLore(List.of(
                CC.translate(accept ? "&7Right-click to accept the duel request." : "&7Right-click to send a duel request."),
                CC.translate("&7Kit: &f" + (kit == null ? context.kitName() : kit.getDisplayName())),
                CC.translate("&7Opponent: &f" + context.opponentName())));
        meta.getPersistentDataContainer().set(new NamespacedKey(this.plugin, TOKEN_KEY), PersistentDataType.STRING, context.token().toString());
        meta.getPersistentDataContainer().set(new NamespacedKey(this.plugin, OWNER_KEY), PersistentDataType.STRING, player.getUniqueId().toString());
        item.setItemMeta(meta);
        return item;
    }

    public static boolean isRematchItem(ItemStack item) {
        return item != null && (item.getType() == Material.EMERALD || item.getType() == Material.DIAMOND)
                && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(
                new NamespacedKey(AlleyPlugin.getInstance(), TOKEN_KEY), PersistentDataType.STRING);
    }

    public void refreshItem(Player player) {
        Context context = this.contexts.get(player.getUniqueId());
        if (context == null || !isReady(player, context)) return;
        ItemStack replacement = createItem(player, context);
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            ItemStack current = player.getInventory().getItem(slot);
            if (isRematchItem(current) && !replacement.equals(current)) player.getInventory().setItem(slot, replacement.clone());
        }
    }

    private void removeItems(Player player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (isRematchItem(player.getInventory().getItem(slot))) player.getInventory().setItem(slot, null);
        }
    }

    private void clear(UUID uuid) {
        Context context = this.contexts.remove(uuid);
        if (context != null) this.requests.getDuelRequests().removeIf(request -> context.token().equals(request.getRematchToken()));
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) removeItems(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)
                || !isRematchItem(event.getItem())) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        Context context = this.contexts.get(player.getUniqueId());
        ItemMeta meta = event.getItem().getItemMeta();
        String token = meta.getPersistentDataContainer().get(new NamespacedKey(this.plugin, TOKEN_KEY), PersistentDataType.STRING);
        String owner = meta.getPersistentDataContainer().get(new NamespacedKey(this.plugin, OWNER_KEY), PersistentDataType.STRING);
        if (context == null || !context.token().toString().equals(token) || !player.getUniqueId().toString().equals(owner)
                || !isReady(player, context)) {
            player.sendMessage(CC.translate("&cThat rematch is no longer available."));
            removeItems(player);
            return;
        }
        Player opponent = Bukkit.getPlayer(context.opponent());
        Kit kit = this.kits.getKit(context.kitName());
        if (opponent == null || kit == null || !kit.isEnabled()
                || !canRematch(player, opponent, kit, context.token())) {
            player.sendMessage(CC.translate("&cYour opponent or this rematch is no longer available."));
            return;
        }
        DuelRequest request = incoming(player, context);
        if (request != null) {
            this.requests.acceptPendingRequest(request);
        } else if (event.getItem().getType() == Material.DIAMOND) {
            refreshItem(player);
            player.sendMessage(CC.translate("&cThat rematch request has expired."));
        } else {
            this.requests.createAndSendRematchRequest(player, opponent, kit, context.token());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (isRematchItem(event.getItemDrop().getItemStack())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (isRematchItem(event.getCurrentItem()) || isRematchItem(event.getCursor())
                || (event.getHotbarButton() >= 0 && isRematchItem(event.getWhoClicked().getInventory().getItem(event.getHotbarButton())))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (isRematchItem(event.getOldCursor())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        if (isRematchItem(event.getMainHandItem()) || isRematchItem(event.getOffHandItem())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        removeItems(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        for (Map.Entry<UUID, Context> entry : Map.copyOf(this.contexts).entrySet()) {
            if (entry.getKey().equals(uuid) || entry.getValue().opponent().equals(uuid)) clear(entry.getKey());
        }
    }
}
