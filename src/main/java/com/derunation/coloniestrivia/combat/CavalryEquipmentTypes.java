package com.derunation.coloniestrivia.combat;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.minecolonies.api.equipment.ModEquipmentTypes;
import com.minecolonies.api.equipment.registry.EquipmentTypeEntry;
import com.minecolonies.api.items.ModItems;
import com.minecolonies.apiimp.CommonMinecoloniesAPIImpl;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A dedicated cavalry-spear equipment type. MineColonies' vanilla spear type only accepts its own
 * ItemSpear, so guard checks and Tool requests could never pick an Epic Fight spear. Keeping the
 * extension in a separate EquipmentTypeEntry leaves the vanilla spear type (and every other job)
 * untouched.
 *
 * <p>The tag is a data-pack extension point; Epic Fight capability category SPEAR is also checked
 * directly, so all modded Epic Fight spears are covered without enumerating every item id.</p>
 */
public final class CavalryEquipmentTypes {
    public static final String PATH = "cavalry_spear";
    public static final TagKey<Item> TAG = TagKey.create(
        Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath(ColoniesTrivia.MODID, "cavalry_spears"));
    private static final DeferredRegister<EquipmentTypeEntry> EQUIPMENT_TYPES =
        DeferredRegister.create(CommonMinecoloniesAPIImpl.EQUIPMENT_TYPES, ColoniesTrivia.MODID);

    public static final DeferredHolder<EquipmentTypeEntry, EquipmentTypeEntry> CAVALRY_SPEAR =
        EQUIPMENT_TYPES.register(PATH, () -> new EquipmentTypeEntry.Builder()
            .setRegistryName(ResourceLocation.fromNamespaceAndPath(ColoniesTrivia.MODID, PATH))
            .setDisplayName(Component.translatable("coloniestrivia.tooltype.cavalry_spear"))
            .setIsEquipment((stack, type) -> stack.is(TAG)
                || ModEquipmentTypes.spear.get().checkIsEquipment(stack)
                || "SPEAR".equalsIgnoreCase(
                    LogisticsService.epicFightWeaponCategory(stack)))
            .setEquipmentLevel((stack, type) -> ModEquipmentTypes.durabilityBasedLevel(
                stack, new net.minecraft.world.item.ItemStack(ModItems.spear).getMaxDamage()))
            .build());

    private CavalryEquipmentTypes() {
    }

    public static EquipmentTypeEntry get() {
        return CAVALRY_SPEAR.get();
    }

    public static void register(IEventBus modEventBus) {
        EQUIPMENT_TYPES.register(modEventBus);
    }
}
