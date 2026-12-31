package com.derunation.coloniestrivia.logistics;

import com.google.common.collect.ImmutableList;
import com.google.common.reflect.TypeToken;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.colony.requestsystem.requestable.Stack;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.api.util.ItemStackUtils;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Server-side guard consumables. Guards keep up to two configured potions in their inventory and
 * drink one when their health is strictly below 50%. While drinking, the worker AI is paused by
 * {@code GuardConsumableAIStopMixin} so the vanilla use countdown can finish. Potions are applied
 * manually because vanilla only consumes the item for players.
 */
public final class GuardConsumableService {
    private static final double BUILDING_RANGE_SQR = 50.0D;
    private static final int SCAN_INTERVAL = 5;
    private static final long REQUEST_COOLDOWN = 100L;
    private static final Map<UUID, ActiveDrink> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> LAST_REQUEST_TICK = new HashMap<>();

    private record ActiveDrink(
        LivingEntity entity, ItemStack previous, ItemStack potion, boolean fromInventory,
        String rule
    ) {
    }

    private GuardConsumableService() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        progressDrinks();
        if (server.getTickCount() % SCAN_INTERVAL != 0) {
            return;
        }
        Set<UUID> visited = new HashSet<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
                if (colony == null || colony.getCitizenManager() == null) {
                    continue;
                }
                for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
                    if (citizen == null) {
                        continue;
                    }
                    AbstractEntityCitizen worker = citizen.getEntity().orElse(null);
                    if (worker == null || !worker.isAlive() || worker.level().isClientSide()
                        || !visited.add(worker.getUUID())) {
                        continue;
                    }
                    String rule = LogisticsService.consumableRule(worker);
                    if (rule == null) {
                        continue;
                    }
                    IBuilding work = citizen.getWorkBuilding();
                    if (!(work instanceof AbstractBuildingGuards building)) {
                        continue;
                    }
                    boolean nearBuilding =
                        worker.blockPosition().distSqr(building.getID()) <= BUILDING_RANGE_SQR;
                    maintainStock(worker, building, rule, nearBuilding);
                    tryStartGuardDrink(worker, rule);
                }
            }
        }
    }

    public static boolean isDrinking(LivingEntity entity) {
        return entity != null && ACTIVE.containsKey(entity.getUUID());
    }

    public static void clear() {
        for (ActiveDrink active : new ArrayList<>(ACTIVE.values())) {
            LivingEntity entity = active.entity();
            if (entity != null && entity.isUsingItem()) {
                entity.stopUsingItem();
            }
            cancel(active);
        }
        ACTIVE.clear();
        LAST_REQUEST_TICK.clear();
    }

    /** Cancels a mod-managed drink for the entity, restoring its item and any guard potion. */
    public static void cancelDrink(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        ActiveDrink active = ACTIVE.remove(entity.getUUID());
        if (active == null) {
            return;
        }
        LivingEntity current = active.entity();
        if (current != null && current.isUsingItem()) {
            current.stopUsingItem();
        }
        cancel(active);
    }

    /**
     * Debug command entry point: temporarily gives a level-I regeneration potion to the target,
     * lets it complete the vanilla drink, applies the effect and removes the temporary item.
     */
    public static boolean startDebugDrink(LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved()
            || target.level().isClientSide() || !(target.level() instanceof ServerLevel)
            || ACTIVE.containsKey(target.getUUID())) {
            return false;
        }
        if (target.isUsingItem()) {
            target.stopUsingItem();
        }
        ItemStack potion = Consumables.stackForRule(Consumables.REGENERATION_I);
        if (potion == null) {
            return false;
        }
        ItemStack previous = target.getMainHandItem().copy();
        target.setItemInHand(InteractionHand.MAIN_HAND, potion);
        target.startUsingItem(InteractionHand.MAIN_HAND);
        if (!target.isUsingItem()) {
            target.setItemInHand(InteractionHand.MAIN_HAND, previous);
            return false;
        }
        ACTIVE.put(target.getUUID(), new ActiveDrink(
            target, previous, potion, false, Consumables.REGENERATION_I));
        return true;
    }

    private static void progressDrinks() {
        Iterator<Map.Entry<UUID, ActiveDrink>> iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            ActiveDrink active = iterator.next().getValue();
            LivingEntity entity = active.entity();
            if (entity == null || entity.isRemoved() || !entity.isAlive()) {
                cancel(active);
                iterator.remove();
                continue;
            }
            if (!entity.isUsingItem()) {
                cancel(active);
                iterator.remove();
                continue;
            }
            ItemStack used = entity.getUseItem();
            if (!Consumables.matches(used, active.rule())) {
                entity.stopUsingItem();
                cancel(active);
                iterator.remove();
                continue;
            }
            // Vanilla completes the drink when the remaining tick count reaches zero. Completing at
            // one lets us apply effects and remove the potion before a non-player would finish
            // without consuming its held item.
            if (entity.getUseItemRemainingTicks() <= 1) {
                entity.stopUsingItem();
                applyPotionEffects(entity, used);
                restore(active);
                iterator.remove();
            }
        }
    }

    private static boolean tryStartGuardDrink(AbstractEntityCitizen worker, String rule) {
        if (worker == null || !worker.isAlive() || worker.isRemoved() || worker.isSleeping()
            || ACTIVE.containsKey(worker.getUUID())) {
            return false;
        }
        if (!(worker.getHealth() < worker.getMaxHealth() * Consumables.USE_HEALTH_FRACTION)) {
            return false;
        }
        if (Consumables.regeneration(rule) && worker.hasEffect(MobEffects.REGENERATION)) {
            return false;
        }
        IItemHandler inventory = worker.getInventoryCitizen();
        int slot = findPotion(inventory, rule);
        if (slot < 0) {
            return false;
        }
        if (worker.isUsingItem()) {
            worker.stopUsingItem();
        }
        ItemStack potion = inventory.extractItem(slot, 1, false);
        if (potion.isEmpty()) {
            return false;
        }
        ItemStack previous = worker.getMainHandItem().copy();
        worker.setItemInHand(InteractionHand.MAIN_HAND, potion);
        worker.startUsingItem(InteractionHand.MAIN_HAND);
        if (!worker.isUsingItem() || !Consumables.matches(worker.getUseItem(), rule)) {
            worker.stopUsingItem();
            worker.setItemInHand(InteractionHand.MAIN_HAND, previous);
            returnPotion(worker, inventory, potion);
            return false;
        }
        ACTIVE.put(worker.getUUID(), new ActiveDrink(
            worker, previous, potion, true, rule));
        return true;
    }

    private static void maintainStock(
        AbstractEntityCitizen worker, AbstractBuildingGuards building, String rule,
        boolean nearBuilding
    ) {
        if (ACTIVE.containsKey(worker.getUUID())) {
            return;
        }
        IItemHandler inventory = worker.getInventoryCitizen();
        int count = countPotions(inventory, rule);
        if (count < Consumables.CARRY_COUNT && nearBuilding) {
            int needed = Consumables.CARRY_COUNT - count;
            Map<IItemHandler, List<Integer>> found = InventoryUtils.findAllSlotsInProviderWith(
                building, stack -> Consumables.matches(stack, rule));
            for (Map.Entry<IItemHandler, List<Integer>> entry : found.entrySet()) {
                for (Integer slot : entry.getValue()) {
                    if (needed <= 0) {
                        break;
                    }
                    if (InventoryUtils.transferItemStackIntoNextFreeSlotInItemHandler(
                        entry.getKey(), slot, inventory)) {
                        needed--;
                    }
                }
                if (needed <= 0) {
                    break;
                }
            }
            count = countPotions(inventory, rule);
        }
        syncPotionRequest(worker, building, rule, count < Consumables.CARRY_COUNT);
    }

    private static void syncPotionRequest(
        AbstractEntityCitizen worker, AbstractBuildingGuards building, String rule,
        boolean needMore
    ) {
        ICitizenData citizen = worker.getCitizenData();
        ItemStack potion = Consumables.stackForRule(rule);
        if (citizen == null || potion == null) {
            return;
        }
        long now = worker.level().getGameTime();
        Long last = LAST_REQUEST_TICK.get(worker.getUUID());
        if (last != null && now - last < REQUEST_COOLDOWN) {
            return;
        }
        ImmutableList<IRequest<? extends Stack>> open = building.getOpenRequestsOfTypeFiltered(
            citizen, TypeToken.of(Stack.class),
            request -> {
                Stack stack = request.getRequest();
                return stack.getStack().is(Items.POTION)
                    && (Consumables.matches(stack.getStack(), rule) || !stack.matchNBT());
            });
        boolean hasCorrect = false;
        IColony colony = citizen.getColony();
        for (IRequest<? extends Stack> request : open) {
            Stack stack = request.getRequest();
            if (!stack.matchNBT() || !stack.matchDamage()) {
                // 0.9.5 built potion requests with matchNBT=false, so any potion (including a
                // water bottle) could satisfy them. Cancel those requests and replace them.
                if (colony != null && colony.getRequestManager() != null) {
                    colony.getRequestManager().updateRequestState(
                        request.getId(), RequestState.CANCELLED);
                }
            } else if (Consumables.matches(stack.getStack(), rule)) {
                hasCorrect = true;
            }
        }
        LAST_REQUEST_TICK.put(worker.getUUID(), now);
        if (needMore && !hasCorrect) {
            Stack request = new Stack(potion, true, true, ItemStackUtils.EMPTY, 1, 1);
            citizen.createRequestAsync(request);
        }
    }

    private static int countPotions(IItemHandler inventory, String rule) {
        int count = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (Consumables.matches(stack, rule)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static int findPotion(IItemHandler inventory, String rule) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (Consumables.matches(inventory.getStackInSlot(i), rule)) {
                return i;
            }
        }
        return -1;
    }

    private static void applyPotionEffects(LivingEntity entity, ItemStack stack) {
        PotionContents contents = stack.getOrDefault(
            DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        Player player = entity instanceof Player p ? p : null;
        contents.forEachEffect(effect -> {
            MobEffect mobEffect = effect.getEffect().value();
            if (mobEffect.isInstantenous()) {
                mobEffect.applyInstantenousEffect(
                    player, player, entity, effect.getAmplifier(), 1.0D);
            } else {
                entity.addEffect(new MobEffectInstance(effect));
            }
        });
    }

    private static void restore(ActiveDrink active) {
        LivingEntity entity = active.entity();
        if (entity == null) {
            return;
        }
        entity.setItemInHand(InteractionHand.MAIN_HAND, active.previous());
    }

    private static void cancel(ActiveDrink active) {
        LivingEntity entity = active.entity();
        restore(active);
        if (!active.fromInventory() || entity == null
            || !(entity instanceof AbstractEntityCitizen worker)) {
            return;
        }
        returnPotion(worker, worker.getInventoryCitizen(), active.potion());
    }

    private static void returnPotion(
        LivingEntity entity, IItemHandler inventory, ItemStack potion
    ) {
        ItemStack remaining = potion.copy();
        for (int i = 0; i < inventory.getSlots() && !remaining.isEmpty(); i++) {
            remaining = inventory.insertItem(i, remaining, false);
        }
        if (!remaining.isEmpty() && entity != null) {
            entity.spawnAtLocation(remaining);
        }
    }
}
