package dev.revere.alley.feature.kit.setting.types.visual;

import dev.revere.alley.feature.kit.Kit;
import dev.revere.alley.feature.kit.setting.KitSetting;
import dev.revere.alley.feature.kit.setting.annotation.KitSettingData;

@KitSettingData(name = "EnemyNametag", description = "Shows enemy nametags during combat.", enabled = true)
public class KitSettingEnemyNametag extends KitSetting {
    public static boolean isVisible(Kit kit) {
        KitSettingEnemyNametag setting = kit.getSetting(KitSettingEnemyNametag.class);
        return setting == null || setting.isEnabled();
    }
}
