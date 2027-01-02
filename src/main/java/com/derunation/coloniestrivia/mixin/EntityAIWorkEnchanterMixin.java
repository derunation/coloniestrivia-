package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.enchant.EnchanterSettings;
import com.derunation.coloniestrivia.enchant.EnchanterWorkService;
import com.minecolonies.api.colony.interactionhandling.ChatPriority;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.api.util.Tuple;
import com.minecolonies.api.util.WorldUtil;
import com.minecolonies.core.colony.buildings.modules.BuildingModules;
import com.minecolonies.core.colony.buildings.modules.EnchanterStationsModule;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingEnchanter;
import com.minecolonies.core.colony.interactionhandling.StandardInteraction;
import com.minecolonies.core.colony.jobs.JobEnchanter;
import com.minecolonies.core.entity.ai.workers.service.EntityAIWorkEnchanter;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Request-production mode for the MineColonies enchanter AI.
 *
 * <p>In this mode the AI never starts a random enchanted-book recipe (the original ENCHANT path
 * is replaced entirely by {@link EnchanterWorkService}), fixed-output crafting requests and the
 * vanilla drain behaviour are preserved. When idle the enchanter keeps draining normal books
 * until Mana reaches {@code min(buildingLevel * 20, 99)} instead of {@code buildingLevel * 10}.</p>
 */
@Mixin(value = EntityAIWorkEnchanter.class, remap = false)
public abstract class EntityAIWorkEnchanterMixin {
    private static final Predicate<ItemStack> COLONIESTRIVIA_IS_BOOK =
        item -> !item.isEmpty() && item.getItem() == Items.BOOK;

    @Inject(method = "decide", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$decideInRequestMode(CallbackInfoReturnable<IAIState> cir) {
        AbstractEntityAIBasicAccessor basic = (AbstractEntityAIBasicAccessor) (Object) this;
        AbstractAISkeletonAccessor skeleton = (AbstractAISkeletonAccessor) (Object) this;
        if (!(basic.coloniestrivia$getBuildingField() instanceof BuildingEnchanter enchanter)) {
            return;
        }
        if (!EnchanterSettings.isRequestMode(enchanter)) {
            // Finish an order that was already in flight before the setting was switched back to
            // random production; otherwise only the vanilla random-production logic runs.
            if (EnchanterWorkService.hasActiveWork(enchanter) && EnchanterWorkService.canWork(enchanter)) {
                cir.setReturnValue(basic.coloniestrivia$walkToBuilding()
                    ? AIWorkerState.ENCHANT : AIWorkerState.START_WORKING);
            }
            return;
        }
        AbstractEntityCitizen worker = skeleton.coloniestrivia$getWorker();
        ServerLevel world = skeleton.coloniestrivia$getWorld();
        worker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!basic.coloniestrivia$walkToBuilding()) {
            cir.setReturnValue(AIWorkerState.START_WORKING);
            return;
        }
        // Keep the vanilla schedule: requested fixed recipes (scrolls etc.) are handled in the
        // afternoon just as before; the morning work slot is used for draining/enchanting.
        AbstractEntityAICraftingAccessor crafting = (AbstractEntityAICraftingAccessor) (Object) this;
        IAIState craftState = crafting.coloniestrivia$getNextCraftingState();
        if (craftState != AIWorkerState.START_WORKING && !WorldUtil.isPastTime(world, 6000)) {
            cir.setReturnValue(craftState);
            return;
        }
        if (basic.coloniestrivia$wantInventoryDumped()) {
            cir.setReturnValue(skeleton.coloniestrivia$getState());
            return;
        }
        // A pending request step that has its base item and chosen resource is the replacement
        // for the vanilla random enchanted-book production.
        if (EnchanterWorkService.canWork(enchanter)) {
            cir.setReturnValue(AIWorkerState.ENCHANT);
            return;
        }
        int targetMana = Math.min(enchanter.getBuildingLevel() * 20, 99);
        if (basic.coloniestrivia$getPrimarySkillLevel() < targetMana) {
            EnchanterStationsModule module = enchanter.getModule(BuildingModules.ENCHANTER_STATIONS);
            if (module.getBuildingsToGatherFrom().isEmpty()) {
                if (worker.getCitizenData() != null) {
                    worker.getCitizenData().triggerInteraction(new StandardInteraction(
                        Component.translatableEscape("com.minecolonies.coremod.enchanter.nodrainingsset"),
                        ChatPriority.BLOCKING));
                }
                cir.setReturnValue(AIWorkerState.IDLE);
                return;
            }
            int booksInInv = InventoryUtils.getItemCountInItemHandler(
                worker.getInventoryCitizen(), COLONIESTRIVIA_IS_BOOK);
            if (booksInInv <= 0) {
                int booksInBuilding = InventoryUtils.hasBuildingEnoughElseCount(
                    enchanter, COLONIESTRIVIA_IS_BOOK, 1);
                if (booksInBuilding > 0) {
                    basic.coloniestrivia$setNeedsCurrently(new Tuple<>(COLONIESTRIVIA_IS_BOOK, 1));
                    cir.setReturnValue(AIWorkerState.GATHERING_REQUIRED_MATERIALS);
                    return;
                }
                basic.coloniestrivia$requestItem(new ItemStack(Items.BOOK, 1));
                cir.setReturnValue(AIWorkerState.IDLE);
                return;
            }
            BlockPos posToDrainFrom = module.getRandomBuildingToDrainFrom();
            if (posToDrainFrom == null) {
                cir.setReturnValue(AIWorkerState.IDLE);
                return;
            }
            ((JobEnchanter) skeleton.coloniestrivia$getJob()).setBuildingToDrainFrom(posToDrainFrom);
            cir.setReturnValue(AIWorkerState.ENCHANTER_DRAIN);
            return;
        }
        // Request mode never starts a random enchanted-book recipe. With full Mana the enchanter
        // idles until the next custom request step (or requested fixed recipe) becomes available.
        cir.setReturnValue(AIWorkerState.IDLE);
    }

    @Inject(method = "enchant", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$enchantInRequestMode(CallbackInfoReturnable<IAIState> cir) {
        AbstractEntityAIBasicAccessor basic = (AbstractEntityAIBasicAccessor) (Object) this;
        AbstractAISkeletonAccessor skeleton = (AbstractAISkeletonAccessor) (Object) this;
        if (!(basic.coloniestrivia$getBuildingField() instanceof BuildingEnchanter enchanter)) {
            return;
        }
        // While a custom request is in flight, keep replacing the vanilla ENCHANT action even if
        // the setting was switched back to random production. This prevents a half-finished order
        // from stalling and never starts a random enchanted-book recipe during that time.
        if (!EnchanterSettings.isRequestMode(enchanter) && !EnchanterWorkService.hasActiveWork(enchanter)) {
            return;
        }
        cir.setReturnValue(EnchanterWorkService.workerTick(
            enchanter, skeleton.coloniestrivia$getWorker()));
    }
}
