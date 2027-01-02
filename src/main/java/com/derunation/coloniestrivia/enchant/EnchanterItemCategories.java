package com.derunation.coloniestrivia.enchant;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The six item categories offered by the mailbox enchantment picker. */
public final class EnchanterItemCategories {
    public enum Category {
        HELMET("helmet"),
        CHESTPLATE("chestplate"),
        LEGGINGS("leggings"),
        BOOTS("boots"),
        TOOL("tool"),
        WEAPON("weapon");

        private final String key;

        Category(String key) {
            this.key = key;
        }

        public String translationKey() {
            return "coloniestrivia.enchant.category." + this.key;
        }
    }

    private EnchanterItemCategories() {
    }

    public static List<Category> categoriesOf(ItemStack stack) {
        List<Category> categories = new ArrayList<>(2);
        if (stack.isEmpty()) {
            return categories;
        }
        if (stack.is(ItemTags.HEAD_ARMOR)) {
            categories.add(Category.HELMET);
        }
        if (stack.is(ItemTags.CHEST_ARMOR)) {
            categories.add(Category.CHESTPLATE);
        }
        if (stack.is(ItemTags.LEG_ARMOR)) {
            categories.add(Category.LEGGINGS);
        }
        if (stack.is(ItemTags.FOOT_ARMOR)) {
            categories.add(Category.BOOTS);
        }
        boolean weapon = stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
            || stack.is(ItemTags.BOW_ENCHANTABLE) || stack.is(ItemTags.CROSSBOW_ENCHANTABLE)
            || stack.is(ItemTags.TRIDENT_ENCHANTABLE) || stack.is(ItemTags.MACE_ENCHANTABLE);
        if (weapon) {
            categories.add(Category.WEAPON);
        }
        boolean tool = stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS)
            || stack.is(ItemTags.HOES) || stack.is(ItemTags.AXES)
            || stack.is(ItemTags.FISHING_ENCHANTABLE) || stack.is(Items.SHEARS);
        if (tool) {
            categories.add(Category.TOOL);
        }
        return categories;
    }

    public static boolean isSupported(ItemStack stack) {
        return stack.isDamageableItem() && !categoriesOf(stack).isEmpty();
    }
}
