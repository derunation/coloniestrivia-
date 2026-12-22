package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.api.FieldCropIcons;
import com.minecolonies.api.colony.buildingextensions.plantation.IPlantationModule;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import com.minecolonies.core.colony.buildingextensions.PlantationField;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Current crop line for farm fields (selected seed) and plantation fields (their crop module).
 */
public final class FieldCropTooltip implements IconTooltipProvider {
    @Override
    public void append(MapIcon icon, List<Component> lines) {
        if (icon.kind() == MapIcon.Kind.FARM_FIELD) {
            List<Component> crops = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (FarmField field : IconLookup.extensions(icon, FarmField.class)) {
                ItemStack seed = field.getSeed();
                if (seed.isEmpty()) {
                    continue;
                }
                ItemStack display = FieldCropIcons.resolveCropFromSeed(seed);
                Component crop = (display.isEmpty() ? seed : display).getHoverName();
                if (seen.add(crop.getString())) {
                    crops.add(crop);
                }
            }
            addCropLine(lines, crops, Component.translatable("coloniestrivia.tooltip.crop.empty"));
        } else if (icon.kind() == MapIcon.Kind.PLANTATION_FIELD) {
            List<Component> crops = new ArrayList<>();
            Set<Item> seen = new HashSet<>();
            for (PlantationField field : IconLookup.extensions(icon, PlantationField.class)) {
                IPlantationModule module = field.getModule();
                if (module == null) {
                    continue;
                }
                Item item = module.getItem();
                if (item == null || item == Items.AIR || !seen.add(item)) {
                    continue;
                }
                crops.add(new ItemStack(item).getHoverName());
            }
            addCropLine(lines, crops, Component.translatable("coloniestrivia.tooltip.crop.unknown"));
        }
    }

    private static void addCropLine(List<Component> lines, List<Component> crops, Component fallback) {
        MutableComponent cropText = Component.empty();
        if (crops.isEmpty()) {
            cropText.append(fallback);
        } else {
            for (int i = 0; i < crops.size(); i++) {
                if (i > 0) {
                    cropText.append(Component.translatable("coloniestrivia.tooltip.crop.separator"));
                }
                cropText.append(crops.get(i));
            }
        }
        lines.add(Component.translatable("coloniestrivia.tooltip.crop", cropText));
    }
}
