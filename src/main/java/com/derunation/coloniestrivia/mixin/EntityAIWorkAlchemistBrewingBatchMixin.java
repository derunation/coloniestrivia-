package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.colony.interactionhandling.ChatPriority;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.requestsystem.manager.IRequestManager;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.colony.requestsystem.requestable.crafting.PublicCrafting;
import com.minecolonies.api.colony.requestsystem.requestable.Stack;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.api.util.ItemStackUtils;
import com.minecolonies.api.util.StatsUtil;
import com.minecolonies.api.util.Tuple;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingAlchemist;
import com.minecolonies.core.colony.interactionhandling.StandardInteraction;
import com.minecolonies.core.colony.jobs.JobAlchemist;
import com.minecolonies.core.entity.ai.workers.crafting.EntityAIWorkAlchemist;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import com.minecolonies.core.util.citizenutils.CitizenItemUtils;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the alchemist work several queued brewing requests of the same recipe in parallel.
 *
 * <p>MineColonies creates one crafting request per batch (one batch is three potion bottles), and
 * the vanilla alchemist AI plans materials for only the head request. Even with five brewing
 * stands it therefore starts only one stand when the queue consists of single-batch requests.
 * This mixin keeps a rolling window of consecutive same-recipe requests: it plans materials for
 * the remaining batches in that window (capped by the citizen's attribute-based brewing-stand
 * limit), fills several stands, and delivers each completed stand's batch to the oldest request.
 * When that request has its required amount it is finished normally, which advances the job
 * queue, and the next same-recipe request takes its place until the recipe changes or the queue
 * is exhausted.</p>
 *
 * <p>Delivered counts are derived from the request's real deliveries, so no extra persistent
 * state is needed and an interrupted run is rebuilt from the queue after a reload.</p>
 */
@Mixin(value = EntityAIWorkAlchemist.class, remap = false)
public abstract class EntityAIWorkAlchemistBrewingBatchMixin {
    @Shadow
    protected IJob<?> job;

    @Shadow
    protected AbstractEntityCitizen worker;

    @Shadow
    protected ServerLevel world;

    @Shadow
    public AbstractBuilding building;

    @Shadow
    public IRequest<? extends PublicCrafting> currentRequest;

    @Shadow
    protected IRecipeStorage currentRecipeStorage;

    @Shadow
    private BlockPos walkTo;

    @Shadow
    protected Tuple<Predicate<ItemStack>, Integer> needsCurrently;

    @Shadow
    public abstract void resetValues();

    @Inject(method = "checkForItems", at = @At("HEAD"), remap = false)
    private void coloniestrivia$budgetBeforeItemCheck(
        IRecipeStorage storage, CallbackInfoReturnable<IAIState> cir
    ) {
        this.coloniestrivia$prepareBrewingBudget();
    }

    @Inject(method = "checkIfAbleToSmelt", at = @At("HEAD"), remap = false)
    private void coloniestrivia$budgetBeforeStart(CallbackInfoReturnable<IAIState> cir) {
        this.coloniestrivia$prepareBrewingBudget();
    }

