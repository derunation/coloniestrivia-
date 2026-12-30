package com.derunation.coloniestrivia.employment;

import com.minecolonies.api.colony.buildings.modules.settings.ISetting;
import com.minecolonies.api.colony.buildings.modules.settings.ISettingKey;
import com.minecolonies.core.colony.buildings.modules.SettingsModule;
import net.minecraft.server.level.ServerPlayer;

/**
 * Persistent settings page for archery ranges and combat academies. Marking the module dirty on a
 * setting update makes the new value survive a colony save immediately.
 */
public final class TrainingSettingsModule extends SettingsModule {
    @Override
    public void updateSetting(
        ISettingKey<?> settingKey, ISetting<?> value, ServerPlayer sender
    ) {
        super.updateSetting(settingKey, value, sender);
        this.markDirty();
    }
}
