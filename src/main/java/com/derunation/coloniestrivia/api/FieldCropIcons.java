package com.derunation.coloniestrivia.api;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.api.colony.buildingextensions.plantation.IPlantationModule;
import com.minecolonies.core.colony.buildingextensions.FarmField;
import com.minecolonies.core.colony.buildingextensions.PlantationField;
import com.minecolonies.core.items.ItemCrop;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;

/**
 * Extensible registry for the item shown as a farm/plantation-field map icon.
 *
 * <p><strong>For addon authors:</strong> register a provider during mod initialisation with a
 * priority higher than the built-in defaults. Higher priorities are evaluated first; a provider
 * that returns an empty stack falls through to the next one. Remove/unregister with the same
 * resource id. The built-ins only inspect live {@code FarmField#getSeed()} /
 * {@code PlantationField#getModule()} data, so mixin-based crop-rotation systems are respected
 * automatically. A provider is the right place for crop mods whose produce cannot be inferred
 * from the seed item name.</p>
 *
 * <p><strong>Default behaviour:</strong> MineColonies {@code ItemCrop} stacks are already the
 * crop item; for block-crop seeds such as {@code wheat_seeds} the matching {@code wheat} item in
 * the same namespace is used; common vanilla stem crops work the same way and
 * {@code pitcher_pod} maps to {@code pitcher_plant}. If no matching produce item exists the seed
 * stack itself is shown, and if the field has no selected crop the caller uses the original field
 * block icon.</p>
 */
public final class FieldCropIcons {
    private static final ResourceLocation DEFAULT_FARM =
        ResourceLocation.fromNamespaceAndPath(ColoniesTrivia.MODID, "default_farm");
    private static final ResourceLocation DEFAULT_PLANTATION =
        ResourceLocation.fromNamespaceAndPath(ColoniesTrivia.MODID, "default_plantation");

    private static final Map<ResourceLocation, Entry> PROVIDERS = new ConcurrentHashMap<>();
    private static volatile List<Entry> ordered = List.of();

    private FieldCropIcons() {
    }

    static {
        register(DEFAULT_FARM, Integer.MIN_VALUE, FieldCropIcons::resolveFarmField);
        register(DEFAULT_PLANTATION, Integer.MIN_VALUE, FieldCropIcons::resolvePlantationField);
    }

    private record Entry(ResourceLocation id, int priority, FieldCropIconProvider provider) {
    }

    /**
     * Registers (or replaces) a crop-icon provider.
     *
     * @param id       stable id, normally in the calling mod's namespace
     * @param priority higher values win; choose a value greater than {@link Integer#MIN_VALUE},
     *                 e.g. {@code 100}, to override the built-in defaults
     * @param provider called on the client whenever the map icons refresh
     */
    public static synchronized void register(
        ResourceLocation id, int priority, FieldCropIconProvider provider
    ) {
        if (id == null || provider == null) {
            throw new IllegalArgumentException("Field crop icon provider id and provider must be non-null");
        }
        PROVIDERS.put(id, new Entry(id, priority, provider));
        ordered = PROVIDERS.values().stream()
            .sorted(Comparator.comparingInt(Entry::priority).reversed()
                .thenComparing(entry -> entry.id().toString()))
            .toList();
    }

    public static synchronized boolean unregister(ResourceLocation id) {
        Entry removed = PROVIDERS.remove(id);
        if (removed != null) {
            ordered = PROVIDERS.values().stream()
                .sorted(Comparator.comparingInt(Entry::priority).reversed()
                    .thenComparing(entry -> entry.id().toString()))
                .toList();
            return true;
        }
        return false;
    }

    /**
     * Resolves the current crop display stack for a field. The caller may use its original field
     * block icon when this returns an empty stack.
     */
    public static ItemStack resolve(FieldCropIconContext context) {
        for (Entry entry : ordered) {
            try {
                ItemStack stack = entry.provider().resolve(context);
                if (stack != null && !stack.isEmpty()) {
                    ItemStack copy = stack.copy();
                    copy.setCount(1);
                    return copy;
                }
            } catch (Throwable throwable) {
                ColoniesTrivia.LOGGER.warn("Field crop icon provider {} failed for {}", entry.id(), context.pos(), throwable);
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Default seed-to-produce mapping. Public so addon providers can chain to it before applying
     * their own fallback rules.
     */
    public static ItemStack resolveCropFromSeed(ItemStack seed) {
        if (seed == null || seed.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = seed.copy();
        copy.setCount(1);
        Item item = copy.getItem();
        if (item instanceof ItemCrop) {
            return copy;
        }
        if (item instanceof BlockItem blockItem
            && (blockItem.getBlock() instanceof CropBlock || blockItem.getBlock() instanceof StemBlock)) {
            ResourceLocation seedId = BuiltInRegistries.ITEM.getKey(item);
            String path = seedId.getPath();
            if (path.endsWith("_seeds") && path.length() > "_seeds".length()) {
                ResourceLocation produceId = ResourceLocation.tryParse(
                    seedId.getNamespace() + ":" + path.substring(0, path.length() - "_seeds".length())
                );
                if (produceId != null) {
                    Item produce = BuiltInRegistries.ITEM.get(produceId);
                    if (produce != null && produce != Items.AIR) {
                        return new ItemStack(produce);
                    }
                }
            }
            if (seedId.equals(ResourceLocation.withDefaultNamespace("pitcher_pod"))) {
                Item produce = BuiltInRegistries.ITEM.get(
                    ResourceLocation.withDefaultNamespace("pitcher_plant")
                );
                if (produce != null && produce != Items.AIR) {
                    return new ItemStack(produce);
                }
            }
        }
        return copy;
    }

    private static ItemStack resolveFarmField(FieldCropIconContext context) {
        if (context.kind() != FieldCropIconContext.Kind.FARM) {
            return ItemStack.EMPTY;
        }
        for (FarmField field : context.extensions(FarmField.class)) {
            ItemStack seed = field.getSeed();
            if (!seed.isEmpty()) {
                return resolveCropFromSeed(seed);
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack resolvePlantationField(FieldCropIconContext context) {
        if (context.kind() != FieldCropIconContext.Kind.PLANTATION) {
            return ItemStack.EMPTY;
        }
        for (PlantationField field : context.extensions(PlantationField.class)) {
            IPlantationModule module = field.getModule();
            if (module == null) {
                continue;
            }
            Item item = module.getItem();
            if (item != null && item != Items.AIR) {
                return new ItemStack(item);
            }
        }
        return ItemStack.EMPTY;
    }
}
