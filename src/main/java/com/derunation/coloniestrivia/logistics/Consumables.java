package com.derunation.coloniestrivia.logistics;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Guard consumables selectable in the logistics panel. The stored rule value is the item id plus
 * the potion id so healing and regeneration (and both strengths) remain distinguishable even
 * though vanilla stores all of them as {@code minecraft:potion}.
 */
public final class Consumables {
    public static final String ITEM_ID = "minecraft:potion";
    public static final String SEPARATOR = "#";
    public static final String REGENERATION_I = ITEM_ID + SEPARATOR + "minecraft:regeneration";
    public static final int CARRY_COUNT = 2;
    /** Guards drink when their health is strictly below this fraction of maximum health. */
    public static final float USE_HEALTH_FRACTION = 0.5F;

    public record Option(String potionId, Holder<Potion> potion, boolean regeneration) {
        public String rule() {
            return ITEM_ID + SEPARATOR + this.potionId;
        }

        public ItemStack stack() {
            return PotionContents.createItemStack(Items.POTION, this.potion);
        }
    }

    private static final List<Option> OPTIONS = List.of(
        new Option("minecraft:healing", Potions.HEALING, false),
        new Option("minecraft:strong_healing", Potions.STRONG_HEALING, false),
        new Option("minecraft:regeneration", Potions.REGENERATION, true),
        new Option("minecraft:strong_regeneration", Potions.STRONG_REGENERATION, true)
    );

    private Consumables() {
    }

    public static List<Option> options() {
        return OPTIONS;
    }

    public static Option option(String rule) {
        if (rule == null || !rule.startsWith(ITEM_ID + SEPARATOR)) {
            return null;
        }
        String potionId = rule.substring(ITEM_ID.length() + SEPARATOR.length());
        for (Option option : OPTIONS) {
            if (option.potionId().equals(potionId)) {
                return option;
            }
        }
        return null;
    }

    public static boolean isValid(String rule) {
        return option(rule) != null;
    }

    public static ItemStack stackForRule(String rule) {
        Option option = option(rule);
        return option == null ? null : option.stack();
    }

    public static boolean matches(ItemStack stack, String rule) {
        ItemStack target = stackForRule(rule);
        return target != null && stack != null && !stack.isEmpty()
            && ItemStack.isSameItemSameComponents(stack, target);
    }

    public static boolean regeneration(String rule) {
        Option option = option(rule);
        return option != null && option.regeneration();
    }

    /** Item id used by MineColonies requests; keeps the potion component in the request stack. */
    public static String itemId(String rule) {
        return isValid(rule) ? ITEM_ID : rule;
    }
}
