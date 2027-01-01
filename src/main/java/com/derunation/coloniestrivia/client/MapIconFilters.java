package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.ColoniesTrivia;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Per-map-mode visibility toggles. Mode 0 is the surface layer (Diorama layer ==
 * Integer.MIN_VALUE); mode 1 is a cave slice.
 *
 * <p>The ordinary map keeps the original hut three-state switch. Only inside the planner the
 * same middle button becomes the "Icons: Filtered / All" switch; Filtered hides markers marked
 * hidden with the planner's visibility button. The two modes are stored independently so
 * switching the planner on/off never rewrites the ordinary map's hut visibility.</p>
 */
public final class MapIconFilters {
    public enum HutMode {
        OFF,
        PRIMARY,
        FULL;

        public HutMode next() {
            return switch (this) {
                case OFF -> PRIMARY;
                case PRIMARY -> FULL;
                case FULL -> OFF;
            };
        }
    }

    public enum IconMode {
        FILTER,
        FULL,
        HIDDEN;

        public IconMode next(boolean allowHidden) {
            return switch (this) {
                case FULL -> FILTER;
                case FILTER -> allowHidden ? HIDDEN : FULL;
                case HIDDEN -> FULL;
            };
        }
    }

    private static final HutMode[] HUT_MODES = {HutMode.FULL, HutMode.OFF};
    private static final IconMode[] ICON_MODES = {IconMode.FILTER, IconMode.FILTER};
    private static final boolean[] SHOW_CITIZENS = {true, false};
    private static final boolean[] SHOW_DECORATIONS = {false, false};
    private static boolean DEPLOY_GUARD_SELECTION;
    private static boolean RECRUIT_FILL_ONLY = true;
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("coloniestrivia-filters.properties");

    static {
        load();
    }

    private MapIconFilters() {
    }

    private static int mode(int layer) {
        return layer == Integer.MIN_VALUE ? 0 : 1;
    }

    private static boolean filteringUnlocked() {
        return BuildPlanner.isInformationFilteringUnlocked();
    }

    public static HutMode hutMode(int layer) {
        return filteringUnlocked() ? HUT_MODES[mode(layer)] : HutMode.FULL;
    }

    /** Ordinary map: true when the old hut layer is not OFF. Fields follow this master switch. */
    public static boolean showIcons(int layer) {
        return !filteringUnlocked() || HUT_MODES[mode(layer)] != HutMode.OFF;
    }

    /** Ordinary map: children are shown in FULL mode only; PRIMARY keeps main huts. */
    public static boolean showChildren(int layer) {
        return !filteringUnlocked() || HUT_MODES[mode(layer)] == HutMode.FULL;
    }

    public static void cycleHutMode(int layer) {
        if (!filteringUnlocked()) {
            return;
        }
        int mode = mode(layer);
        HUT_MODES[mode] = HUT_MODES[mode].next();
        save();
    }

    /** Planner-only icon mode. */
    public static IconMode iconMode(int layer) {
        return ICON_MODES[mode(layer)];
    }

    /**
     * Hidden is a Deploy-only third state. Other planner pages and the ordinary map treat a
     * persisted HIDDEN value as FILTER so they never lose all of their icons.
     */
    public static IconMode effectiveIconMode(int layer) {
        IconMode stored = ICON_MODES[mode(layer)];
        if (stored == IconMode.HIDDEN && !BuildPlanner.isDeployMode()) {
            stored = IconMode.FILTER;
        }
        return filteringUnlocked() ? stored : IconMode.FULL;
    }

    /** Planner-only: true when markers hidden via the row visibility button should be skipped. */
    public static boolean hidesMarkers(int layer) {
        return effectiveIconMode(layer) == IconMode.FILTER;
    }

    public static void toggleIconMode(int layer, boolean allowHidden) {
        if (!filteringUnlocked()) {
            return;
        }
        int mode = mode(layer);
        ICON_MODES[mode] = ICON_MODES[mode].next(allowHidden);
        save();
    }

    /** Planner layout helper; ordinary map uses the old hut three-state checks instead. */
    public static boolean isMarkerShownByIconMode(MapIcon marker, int layer) {
        IconMode effective = effectiveIconMode(layer);
        if (effective == IconMode.HIDDEN) {
            return BuildPlanner.isSelected(marker);
        }
        return effective != IconMode.FILTER || !HiddenIcons.isHidden(marker);
    }

    public static boolean showCitizens(int layer) {
        return SHOW_CITIZENS[mode(layer)];
    }

    public static boolean showDecorations(int layer) {
        return SHOW_DECORATIONS[mode(layer)];
    }

