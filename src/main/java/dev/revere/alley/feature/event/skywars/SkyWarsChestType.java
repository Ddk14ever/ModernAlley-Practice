package dev.revere.alley.feature.event.skywars;

import dev.revere.alley.feature.kit.Kit;
import org.bukkit.Material;

public enum SkyWarsChestType {
    NORMAL("Normal Chest", Material.CHEST),
    PREMIUM("Premium Chest", Material.TRAPPED_CHEST);

    private final String displayName;
    private final Material material;

    SkyWarsChestType(String displayName, Material material) {
        this.displayName = displayName;
        this.material = material;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public Material getMaterial() {
        return this.material;
    }

    public String getResourceKitName(Kit kit) {
        return this == NORMAL ? kit.getSkyWarsResourceKit() : kit.getSkyWarsPremiumResourceKit();
    }

    public void setResourceKitName(Kit kit, String name) {
        if (this == NORMAL) {
            kit.setSkyWarsResourceKit(name);
        } else {
            kit.setSkyWarsPremiumResourceKit(name);
        }
    }
}
