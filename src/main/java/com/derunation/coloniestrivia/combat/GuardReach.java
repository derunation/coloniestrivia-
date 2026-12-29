package com.derunation.coloniestrivia.combat;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Reads the "entity interaction range" bonus a weapon advertises through its item attribute
 * modifiers (Epic Knights / Antique Legacy spears add this via
 * {@code Attributes.ENTITY_INTERACTION_RANGE} on the main hand).
 *
 * <p>We read the item component instead of the entity attribute because most modded mobs do not
 * register {@code entity_interaction_range} in their attribute map, so their equipment modifier
 * would otherwise be silently ignored.</p>
 */
public final class GuardReach {
    private GuardReach() {
    }

    public static double weaponReachBonus(LivingEntity entity) {
        if (entity == null) {
            return 0.0D;
        }
        ItemStack stack = entity.getMainHandItem();
        if (stack == null || stack.isEmpty()) {
            return 0.0D;
        }
        double[] bonus = {0.0D};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.value() == Attributes.ENTITY_INTERACTION_RANGE.value()
                && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                bonus[0] += modifier.amount();
            }
        });
        return Math.max(0.0D, bonus[0]);
    }
}
