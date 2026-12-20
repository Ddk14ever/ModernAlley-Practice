package dev.revere.alley.feature.match.combat.legacy;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.ListenerOptions;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.WrappedDataValue;
import com.comphenix.protocol.wrappers.WrappedDataWatcher;
import dev.revere.alley.AlleyPlugin;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps server consumption native while spoofing the local 1.8 run-eating state. */
final class LegacyFoodUseController implements Listener {
    private static final byte USING_ITEM_FLAG = 0x01;
    private static final long CLIENT_USE_INTERRUPT_TICKS = 5L;
    private static final long RELEASE_CONFIRM_TICKS = 2L;

    private final LegacyCombatService service;
    private final Set<UUID> interruptedPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> retryBlockedPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> rightUseHeldPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> activityAfterReleasePlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, EquipmentSlot> useHands = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> releaseGenerations = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> releaseTicks = new ConcurrentHashMap<>();
    private Method getHandleMethod;
    private Method getEntityDataMethod;
    private Method entityDataGetMethod;
    private Method accessorIdMethod;
    private Field livingFlagsField;
    private Object livingFlagsAccessor;
    private Integer livingFlagsIndex;
    private boolean warningLogged;

    LegacyFoodUseController(LegacyCombatService service) {
        this.service = service;
        Bukkit.getPluginManager().registerEvents(this, AlleyPlugin.getInstance());
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(
                AlleyPlugin.getInstance(), ListenerPriority.HIGHEST,
                PacketType.Play.Server.ENTITY_METADATA) {
            @Override
            public void onPacketSending(PacketEvent event) {
                filterUsingMetadata(event);
            }
        });
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(
                AlleyPlugin.getInstance(), ListenerPriority.HIGHEST,
                PacketType.Play.Client.USE_ITEM) {
            @Override
            public void onPacketReceiving(PacketEvent event) {
                if (interruptedPlayers.contains(event.getPlayer().getUniqueId())) {
                    event.setCancelled(true);
                }
            }
        });
        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(
                AlleyPlugin.getInstance(), ListenerPriority.LOWEST,
                List.of(PacketType.Play.Client.BLOCK_DIG, PacketType.Play.Client.USE_ENTITY,
                        PacketType.Play.Client.ARM_ANIMATION, PacketType.Play.Client.USE_ITEM),
                ListenerOptions.SYNC) {
            @Override
            public void onPacketReceiving(PacketEvent event) {
                Player player = event.getPlayer();
                UUID playerId = player.getUniqueId();
                if (!LegacyFoodUseController.this.service.hasOldFood(playerId)) return;
                if (event.getPacketType() == PacketType.Play.Client.USE_ITEM) {
                    EnumWrappers.Hand hand = event.getPacket().getHands().readSafely(0);
                    if (hand == null) hand = EnumWrappers.Hand.MAIN_HAND;
                    EquipmentSlot equipmentSlot = hand == EnumWrappers.Hand.OFF_HAND
                            ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
                    ItemStack held = equipmentSlot == EquipmentSlot.OFF_HAND
                            ? player.getInventory().getItemInOffHand()
                            : player.getInventory().getItemInMainHand();
                    if (!canConsume(player, held)) {
                        rightUseHeldPlayers.remove(playerId);
                        useHands.remove(playerId);
                        return;
                    }
                    useHands.put(playerId, equipmentSlot);
                    rightUseHeldPlayers.add(playerId);
                    releaseTicks.remove(playerId);
                    releaseGenerations.merge(playerId, 1, Integer::sum);
                    activityAfterReleasePlayers.remove(playerId);
                    scheduleResume(player, 1L);
                    return;
                }
                if (event.getPacketType() == PacketType.Play.Client.USE_ENTITY) {
                    if (event.getPacket().getEntityUseActions().readSafely(0)
                            == EnumWrappers.EntityUseAction.ATTACK) {
                        noteNonReleaseActivity(player, playerId);
                    }
                    return;
                }

                if (event.getPacketType() == PacketType.Play.Client.ARM_ANIMATION) {
                    noteNonReleaseActivity(player, playerId);
                    return;
                }

                EnumWrappers.PlayerDigType action = event.getPacket().getPlayerDigTypes().readSafely(0);
                if (action == EnumWrappers.PlayerDigType.START_DESTROY_BLOCK) {
                    noteNonReleaseActivity(player, playerId);
                    return;
                }
                if (action != EnumWrappers.PlayerDigType.RELEASE_USE_ITEM
                        || (!rightUseHeldPlayers.contains(playerId) && !isConsuming(player))) return;

                // Defer a release briefly. Legacy clients can send it alongside
                // attack/swing packets even while right-click remains held.
                event.setCancelled(true);
                int generation = releaseGenerations.merge(playerId, 1, Integer::sum);
                releaseTicks.put(playerId, Bukkit.getCurrentTick());
                activityAfterReleasePlayers.remove(playerId);
                AlleyPlugin.getInstance().getServer().getScheduler().runTaskLater(
                        AlleyPlugin.getInstance(), () -> finishPendingRelease(player, playerId, generation),
                        RELEASE_CONFIRM_TICKS);
            }
        });
    }

    private void noteNonReleaseActivity(Player player, UUID playerId) {
        if (this.rightUseHeldPlayers.contains(playerId)) this.scheduleResume(player, 1L);
        Integer releaseTick = this.releaseTicks.get(playerId);
        if (releaseTick != null && Bukkit.getCurrentTick() - releaseTick <= RELEASE_CONFIRM_TICKS) {
            this.activityAfterReleasePlayers.add(playerId);
            this.scheduleResume(player, 1L);
        }
    }

    private void finishPendingRelease(Player player, UUID playerId, int generation) {
        if (!Integer.valueOf(generation).equals(this.releaseGenerations.get(playerId))) return;
        this.releaseTicks.remove(playerId);
        if (this.activityAfterReleasePlayers.remove(playerId)) {
            this.rightUseHeldPlayers.add(playerId);
            this.scheduleResume(player, 1L);
            return;
        }

        this.rightUseHeldPlayers.remove(playerId);
        this.useHands.remove(playerId);
        if (player.isOnline() && isConsuming(player)) player.clearActiveItem();
    }

    private void scheduleResume(Player player, long delayTicks) {
        UUID playerId = player.getUniqueId();
        AlleyPlugin.getInstance().getServer().getScheduler().runTaskLater(
                AlleyPlugin.getInstance(), () -> {
                    if (!player.isOnline() || !this.service.hasOldFood(playerId)
                            || !this.rightUseHeldPlayers.contains(playerId) || isConsuming(player)
                            || player.hasActiveItem()) return;

                    EquipmentSlot hand = this.useHands.getOrDefault(playerId, EquipmentSlot.HAND);
                    ItemStack held = hand == EquipmentSlot.OFF_HAND
                            ? player.getInventory().getItemInOffHand()
                            : player.getInventory().getItemInMainHand();
                    if (!canConsume(player, held)) {
                        clearTracking(player);
                        return;
                    }
                    player.startUsingItem(hand);
                }, delayTicks);
    }

    void clearTracking(Player player) {
        UUID playerId = player.getUniqueId();
        this.rightUseHeldPlayers.remove(playerId);
        this.activityAfterReleasePlayers.remove(playerId);
        this.useHands.remove(playerId);
        this.releaseTicks.remove(playerId);
        this.releaseGenerations.remove(playerId);
        this.interruptedPlayers.remove(playerId);
        this.retryBlockedPlayers.remove(playerId);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onHeldSlotChange(PlayerItemHeldEvent event) {
        clearTracking(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onHandSwap(PlayerSwapHandItemsEvent event) {
        clearTracking(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onPlayerDeath(PlayerDeathEvent event) {
        clearTracking(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onItemConsume(PlayerItemConsumeEvent event) {
        clearTracking(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private void onStopUsingItem(PlayerStopUsingItemEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        if (!this.service.hasOldFood(playerId) || !this.rightUseHeldPlayers.contains(playerId)
                || this.releaseTicks.containsKey(playerId) || !isConsumable(event.getItem())) return;
        scheduleResume(player, 1L);
    }

    @EventHandler
    private void onPlayerQuit(PlayerQuitEvent event) {
        clearTracking(event.getPlayer());
    }

    void interruptUse(Player player) {
        if (!isConsuming(player)) return;

        UUID playerId = player.getUniqueId();
        if (this.retryBlockedPlayers.contains(playerId)
                || !this.interruptedPlayers.add(playerId)) return;

        try {
            sendClientUsingState(player, false);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            this.interruptedPlayers.remove(playerId);
            logWarning(exception);
            return;
        }

        maintainClientInterrupt(player, playerId, CLIENT_USE_INTERRUPT_TICKS - 1L);
        if (this.rightUseHeldPlayers.contains(playerId)) scheduleResume(player, 1L);
    }

    private void maintainClientInterrupt(Player player, UUID playerId, long remainingTicks) {
        AlleyPlugin plugin = AlleyPlugin.getInstance();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!this.interruptedPlayers.contains(playerId)) return;
            if (!player.isOnline() || !player.hasActiveItem()) {
                finishClientInterrupt(player, playerId, false);
                return;
            }
            if (remainingTicks <= 0L) {
                finishClientInterrupt(player, playerId, true);
                return;
            }

            try {
                sendClientUsingState(player, false);
            } catch (ReflectiveOperationException | RuntimeException exception) {
                this.interruptedPlayers.remove(playerId);
                logWarning(exception);
                return;
            }
            maintainClientInterrupt(player, playerId, remainingTicks - 1L);
        }, 1L);
    }

    private void finishClientInterrupt(Player player, UUID playerId, boolean restoreUsingState) {
        this.interruptedPlayers.remove(playerId);
        if (restoreUsingState && player.isOnline() && player.hasActiveItem()) {
            try {
                sendClientUsingState(player, true);
            } catch (ReflectiveOperationException | RuntimeException exception) {
                logWarning(exception);
            }
        }

        this.retryBlockedPlayers.add(playerId);
        AlleyPlugin plugin = AlleyPlugin.getInstance();
        plugin.getServer().getScheduler().runTask(plugin,
                () -> this.retryBlockedPlayers.remove(playerId));
    }

    private void filterUsingMetadata(PacketEvent event) {
        Player viewer = event.getPlayer();
        if (!this.interruptedPlayers.contains(viewer.getUniqueId())) return;

        try {
            PacketContainer original = event.getPacket();
            Integer entityId = original.getIntegers().readSafely(0);
            if (entityId == null || entityId != viewer.getEntityId()) return;

            PacketContainer filtered = original.deepClone();
            List<WrappedDataValue> values = filtered.getDataValueCollectionModifier().readSafely(0);
            if (values == null || values.isEmpty()) return;

            int flagsIndex = getLivingFlagsIndex();
            boolean changed = false;
            List<WrappedDataValue> filteredValues = new ArrayList<>(values.size());
            for (WrappedDataValue value : values) {
                Object rawValue = value.getValue();
                if (value.getIndex() == flagsIndex && rawValue instanceof Byte flags) {
                    rawValue = (byte) (flags & ~USING_ITEM_FLAG);
                    changed = true;
                }
                filteredValues.add(new WrappedDataValue(
                        value.getIndex(), value.getSerializer(), rawValue));
            }

            if (changed) {
                filtered.getDataValueCollectionModifier().write(0, filteredValues);
                event.setPacket(filtered);
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logWarning(exception);
        }
    }

    private void sendClientUsingState(Player player, boolean using) throws ReflectiveOperationException {
        Object handle = getHandle(player);
        Object entityData = getEntityData(handle);
        Object accessor = getLivingFlagsAccessor();
        byte serverFlags = ((Number) getEntityDataValue(entityData, accessor)).byteValue();
        byte clientFlags = using
                ? (byte) (serverFlags | USING_ITEM_FLAG)
                : (byte) (serverFlags & ~USING_ITEM_FLAG);

        var protocolManager = ProtocolLibrary.getProtocolManager();
        PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.ENTITY_METADATA);
        packet.getIntegers().write(0, player.getEntityId());
        WrappedDataWatcher.Serializer serializer = WrappedDataWatcher.Registry.get(Byte.class);
        packet.getDataValueCollectionModifier().write(0, List.of(
                new WrappedDataValue(getLivingFlagsIndex(), serializer, clientFlags)));
        protocolManager.sendServerPacket(player, packet, false);
    }

    private boolean isConsuming(Player player) {
        if (!player.hasActiveItem()) return false;
        return isConsumable(player.getActiveItem());
    }

    private boolean isConsumable(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        Consumable consumable = item.getData(DataComponentTypes.CONSUMABLE);
        if (consumable == null) return false;
        ItemUseAnimation animation = consumable.animation();
        return animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK;
    }

    private boolean canConsume(Player player, ItemStack item) {
        if (!isConsumable(item)) return false;
        FoodProperties food = item.getData(DataComponentTypes.FOOD);
        return food == null || food.canAlwaysEat() || player.getFoodLevel() < 20;
    }

    private Object getHandle(Player player) throws ReflectiveOperationException {
        if (this.getHandleMethod == null) {
            this.getHandleMethod = player.getClass().getMethod("getHandle");
        }
        return this.getHandleMethod.invoke(player);
    }

    private Object getEntityData(Object handle) throws ReflectiveOperationException {
        if (this.getEntityDataMethod == null) {
            this.getEntityDataMethod = handle.getClass().getMethod("getEntityData");
        }
        return this.getEntityDataMethod.invoke(handle);
    }

    private Object getLivingFlagsAccessor() throws ReflectiveOperationException {
        if (this.livingFlagsAccessor == null) {
            Class<?> livingEntityClass = Class.forName("net.minecraft.world.entity.LivingEntity");
            this.livingFlagsField = livingEntityClass.getDeclaredField("DATA_LIVING_ENTITY_FLAGS");
            this.livingFlagsField.setAccessible(true);
            this.livingFlagsAccessor = this.livingFlagsField.get(null);
        }
        return this.livingFlagsAccessor;
    }

    private int getLivingFlagsIndex() throws ReflectiveOperationException {
        if (this.livingFlagsIndex == null) {
            Object accessor = getLivingFlagsAccessor();
            if (this.accessorIdMethod == null) {
                this.accessorIdMethod = accessor.getClass().getMethod("id");
            }
            this.livingFlagsIndex = ((Number) this.accessorIdMethod.invoke(accessor)).intValue();
        }
        return this.livingFlagsIndex;
    }

    private Object getEntityDataValue(Object entityData, Object accessor) throws ReflectiveOperationException {
        if (this.entityDataGetMethod == null) {
            Class<?> accessorClass = Class.forName("net.minecraft.network.syncher.EntityDataAccessor");
            this.entityDataGetMethod = entityData.getClass().getMethod("get", accessorClass);
        }
        return this.entityDataGetMethod.invoke(entityData, accessor);
    }

    private void logWarning(Throwable exception) {
        if (this.warningLogged) return;
        this.warningLogged = true;
        AlleyPlugin.getInstance().getLogger().warning(
                "Unable to control legacy run-eating metadata: "
                        + exception.getClass().getSimpleName());
    }
}
