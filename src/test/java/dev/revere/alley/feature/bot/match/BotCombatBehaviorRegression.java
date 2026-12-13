package dev.revere.alley.feature.bot.match;

import dev.revere.alley.feature.bot.BotAiMode;
import dev.revere.alley.feature.bot.BotDifficultyProfile;
import dev.revere.alley.feature.bot.internal.BotServiceImpl;
import dev.revere.alley.feature.kit.Kit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.UUID;

/** Checks AI decisions with initialized Paper registries and no native Bot. */
public final class BotCombatBehaviorRegression {
    public static void main(String[] args) throws ReflectiveOperationException {
        ItemStack[] contents = new ItemStack[36];
        ItemStack[] hand = {item(Material.AIR)};
        double[] health = {2.0D};
        PlayerInventory inventory = (PlayerInventory) Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "getStorageContents" -> contents;
                    case "getItemInMainHand" -> hand[0];
                    default -> throw new AssertionError("Unexpected inventory call: " + method.getName());
                });
        UUID id = UUID.randomUUID();
        Player bot = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getInventory" -> inventory;
                    case "getHealth" -> health[0];
                    default -> throw new AssertionError("Unexpected player call: " + method.getName());
                });
        YamlConfiguration config = new YamlConfiguration();
        Kit kit = new Kit("test", "test", "", "", "", null, null, 0, null, null, null);
        BotMatchSession session = new BotMatchSession(new BotServiceImpl(), bot, kit, null,
                BotDifficultyProfile.fromConfig("hard", config), config, null);
        set(session, "bot", bot);
        set(session, "aiMode", BotAiMode.POTPVP);
        set(session, "ticks", 100);
        set(session, "foodSlot", 2);
        set(session, "foodFinishTick", 120);
        check(!call(session, "needsPriorityHealing"), "Empty inventory repeatedly interrupted eating");
        check(session.getFoodSlot() == 2, "Healing decision cancelled the ongoing meal");

        contents[0] = item(Material.SPLASH_POTION);
        check(call(session, "needsPriorityHealing"), "Available healing could not interrupt eating");
        set(session, "nextHealTick", 110);
        check(!call(session, "needsPriorityHealing"), "Healing cooldown repeatedly interrupted eating");
        contents[0] = null;
        set(session, "healingRecoveryTick", 105);
        check(call(session, "needsPriorityHealing"), "Last potion's in-flight recovery was abandoned");
        set(session, "healingRecoveryTick", 0);
        contents[0] = item(Material.GOLDEN_APPLE);
        check(call(session, "needsPriorityHealing"), "Available apple was ignored");
        set(session, "nextGoldenAppleTick", 110);
        check(!call(session, "needsPriorityHealing"), "Apple cooldown repeatedly interrupted eating");
        health[0] = 20.0D;
        check(!call(session, "needsPriorityHealing"), "Healthy Bot entered priority healing");

        check(call(session, "isHoldingMeleeWeapon"), "Empty-hand Sumo attack was filtered");
        hand[0] = item(Material.DIAMOND_SWORD);
        check(call(session, "isHoldingMeleeWeapon"), "Sword attack was filtered");
        hand[0] = item(Material.COOKED_BEEF);
        check(!call(session, "isHoldingMeleeWeapon"), "Bot attacked while holding food");
        System.out.println("PASS: depleted healing, healing cooldowns/recovery and empty-hand attacks");
    }

    private static ItemStack item(Material type) {
        return new ItemStack() {
            @Override public Material getType() { return type; }
            @Override public ItemMeta getItemMeta() {
                return (PotionMeta) Proxy.newProxyInstance(PotionMeta.class.getClassLoader(), new Class<?>[]{PotionMeta.class},
                        (proxy, method, args) -> {
                            if (method.getName().equals("getBasePotionType")) return PotionType.HEALING;
                            throw new AssertionError(method.getName());
                        });
            }
        };
    }

    private static void set(BotMatchSession session, String name, Object value) throws ReflectiveOperationException {
        Field field = BotMatchSession.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(session, value);
    }

    private static boolean call(BotMatchSession session, String name) throws ReflectiveOperationException {
        Method method = BotMatchSession.class.getDeclaredMethod(name);
        method.setAccessible(true);
        return (boolean) method.invoke(session);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
