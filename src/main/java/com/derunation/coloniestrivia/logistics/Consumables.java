package com.derunation.coloniestrivia.logistics;

import com.derunation.coloniestrivia.ModItems;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Guard consumables selectable in the logistics panel. Potion rules are the item id plus the potion
 * id so healing and regeneration (and both strengths) remain distinguishable even though vanilla
 * stores all of them as {@code minecraft:potion}. The recall scroll uses its own item id.
 */
public final class Consumables {
    public static final String ITEM_ID = "minecraft:potion";
    public static final String SEPARATOR = "#";
    public static final String REGENERATION_I = ITEM_ID + SEPARATOR + "minecraft:regeneration";
    public static final String RECALL_SCROLL = "coloniestrivia:recall_scroll";
    public static final int CARRY_COUNT = 2;
    public static final int RECALL_CARRY_COUNT = 1;
    /** Guards drink when their health is strictly below this fraction of maximum health. */
    public static final float USE_HEALTH_FRACTION = 0.5F;
    /** Same 20% low-health threshold MineColonies uses for a guard's retreat/flee decision. */
    public static final double RETREAT_HEALTH_FRACTION = 0.2D;

    public record Option(
        String potionId, Holder<Potion> potion, boolean regeneration, boolean recallScroll
    ) {
        public String rule() {
            return this.recallScroll ? RECALL_SCROLL : ITEM_ID + SEPARATOR + this.potionId;
        }

        public ItemStack stack() {
            if (this.recallScroll) {
                return new ItemStack(ModItems.RECALL_SCROLL.get());
            }
            return PotionContents.createItemStack(Items.POTION, this.potion);
        }
    }

    private static final List<Option> OPTIONS = List.of(
        new Option("minecraft:healing", Potions.HEALING, false, false),
        new Option("minecraft:strong_healing", Potions.STRONG_HEALING, false, false),
        new Option("minecraft:regeneration", Potions.REGENERATION, true, false),
        new Option("minecraft:strong_regeneration", Potions.STRONG_REGENERATION, true, false),
        new Option(RECALL_SCROLL, null, false, true)
    );

    private Consumables() {
    }

    public static List<Option> options() {
        return OPTIONS;
    }

    public static Option option(String rule) {
        if (rule == null) {
            return null;
        }
        for (Option option : OPTIONS) {
            if (option.rule().equals(rule)) {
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

    public static boolean isRecallScroll(String rule) {
        return RECALL_SCROLL.equals(rule);
    }

    /** How many of this consumable a guard keeps in its inventory. */
    public static int carryCount(String rule) {
        return isRecallScroll(rule) ? RECALL_CARRY_COUNT : CARRY_COUNT;
    }

    /** Item id used by MineColonies requests; keeps the potion component in the request stack. */
    public static String itemId(String rule) {
        if (!isValid(rule)) {
            return rule;
        }
        return isRecallScroll(rule) ? RECALL_SCROLL : ITEM_ID;
    }
}
