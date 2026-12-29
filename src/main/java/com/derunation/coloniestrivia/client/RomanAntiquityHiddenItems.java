package com.derunation.coloniestrivia.client;

import java.lang.reflect.Method;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

/**
 * Reads Roman Antiquity's hidden-item set through its public API for the logistics picker.
 *
 * <p>The other mod is optional and its API is accessed by reflection. If Roman Antiquity or its API
 * is not present, nothing is hidden; there is intentionally no local fallback rule set.</p>
 */
public final class RomanAntiquityHiddenItems {
    private static final String MOD_ID = "romanantiquity";
    private static final boolean ACTIVE = ModList.get() != null && ModList.get().isLoaded(MOD_ID);
    private static final Method API_IS_HIDDEN = activeIsHiddenMethod();

    private RomanAntiquityHiddenItems() {
    }

    public static boolean isHidden(Item item) {
        if (!ACTIVE || item == null || API_IS_HIDDEN == null) {
            return false;
        }
        try {
            Object result = API_IS_HIDDEN.invoke(null, item);
            return result instanceof Boolean hidden && hidden;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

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
}
