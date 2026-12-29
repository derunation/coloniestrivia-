package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

/**
 * Mirrors the item visibility rules of Roman Antiquity's JEI plugin without making that mod a
 * required dependency. JEI only removes the items from its runtime ingredient list; the items
 * themselves stay registered, so the logistics picker must apply the same filter separately.
 *
 * <p>Rules (identical to RomanAntiquity 1.0.0):
 * <ul>
 *   <li>explicit ids come from {@code /assets/romanantiquity/hidden_items.json};</li>
 *   <li>every {@code magistuarmory} and {@code epicfight} item is hidden except the three
 *       crafting/skill items the hide mod keeps;</li>
 *   <li>when Roman Antiquity is absent nothing is hidden.</li>
 * </ul>
 */
public final class RomanAntiquityHiddenItems {
    private static final String MOD_ID = "romanantiquity";
    private static final String HIDDEN_LIST = "/assets/romanantiquity/hidden_items.json";
    private static final Set<String> KEEP_ALWAYS = Set.of(
        "magistuarmory:woolen_fabric",
        "magistuarmory:gilding_template",
        "epicfight:skillbook"
    );
    private static final boolean ACTIVE = ModList.get() != null && ModList.get().isLoaded(MOD_ID);
    private static final Method API_IS_HIDDEN = activeIsHiddenMethod();
    private static final Set<String> EXPLICIT_HIDDEN = loadExplicitHidden();

    private RomanAntiquityHiddenItems() {
    }

    public static boolean isHidden(Item item) {
        if (!ACTIVE || item == null) {
            return false;
        }
        if (API_IS_HIDDEN != null) {
            try {
                Object result = API_IS_HIDDEN.invoke(null, item);
                if (result instanceof Boolean hidden) {
                    return hidden;
                }
            } catch (ReflectiveOperationException ignored) {
                // Fall back to the bundled rule set below if the API signature/version differs.
            }
        }
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        if (key == null) {
            return false;
        }
        String id = key.toString();
        String namespace = key.getNamespace();
        if ("magistuarmory".equals(namespace) || "epicfight".equals(namespace)) {
            return !KEEP_ALWAYS.contains(id);
        }
        return EXPLICIT_HIDDEN.contains(id);
    }

    /**
     * Uses Roman Antiquity's public API when available. Reflection keeps Roman Antiquity optional
     * and lets older versions (which only had the JEI plugin) use the fallback rules below.
     */
    private static Method activeIsHiddenMethod() {
        if (!ACTIVE) {
            return null;
        }
        try {
            Class<?> api = Class.forName(
                "com.derunation.romanantiquity.api.HiddenItemsApi");
            return api.getMethod("isHidden", ItemLike.class);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Set<String> loadExplicitHidden() {
        Set<String> result = new HashSet<>();
        if (!ACTIVE) {
            return result;
        }
        var modFileInfo = ModList.get() == null ? null : ModList.get().getModFileById(MOD_ID);
        if (modFileInfo == null) {
            return result;
        }
        Path path = modFileInfo.getFile().findResource(
            "assets", "romanantiquity", "hidden_items.json");
        try (InputStream in = Files.newInputStream(path)) {
            if (in == null) {
                return result;
            }
            JsonElement root = JsonParser.parseReader(
                new InputStreamReader(in, StandardCharsets.UTF_8));
            if (!root.isJsonArray()) {
                return result;
            }
            JsonArray array = root.getAsJsonArray();
            for (JsonElement element : array) {
                if (element != null && element.isJsonPrimitive()) {
                    result.add(element.getAsString());
                }
            }
        } catch (Exception exception) {
            ColoniesTrivia.LOGGER.warn(
                "Failed to read Roman Antiquity hidden item list {}; only its namespace rules are applied",
                HIDDEN_LIST, exception);
        }
        return result;
    }
}
