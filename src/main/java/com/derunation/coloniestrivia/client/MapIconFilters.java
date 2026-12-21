package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.ColoniesTrivia;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Per-map-mode visibility toggles for Colonies Trivia's map icons.
 * Mode 0 is the surface layer (Diorama layer == Integer.MIN_VALUE); mode 1 is a cave slice.
 */
public final class MapIconFilters {
    private static final boolean[] SHOW_ICONS = {true, false};
    private static final boolean[] SHOW_CHILDREN = {true, true};
    private static final boolean[] SHOW_CITIZENS = {true, true};
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("coloniestrivia-filters.properties");

    static {
        load();
    }

    private MapIconFilters() {
    }

    private static int mode(int layer) {
        return layer == Integer.MIN_VALUE ? 0 : 1;
    }

    public static boolean showIcons(int layer) {
        return SHOW_ICONS[mode(layer)];
    }

    public static boolean showChildren(int layer) {
        return SHOW_CHILDREN[mode(layer)];
    }

    public static boolean showCitizens(int layer) {
        return SHOW_CITIZENS[mode(layer)];
    }

    public static void toggleIcons(int layer) {
        int mode = mode(layer);
        SHOW_ICONS[mode] = !SHOW_ICONS[mode];
        save();
    }

    public static void toggleChildren(int layer) {
        int mode = mode(layer);
        SHOW_CHILDREN[mode] = !SHOW_CHILDREN[mode];
        save();
    }

    public static void toggleCitizens(int layer) {
        int mode = mode(layer);
        SHOW_CITIZENS[mode] = !SHOW_CITIZENS[mode];
        save();
    }

    private static void load() {
        if (!Files.isRegularFile(FILE)) {
            return;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(FILE)) {
            properties.load(input);
            SHOW_ICONS[0] = Boolean.parseBoolean(properties.getProperty("showHutsSurface", "true"));
            SHOW_ICONS[1] = Boolean.parseBoolean(properties.getProperty("showHutsCave", "false"));
            SHOW_CHILDREN[0] = Boolean.parseBoolean(properties.getProperty("showChildrenSurface", "true"));
            SHOW_CHILDREN[1] = Boolean.parseBoolean(properties.getProperty("showChildrenCave", "true"));
            SHOW_CITIZENS[0] = Boolean.parseBoolean(properties.getProperty("showCitizensSurface", "true"));
            SHOW_CITIZENS[1] = Boolean.parseBoolean(properties.getProperty("showCitizensCave", "true"));
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not read map icon filter settings from {}", FILE, exception);
        }
    }

    private static void save() {
        Properties properties = new Properties();
        properties.setProperty("showHutsSurface", Boolean.toString(SHOW_ICONS[0]));
        properties.setProperty("showHutsCave", Boolean.toString(SHOW_ICONS[1]));
        properties.setProperty("showChildrenSurface", Boolean.toString(SHOW_CHILDREN[0]));
        properties.setProperty("showChildrenCave", Boolean.toString(SHOW_CHILDREN[1]));
        properties.setProperty("showCitizensSurface", Boolean.toString(SHOW_CITIZENS[0]));
        properties.setProperty("showCitizensCave", Boolean.toString(SHOW_CITIZENS[1]));
        try (OutputStream output = Files.newOutputStream(FILE)) {
            properties.store(output, "Colonies Trivia map icon filters");
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not save map icon filter settings to {}", FILE, exception);
        }
    }
}