    @Inject(method = "fillUpBrewingStand", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$budgetBeforeFill(CallbackInfoReturnable<IAIState> cir) {
        this.coloniestrivia$prepareBrewingBudget();
        cir.setReturnValue(this.coloniestrivia$fillUpBrewingGroups());
    }

    @Inject(method = "craft", at = @At("HEAD"), remap = false)
    private void coloniestrivia$budgetBeforeCraft(CallbackInfoReturnable<IAIState> cir) {
        this.coloniestrivia$prepareBrewingBudget();
    }

    @Inject(
        method = "retrieveBrewableFromBrewingStand",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void coloniestrivia$retrieveBrewedGroups(CallbackInfoReturnable<IAIState> cir) {
        cir.setReturnValue(this.coloniestrivia$retrieveBatched());
    }

    @Unique
    private JobAlchemist coloniestrivia$job() {
        return (JobAlchemist) this.job;
    }

    @Unique
    private BuildingAlchemist coloniestrivia$building() {
        return (BuildingAlchemist) this.building;
    }

    @Unique
    private int coloniestrivia$standCap() {
        int standCount = this.coloniestrivia$building().getAllBrewingStandPositions().size();
        if (standCount <= 0) {
            return 0;
        }
        int skillLevel = this.worker.getCitizenData().getCitizenSkillHandler()
            .getLevel(Skill.Dexterity);
        return Math.max(1, Math.min(skillLevel / 10 + 1, standCount));
    }

    /** Stands that already hold an ingredient are counted as active, including ones awaiting fuel. */
    @Unique
    private int coloniestrivia$activeStandCount() {
        int count = 0;
        for (BlockPos pos : this.coloniestrivia$building().getAllBrewingStandPositions()) {
            if (!this.world.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            if (this.world.getBlockEntity(pos) instanceof BrewingStandBlockEntity stand
                && !ItemStackUtils.isEmpty(stand.getItem(3))) {
                count++;
            }
        }
        return count;
    }

    @Unique
    private int coloniestrivia$standsAwaitingIngredient() {
        int count = 0;
        for (BlockPos pos : this.coloniestrivia$building().getAllBrewingStandPositions()) {
            if (!this.world.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            if (this.world.getBlockEntity(pos) instanceof BrewingStandBlockEntity stand
                && !ItemStackUtils.isEmpty(stand.getItem(0))
                && !ItemStackUtils.isEmpty(stand.getItem(1))
                && !ItemStackUtils.isEmpty(stand.getItem(2))
                && ItemStackUtils.isEmpty(stand.getItem(3))) {
                count++;
            }
        }
        return count;
    }

    /**
     * Filling logic for the rolling window. One batch is the recipe's output count (three potion
     * bottles). Potion bottles are added while the stands hold fewer planned bottles than the
     * current window; ingredients are gathered and added only for stands whose three potion
     * slots are already full, using real ingredient counts instead of the vanilla formula's
     * three-times over-request. This keeps the existing attribute-based concurrency cap.
     */
    @Unique
    private IAIState coloniestrivia$fillUpBrewingGroups() {
        BuildingAlchemist alchemistBuilding = this.coloniestrivia$building();
        if (alchemistBuilding.getAllBrewingStandPositions().isEmpty()) {
            if (this.worker.getCitizenData() != null) {
                this.worker.getCitizenData().triggerInteraction(
                    new StandardInteraction(
                        Component.translatableEscape("com.minecolonies.coremod.bakery.nofurnace"),
                        ChatPriority.BLOCKING
                    )
                );
            }
            return AIWorkerState.START_WORKING;
        }
        if (this.walkTo == null) {
            return AIWorkerState.START_WORKING;
        }
        if (!(this.world.getBlockEntity(this.walkTo) instanceof BrewingStandBlockEntity stand)) {
            alchemistBuilding.removeBrewingStand(this.walkTo);
            this.walkTo = null;
            return AIWorkerState.START_WORKING;
        }
        if (this.currentRecipeStorage == null || this.currentRequest == null) {
            this.walkTo = null;
            return AIWorkerState.START_WORKING;
        }
        if (!EntityNavigationUtils.walkToPosInBuilding(
            this.worker, this.walkTo, this.building, EntityNavigationUtils.WOKR_IN_BUILDING_DIST
        )) {
            return AIWorkerState.START_USING_BREWINGSTAND;
        }
        List<ItemStorage> inputs = this.currentRecipeStorage.getCleanedInput();
        if (inputs.isEmpty()) {
            this.walkTo = null;
            return AIWorkerState.START_WORKING;
        }
        ItemStack potionStack = inputs.get(0).getItemStack();
        ItemStack outputStack = this.currentRecipeStorage.getPrimaryOutput();
        int outputPerBatch = Math.max(1, outputStack.getCount());
        int budget = this.coloniestrivia$job().getMaxCraftingCount();
        int active = this.coloniestrivia$activeStandCount();
        int cap = this.coloniestrivia$standCap();
        boolean potionSlotEmpty = ItemStackUtils.isEmpty(stand.getItem(0))
            || ItemStackUtils.isEmpty(stand.getItem(1))
            || ItemStackUtils.isEmpty(stand.getItem(2));
        if (potionSlotEmpty) {
            int needed = budget * outputPerBatch
                - this.coloniestrivia$standItemCount(potionStack)
                - this.coloniestrivia$standItemCount(outputStack);
            if (needed <= 0) {
                this.walkTo = null;
                return AIWorkerState.START_WORKING;
            }
            Predicate<ItemStack> potionPredicate = stack -> !ItemStackUtils.isEmpty(stack)
                && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, potionStack);
            int inInventory = InventoryUtils.getItemCountInItemHandler(
                this.worker.getInventoryCitizen(), potionPredicate);
            if (inInventory <= 0) {
                int inBuilding = InventoryUtils.getCountFromBuilding(
                    this.building, potionPredicate);
                if (inBuilding > 0) {
                    this.needsCurrently = new Tuple<>(
                        potionPredicate, Math.min(needed, inBuilding));
                    this.walkTo = null;
                    return AIWorkerState.GATHERING_REQUIRED_MATERIALS;
                }
                this.walkTo = null;
                return AIWorkerState.START_WORKING;
            }
            if (active < cap) {
                if (this.worker.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
                    this.worker.setItemInHand(InteractionHand.MAIN_HAND, potionStack.copy());
                }
                for (int slot = 0; slot < 3 && needed > 0; slot++) {
                    if (ItemStackUtils.isEmpty(stand.getItem(slot))) {
                        CitizenItemUtils.hitBlockWithToolInHand(this.worker, this.walkTo);
                        InventoryUtils.transferXInItemHandlerIntoSlotInItemHandler(
                            this.worker.getInventoryCitizen(), potionPredicate, 1,
                            new InvWrapper(stand), slot);
                        needed--;
                    }
                }
            }
        } else if (ItemStackUtils.isEmpty(stand.getItem(3)) && inputs.size() >= 2) {
            ItemStack ingredientStack = inputs.get(1).getItemStack();
            Predicate<ItemStack> ingredientPredicate = stack -> !ItemStackUtils.isEmpty(stack)
                && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, ingredientStack);
            int inInventory = InventoryUtils.getItemCountInItemHandler(
                this.worker.getInventoryCitizen(), ingredientPredicate);
            if (inInventory <= 0) {
                int inBuilding = InventoryUtils.getCountFromBuilding(
                    this.building, ingredientPredicate);
                if (inBuilding > 0) {
                    int missing = Math.max(1, this.coloniestrivia$standsAwaitingIngredient());
                    this.needsCurrently = new Tuple<>(
                        ingredientPredicate, Math.min(inBuilding, missing));
                    this.walkTo = null;
                    return AIWorkerState.GATHERING_REQUIRED_MATERIALS;
                }
                this.walkTo = null;
                return AIWorkerState.START_WORKING;
            }
            if (active < cap) {
                if (this.worker.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
                    this.worker.setItemInHand(InteractionHand.MAIN_HAND, ingredientStack.copy());
                }
                CitizenItemUtils.hitBlockWithToolInHand(this.worker, this.walkTo);
                InventoryUtils.transferXInItemHandlerIntoSlotInItemHandler(
                    this.worker.getInventoryCitizen(), ingredientPredicate, 1,
                    new InvWrapper(stand), 3);
            }
        }
        this.walkTo = null;
        return AIWorkerState.START_WORKING;
    }

    /**
     * Stores the current rolling window size in the job's max-crafting-count field, which the
     * existing item/gather code already uses for material planning. Progress counters are kept at
     * zero because this mixin completes each individual request when its deliveries are complete
     * instead of waiting for a combined batch counter to finish.
     */
    @Unique
    private void coloniestrivia$prepareBrewingBudget() {
        if (this.currentRecipeStorage == null
            || this.currentRecipeStorage.getIntermediate() != Blocks.BREWING_STAND) {
            return;
        }
        int budget = this.coloniestrivia$brewingBudget();
        if (budget <= 0) {
            if (this.currentRequest == null) {
                return;
            }
            // Fall back to the vanilla one-batch budget rather than keeping an old value
            // (or zero) while materials are still being delivered to the hut.
            budget = 1;
        }
        JobAlchemist alchemistJob = this.coloniestrivia$job();
        alchemistJob.setMaxCraftingCount(budget);
        alchemistJob.setCraftCounter(0);
        alchemistJob.setProgress(0);
    }

    /**
     * Remaining batches in the consecutive same-recipe requests at the head of the queue, capped
     * by the normal attribute-based number of usable stands.
     */
    @Unique
    private int coloniestrivia$brewingBudget() {
        if (this.currentRecipeStorage == null
            || this.currentRecipeStorage.getIntermediate() != Blocks.BREWING_STAND) {
            return 0;
        }
        int standCount = this.coloniestrivia$building().getAllBrewingStandPositions().size();
        if (standCount <= 0) {
            return 0;
        }
        // Same primary skill and formula as MineColonies' getMaxUsableBrewingStands().
        int skillLevel = this.worker.getCitizenData().getCitizenSkillHandler()
            .getLevel(Skill.Dexterity);
        int cap = Math.max(1, Math.min(skillLevel / 10 + 1, standCount));
        int outputPerBatch = Math.max(1, this.currentRecipeStorage.getPrimaryOutput().getCount());
        IRequestManager manager = this.coloniestrivia$job().getColony().getRequestManager();
        IToken<?> headRecipeId = this.currentRequest == null
            ? null : this.currentRequest.getRequest().getRecipeID();
        if (headRecipeId == null) {
            return 0;
        }
        int queueBudget = 0;
        for (IToken<?> token : this.coloniestrivia$job().getTaskQueue()) {
            IRequest<?> request = manager.getRequestForToken(token);
            if (request == null || request.getState() != RequestState.IN_PROGRESS) {
                break;
            }
            if (!(request.getRequest() instanceof PublicCrafting crafting)) {
                break;
            }
            if (!crafting.getRecipeID().equals(headRecipeId)) {
                break;
            }
            int deliveredBatches = coloniestrivia$deliveredItems(request, crafting.getStack())
                / outputPerBatch;
            int remaining = Math.max(0, crafting.getCount() - deliveredBatches);
            queueBudget += remaining;
            if (queueBudget >= cap) {
                queueBudget = cap;
                break;
            }
        }
        if (queueBudget <= 0) {
            return 0;
        }
        // Also cap by materials currently in the worker, hut and stands. Otherwise a budget
        // raised above the head request could make checkForItems cancel a request that would
        // have succeeded with one batch. Already produced output in stands counts as completed
        // batches; inputs in the worker/hut/stands count toward uncompleted batches.
        int completedBatches = coloniestrivia$standItemCount(
            this.currentRecipeStorage.getPrimaryOutput()) / outputPerBatch;
        int materialBudget = Integer.MAX_VALUE;
        for (ItemStorage input : this.currentRecipeStorage.getCleanedInput()) {
            ItemStack inputStack = input.getItemStack();
            Predicate<ItemStack> predicate = stack -> !ItemStackUtils.isEmpty(stack)
                && new Stack(stack, false).matches(inputStack);
            int available = InventoryUtils.getItemCountInItemHandler(
                    this.worker.getInventoryCitizen(), predicate)
                + InventoryUtils.getCountFromBuilding(this.building, predicate)
                + coloniestrivia$standItemCount(inputStack);
            int possible = available / Math.max(1, input.getAmount()) + completedBatches;
            materialBudget = Math.min(materialBudget, possible);
        }
        return Math.min(queueBudget, Math.max(0, materialBudget));
    }

    @Unique
    private int coloniestrivia$standItemCount(ItemStack target) {
        int count = 0;
        for (BlockPos pos : this.coloniestrivia$building().getAllBrewingStandPositions()) {
            if (!this.world.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            if (!(this.world.getBlockEntity(pos) instanceof BrewingStandBlockEntity stand)) {
                continue;
            }
            for (int slot = 0; slot < 4; slot++) {
                ItemStack stack = stand.getItem(slot);
                if (!ItemStackUtils.isEmpty(stack)
                    && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, target)) {
                    count += stack.getCount();
                }
            }
        }
        return count;
    }

    @Unique
    private static int coloniestrivia$deliveredItems(IRequest<?> request, ItemStack target) {
        int total = 0;
        for (ItemStack stack : request.getDeliveries()) {
            if (!stack.isEmpty()
                && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, target)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /**
     * Replacement for retrieveBrewableFromBrewingStand: extracts one completed stand, credits its
     * batch to the head request, and advances to the next same-recipe request when the head
     * request is satisfied. Only the final request ends the run and returns INVENTORY_FULL.
     */
    @Unique
    private IAIState coloniestrivia$retrieveBatched() {
        JobAlchemist alchemistJob = this.coloniestrivia$job();
        if (this.walkTo == null || this.currentRequest == null
            || this.currentRecipeStorage == null) {
            return AIWorkerState.START_WORKING;
        }
        BlockEntity entity = this.world.getBlockEntity(this.walkTo);
        if (!(entity instanceof BrewingStandBlockEntity stand)) {
            this.walkTo = null;
            return AIWorkerState.START_WORKING;
        }
        if (!EntityNavigationUtils.walkToPosInBuilding(
            this.worker, this.walkTo, this.building, EntityNavigationUtils.WOKR_IN_BUILDING_DIST
        )) {
            return AIWorkerState.RETRIEVING_END_PRODUCT_FROM_BREWINGSTAMD;
        }
        this.walkTo = null;
        ItemStack requested = this.currentRequest.getRequest().getStack();
        int before = InventoryUtils.getItemCountInItemHandler(
            this.worker.getInventoryCitizen(),
            stack -> ItemStackUtils.compareItemStacksIgnoreStackSize(stack, requested)
        );
        for (int slot = 0; slot < 3; slot++) {
            if (!ItemStackUtils.isEmpty(stand.getItem(slot))) {
                this.coloniestrivia$extractSlot(stand, slot);
            }
        }
        int gained = InventoryUtils.getItemCountInItemHandler(
            this.worker.getInventoryCitizen(),
            stack -> ItemStackUtils.compareItemStacksIgnoreStackSize(stack, requested)
        ) - before;
        if (gained > 0) {
            ItemStack delivered = requested.copy();
            delivered.setCount(gained);
            this.currentRequest.addDelivery(delivered);
            int outputPerBatch = Math.max(1,
                this.currentRecipeStorage.getPrimaryOutput().getCount());
            int required = Math.max(0, this.currentRequest.getRequest().getCount())
                * outputPerBatch;
            int deliveredTotal = coloniestrivia$deliveredItems(
                this.currentRequest, requested);
            if (deliveredTotal >= required) {
                IToken<?> headRecipeId = this.currentRequest.getRequest().getRecipeID();
                alchemistJob.finishRequest(true);
                IRequest<? extends PublicCrafting> next = alchemistJob.getCurrentTask();
                boolean continueSameRecipe = next != null
                    && next.getState() == RequestState.IN_PROGRESS
                    && next.getRequest().getRecipeID().equals(headRecipeId);
                if (continueSameRecipe) {
                    this.currentRequest = next;
                    this.coloniestrivia$prepareBrewingBudget();
                    return AIWorkerState.START_WORKING;
                }
                this.currentRequest = null;
                this.currentRecipeStorage = null;
                this.resetValues();
                this.worker.decreaseSaturationForAction();
                alchemistJob.incrementActionsDone();
                return AIWorkerState.INVENTORY_FULL;
            }
        }
        this.coloniestrivia$prepareBrewingBudget();
        return AIWorkerState.START_WORKING;
    }

    @Unique
    private void coloniestrivia$extractSlot(BrewingStandBlockEntity stand, int slot) {
        InvWrapper wrapper = new InvWrapper(stand);
        String name = wrapper.getStackInSlot(slot).getDescriptionId();
        int quantity = wrapper.getStackInSlot(slot).getCount();
        InventoryUtils.transferItemStackIntoNextFreeSlotInItemHandler(
            wrapper, slot, this.worker.getInventoryCitizen());
        StatsUtil.trackStatByName(this.building, "items_brewed", name, quantity);
        this.worker.getCitizenExperienceHandler().addExperience(5.0);
    }
}
