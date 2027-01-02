package com.derunation.coloniestrivia.enchant;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.IBuildingModuleView;
import com.minecolonies.api.colony.buildings.modules.settings.ISettingKey;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;
import com.minecolonies.core.colony.buildings.modules.SettingsModule;
import com.minecolonies.core.colony.buildings.modules.settings.SettingKey;
import com.minecolonies.core.colony.buildings.modules.settings.StringSetting;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Per-enchanter-building settings. The settings live in a normal MineColonies
 * {@link SettingsModule}, so they are persisted in the building NBT and synchronised to the
 * building view automatically.
 */
public final class EnchanterSettings {
    public static final ISettingKey<StringSetting> WORK_MODE =
        new SettingKey<>(StringSetting.class,
            ResourceLocation.fromNamespaceAndPath(ColoniesTrivia.MODID, "enchanter_work_mode"));
    public static final ISettingKey<StringSetting> PRIORITY =
        new SettingKey<>(StringSetting.class,
            ResourceLocation.fromNamespaceAndPath(ColoniesTrivia.MODID, "enchanter_priority"));

    public static final String WORK_RANDOM = "coloniestrivia.enchanter.work.random";
    public static final String WORK_REQUEST = "coloniestrivia.enchanter.work.request";
    public static final String PRIORITY_MANA = "coloniestrivia.enchanter.priority.mana";
    /** Uses the MineColonies ancient-tome item translation key as requested. */
    public static final String PRIORITY_ANCIENT = "item.minecolonies.ancienttome";

    public static final String SETTINGS_MODULE_KEY = "coloniestrivia_enchanter_settings";
    public static final String RESOLVER_MODULE_KEY = "coloniestrivia_enchanter_resolver";

    public static final BuildingEntry.ModuleProducer<SettingsModule, SettingsModuleView> SETTINGS_MODULE =
        new BuildingEntry.ModuleProducer<>(
            SETTINGS_MODULE_KEY,
            () -> {
                SettingsModule module = new SettingsModule();
                module.with(WORK_MODE, new StringSetting(WORK_RANDOM, WORK_REQUEST));
                module.with(PRIORITY, new StringSetting(PRIORITY_MANA, PRIORITY_ANCIENT));
                return module;
            },
            () -> SettingsModuleView::new
        );

    public static final BuildingEntry.ModuleProducer<EnchanterEnchantModule, IBuildingModuleView> RESOLVER_MODULE =
        new BuildingEntry.ModuleProducer<>(
            RESOLVER_MODULE_KEY,
            EnchanterEnchantModule::new,
            null
        );

    private EnchanterSettings() {
    }

    /** Forces this class and its module producers to load during mod construction. */
    public static void init() {
    }

    /**
     * Adds the settings page and the request-resolver module to the MineColonies enchanter. The
     * building entry is modified before it produces a building/view, which also covers buildings
     * that already exist in old saves.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void ensureProducers(BuildingEntry entry) {
        if (entry == null) {
            return;
        }
        ResourceLocation id = entry.getRegistryName();
        if (!"minecolonies".equals(id.getNamespace()) || !"enchanter".equals(id.getPath())) {
            return;
        }
        List<BuildingEntry.ModuleProducer> producers = entry.getModuleProducers();
        boolean hasSettings = false;
        boolean hasResolver = false;
        for (BuildingEntry.ModuleProducer producer : producers) {
            if (producer == SETTINGS_MODULE || SETTINGS_MODULE_KEY.equals(producer.key)) {
                hasSettings = true;
            }
            if (producer == RESOLVER_MODULE || RESOLVER_MODULE_KEY.equals(producer.key)) {
                hasResolver = true;
            }
        }
        if (!hasSettings) {
            producers.add(SETTINGS_MODULE);
        }
        if (!hasResolver) {
            producers.add(RESOLVER_MODULE);
        }
    }

    public static SettingsModule settings(IBuilding building) {
        if (building == null || !building.hasModule(SETTINGS_MODULE)) {
            return null;
        }
        try {
            return building.getModule(SETTINGS_MODULE);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public static String workMode(IBuilding building) {
        SettingsModule module = settings(building);
        if (module == null) {
            return WORK_RANDOM;
        }
        String value = module.getSettingValueOrDefault(WORK_MODE, WORK_RANDOM);
        return value == null ? WORK_RANDOM : value;
    }

    public static boolean isRequestMode(IBuilding building) {
        return WORK_REQUEST.equals(workMode(building));
    }

    public static boolean prefersMana(IBuilding building) {
        SettingsModule module = settings(building);
        if (module == null) {
            return true;
        }
        String value = module.getSettingValueOrDefault(PRIORITY, PRIORITY_MANA);
        return !PRIORITY_ANCIENT.equals(value);
    }
}