    public static boolean anyDecorationsEnabled() {
        return SHOW_DECORATIONS[0] || SHOW_DECORATIONS[1];
    }

    public static void toggleCitizens(int layer) {
        int mode = mode(layer);
        SHOW_CITIZENS[mode] = !SHOW_CITIZENS[mode];
        save();
    }

    public static void toggleDecorations(int layer) {
        int mode = mode(layer);
        SHOW_DECORATIONS[mode] = !SHOW_DECORATIONS[mode];
        save();
    }

    public static boolean deployGuardSelection() {
        return DEPLOY_GUARD_SELECTION;
    }

    public static void setDeployGuardSelection(boolean value) {
        if (DEPLOY_GUARD_SELECTION == value) {
            return;
        }
        DEPLOY_GUARD_SELECTION = value;
        save();
    }

    public static boolean recruitFillOnly() {
        return RECRUIT_FILL_ONLY;
    }

    public static void setRecruitFillOnly(boolean value) {
        if (RECRUIT_FILL_ONLY == value) {
            return;
        }
        RECRUIT_FILL_ONLY = value;
        save();
    }

    private static void load() {
        if (!Files.isRegularFile(FILE)) {
            return;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(FILE)) {
            properties.load(input);
            HUT_MODES[0] = readHutMode(properties, "hutModeSurface", "showHutsSurface", "showChildrenSurface", HutMode.FULL);
            HUT_MODES[1] = readHutMode(properties, "hutModeCave", "showHutsCave", "showChildrenCave", HutMode.OFF);
            ICON_MODES[0] = readIconMode(properties, "iconModeSurface", IconMode.FILTER);
            ICON_MODES[1] = readIconMode(properties, "iconModeCave", IconMode.FILTER);
            // 0.0.8 and earlier saved showCitizensSurface/showCitizensCave. Respect an explicit
            // surface off state, but use the new cave default (off) unless a new key exists.
            SHOW_CITIZENS[0] = readBoolean(properties, "citizensSurface",
                readBoolean(properties, "showCitizensSurface", true));
            SHOW_CITIZENS[1] = readBoolean(properties, "citizensCave", false);
            SHOW_DECORATIONS[0] = readBoolean(properties, "decorationsSurface", false);
            SHOW_DECORATIONS[1] = readBoolean(properties, "decorationsCave", false);
            DEPLOY_GUARD_SELECTION = readBoolean(properties, "deployGuardSelection", false);
            RECRUIT_FILL_ONLY = readBoolean(properties, "recruitFillOnly", true);
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not read map icon filter settings from {}", FILE, exception);
        }
    }

    private static HutMode readHutMode(
        Properties properties, String key, String legacyVisibleKey, String legacyChildrenKey, HutMode fallback
    ) {
        String value = properties.getProperty(key);
        if (value != null) {
            try {
                return HutMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                return fallback;
            }
        }
        if (!properties.containsKey(legacyVisibleKey)) {
            return fallback;
        }
        boolean visible = readBoolean(properties, legacyVisibleKey, false);
        boolean children = readBoolean(properties, legacyChildrenKey, true);
        if (!visible) {
            return HutMode.OFF;
        }
        return children ? HutMode.FULL : HutMode.PRIMARY;
    }

    private static IconMode readIconMode(Properties properties, String key, IconMode fallback) {
        String value = properties.getProperty(key);
        if (value == null) {
            return fallback;
        }
        try {
            return IconMode.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return fallback;
        }
    }

    private static boolean readBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("hutModeSurface", HUT_MODES[0].name());
        properties.setProperty("hutModeCave", HUT_MODES[1].name());
        properties.setProperty("iconModeSurface", ICON_MODES[0].name());
        properties.setProperty("iconModeCave", ICON_MODES[1].name());
        properties.setProperty("citizensSurface", Boolean.toString(SHOW_CITIZENS[0]));
        properties.setProperty("citizensCave", Boolean.toString(SHOW_CITIZENS[1]));
        properties.setProperty("decorationsSurface", Boolean.toString(SHOW_DECORATIONS[0]));
        properties.setProperty("decorationsCave", Boolean.toString(SHOW_DECORATIONS[1]));
        properties.setProperty("deployGuardSelection", Boolean.toString(DEPLOY_GUARD_SELECTION));
        properties.setProperty("recruitFillOnly", Boolean.toString(RECRUIT_FILL_ONLY));
        try (OutputStream output = Files.newOutputStream(FILE)) {
            properties.store(output, "Colonies Trivia map icon filters");
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not save map icon filter settings to {}", FILE, exception);
        }
    }
}
