package com.derunation.coloniestrivia.api;

import net.minecraft.world.item.ItemStack;

/**
 * Extension point for choosing the map icon of a farm/plantation field.
 *
 * <p>Providers are evaluated whenever the map icons are refreshed (at least every second) and
 * should therefore inspect the current field state. Returning an empty stack (or {@code null})
 * defers to the next lower-priority provider. The returned stack is copied and its count is
 * forced to one by {@link FieldCropIcons}; it does not have to be a block item.</p>
 */
@FunctionalInterface
public interface FieldCropIconProvider {
    ItemStack resolve(FieldCropIconContext context);
}
