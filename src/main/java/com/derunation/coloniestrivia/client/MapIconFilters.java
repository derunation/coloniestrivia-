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

    private static final HutMode[] HUT_MODES = {HutMode.FULL, HutMode.OFF};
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

    public static HutMode hutMode(int layer) {
        return HUT_MODES[mode(layer)];
    }

    /** True when the hut layer is not OFF. Fields follow this master switch as well. */
    public static boolean showIcons(int layer) {
        return HUT_MODES[mode(layer)] != HutMode.OFF;
    }

    /** Children are shown in FULL mode only; PRIMARY keeps main huts. */
    public static boolean showChildren(int layer) {
        return HUT_MODES[mode(layer)] == HutMode.FULL;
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

    public static void cycleHutMode(int layer) {
        int mode = mode(layer);
        HUT_MODES[mode] = HUT_MODES[mode].next();
        save();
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
            HUT_MODES[0] = readHutMode(properties, "hutModeSurface", "showHutsSurface", "showChildrenSurface", HutMode.FULL);
            HUT_MODES[1] = readHutMode(properties, "hutModeCave", "showHutsCave", "showChildrenCave", HutMode.OFF);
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

    private static boolean readBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("hutModeSurface", HUT_MODES[0].name());
        properties.setProperty("hutModeCave", HUT_MODES[1].name());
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
