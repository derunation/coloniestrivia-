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
 * Per-map-mode visibility toggles for Colonies Trivia's map icons.
 * Mode 0 is the surface layer (Diorama layer == Integer.MIN_VALUE); mode 1 is a cave slice.
 *
 * <p>0.2.4 replaces the old hut three-state toggle with the global "Icons: Filtered / All"
 * switch. Filtered hides icons explicitly hidden by the planner's visibility button; All shows
 * them again. Old hutMode* keys are deliberately ignored so existing installs start in the new
 * default (Filtered).</p>
 */
public final class MapIconFilters {
    public enum IconMode {
        FILTER,
        FULL;

        public IconMode next() {
            return this == FILTER ? FULL : FILTER;
        }
    }

    private static final IconMode[] ICON_MODES = {IconMode.FILTER, IconMode.FILTER};
    private static final boolean[] SHOW_CITIZENS = {true, false};
    private static final boolean[] SHOW_DECORATIONS = {false, false};
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("coloniestrivia-filters.properties");

    static {
        load();
    }

    private MapIconFilters() {
    }

    private static int mode(int layer) {
        return layer == Integer.MIN_VALUE ? 0 : 1;
    }

    public static IconMode iconMode(int layer) {
        return ICON_MODES[mode(layer)];
    }

    /** True in Filtered: icons explicitly hidden via the planner's visibility button are skipped. */
    public static boolean hidesMarkers(int layer) {
        return ICON_MODES[mode(layer)] == IconMode.FILTER;
    }

    /** Convenience for both normal and planner layouts. */
    public static boolean isMarkerShownByIconMode(MapIcon marker, int layer) {
        return !hidesMarkers(layer) || !HiddenIcons.isHidden(marker);
    }

    public static void toggleIconMode(int layer) {
        int mode = mode(layer);
        ICON_MODES[mode] = ICON_MODES[mode].next();
        save();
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

    private static void load() {
        if (!Files.isRegularFile(FILE)) {
            return;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(FILE)) {
            properties.load(input);
            ICON_MODES[0] = readIconMode(properties, "iconModeSurface", IconMode.FILTER);
            ICON_MODES[1] = readIconMode(properties, "iconModeCave", IconMode.FILTER);
            // 0.0.8 and earlier saved showCitizensSurface/showCitizensCave. Respect an explicit
            // surface off state, but use the new cave default (off) unless the new key exists.
            SHOW_CITIZENS[0] = readBoolean(properties, "citizensSurface",
                readBoolean(properties, "showCitizensSurface", true));
            SHOW_CITIZENS[1] = readBoolean(properties, "citizensCave", false);
            SHOW_DECORATIONS[0] = readBoolean(properties, "decorationsSurface", false);
            SHOW_DECORATIONS[1] = readBoolean(properties, "decorationsCave", false);
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not read map icon filter settings from {}", FILE, exception);
        }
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
        properties.setProperty("iconModeSurface", ICON_MODES[0].name());
        properties.setProperty("iconModeCave", ICON_MODES[1].name());
        properties.setProperty("citizensSurface", Boolean.toString(SHOW_CITIZENS[0]));
        properties.setProperty("citizensCave", Boolean.toString(SHOW_CITIZENS[1]));
        properties.setProperty("decorationsSurface", Boolean.toString(SHOW_DECORATIONS[0]));
        properties.setProperty("decorationsCave", Boolean.toString(SHOW_DECORATIONS[1]));
        try (OutputStream output = Files.newOutputStream(FILE)) {
            properties.store(output, "Colonies Trivia map icon filters");
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not save map icon filter settings to {}", FILE, exception);
        }
    }
}
