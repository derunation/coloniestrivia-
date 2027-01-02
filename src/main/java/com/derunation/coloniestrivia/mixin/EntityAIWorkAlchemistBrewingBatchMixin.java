package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.requestsystem.manager.IRequestManager;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.colony.requestsystem.requestable.Stack;
import com.minecolonies.api.colony.requestsystem.requestable.crafting.PublicCrafting;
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
import com.minecolonies.core.colony.jobs.JobAlchemist;
import com.minecolonies.core.entity.ai.workers.crafting.EntityAIWorkAlchemist;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import com.minecolonies.core.util.citizenutils.CitizenItemUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Priority-based, mixed-recipe brewing scheduler for the alchemist.
 *
 * <p>MineColonies' vanilla alchemist only works on the head crafting request and plans one
 * batch (three bottles) at a time, so a queue of single-batch potion requests never uses more
 * than one brewing stand. This mixin scans all queued brewing requests and schedules by product
 * tier: strongest potion variant first, then the next tier, finally the base (awkward) potion.
 * Higher-tier orders are started only when a full order batch and its materials are available;
 * the lowest tier is also started when its materials are short, in which case it requests them
 * and may harvest the laboratory's own nether wart. Batches from different recipes can occupy
 * different stands concurrently, limited by the same Dexterity-based stand cap the game uses.
 * Completed outputs are delivered to the matching request; when a request reaches its required
 * amount it is resolved normally and removed from the job queue. Requests are completed by token,
 * so priority scheduling is not restricted to the queue head.</p>
 *
 * <p>When no brewing request remains the original alchemist AI is allowed to run again, which
 * preserves its normal magic-potion crafting and idle nether wart / mistletoe harvesting. No
 * custom persistent state is added; in-flight stands are inferred from their contents.</p>
 */
@Mixin(value = EntityAIWorkAlchemist.class, remap = false)
public abstract class EntityAIWorkAlchemistBrewingBatchMixin {
    @Unique
    private IRecipeStorage coloniestrivia$brewRecipe;

    @Unique
    private IRequest<? extends PublicCrafting> coloniestrivia$brewRequest;

    @Unique
    private BlockPos coloniestrivia$brewTarget;

    @Unique
    private long coloniestrivia$lastNetherwartAttempt;

    @Unique
    private boolean coloniestrivia$probeBooted;

    @Unique
    private String coloniestrivia$lastProbe;

    @Inject(method = "decide", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$priorityBrewing(CallbackInfoReturnable<IAIState> cir) {
        if (!this.coloniestrivia$probeBooted) {
            this.coloniestrivia$probeBooted = true;
            ColoniesTrivia.LOGGER.info(
                "[coloniestrivia][alchemist] {}: priority brewing scheduler active",
                this.coloniestrivia$workerName()
            );
        }
        // Let the vanilla AI finish an already running non-brewing craft (e.g. magic potion).
        if (this.coloniestrivia$currentRecipeStorage() != null
            && this.coloniestrivia$currentRecipeStorage().getIntermediate() != Blocks.BREWING_STAND) {
            return;
        }
        IAIState scheduled = this.coloniestrivia$scheduleBrewing();
        if (scheduled != null) {
            cir.setReturnValue(scheduled);
        }
    }

    @Inject(
        method = "fillUpBrewingStand",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void coloniestrivia$fillScheduledBatch(CallbackInfoReturnable<IAIState> cir) {
        cir.setReturnValue(this.coloniestrivia$fillOneBatch());
    }

    @Inject(
        method = "retrieveBrewableFromBrewingStand",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void coloniestrivia$retrieveScheduledBatch(CallbackInfoReturnable<IAIState> cir) {
        cir.setReturnValue(this.coloniestrivia$retrieveOneBatch());
    }

    @Unique
    private JobAlchemist coloniestrivia$job() {
        return (JobAlchemist) ((AbstractAISkeletonAccessor) (Object) this)
            .coloniestrivia$getJob();
    }

    @Unique
    private AbstractEntityCitizen coloniestrivia$worker() {
        return ((AbstractAISkeletonAccessor) (Object) this).coloniestrivia$getWorker();
    }

    @Unique
    private ServerLevel coloniestrivia$world() {
        return ((AbstractAISkeletonAccessor) (Object) this).coloniestrivia$getWorld();
    }

    @Unique
    private BuildingAlchemist coloniestrivia$building() {
        return (BuildingAlchemist) ((AbstractEntityAIBasicAccessor) (Object) this)
            .coloniestrivia$getBuildingField();
    }

    @Unique
    private IRecipeStorage coloniestrivia$currentRecipeStorage() {
        return ((AbstractEntityAICraftingAccessor) (Object) this)
            .coloniestrivia$getCurrentRecipeStorage();
    }

    @Unique
    private void coloniestrivia$setCurrentRecipeStorage(IRecipeStorage value) {
        ((AbstractEntityAICraftingAccessor) (Object) this)
            .coloniestrivia$setCurrentRecipeStorage(value);
    }

    @Unique
    private IRequest<? extends PublicCrafting> coloniestrivia$currentRequest() {
        return ((AbstractEntityAICraftingAccessor) (Object) this)
            .coloniestrivia$getCurrentRequest();
    }

    @Unique
    private void coloniestrivia$setCurrentRequest(IRequest<? extends PublicCrafting> value) {
        ((AbstractEntityAICraftingAccessor) (Object) this)
            .coloniestrivia$setCurrentRequest(value);
    }

    @Unique
    private void coloniestrivia$setNeedsCurrently(
        Tuple<Predicate<ItemStack>, Integer> value
    ) {
        ((AbstractEntityAIBasicAccessor) (Object) this).coloniestrivia$setNeedsCurrently(value);
    }

    @Unique
    private int coloniestrivia$standCap() {
        int standCount = this.coloniestrivia$building().getAllBrewingStandPositions().size();
        if (standCount <= 0) {
            return 0;
        }
        int skillLevel = this.coloniestrivia$worker().getCitizenData().getCitizenSkillHandler()
            .getLevel(Skill.Dexterity);
        return Math.max(1, Math.min(skillLevel / 10 + 1, standCount));
    }

    /**
     * @return the state to transition to when brewing work exists, or null when there are no
     *         queued brewing requests and the original alchemist AI should run again.
     */
    @SuppressWarnings("unchecked")
    @Unique
    private IAIState coloniestrivia$scheduleBrewing() {
        JobAlchemist alchemistJob = this.coloniestrivia$job();
        IRequestManager manager = alchemistJob.getColony().getRequestManager();
        var recipeManager = IColonyManager.getInstance().getRecipeManager();
        List<IRequest<?>> requests = new ArrayList<>();
        List<IRecipeStorage> recipes = new ArrayList<>();
        List<Integer> tiers = new ArrayList<>();
        for (IToken<?> token : alchemistJob.getTaskQueue()) {
            IRequest<?> request = manager.getRequestForToken(token);
            if (request == null || request.getState() != RequestState.IN_PROGRESS) {
                continue;
            }
            if (!(request.getRequest() instanceof PublicCrafting crafting)) {
                continue;
            }
            IRecipeStorage recipe = recipeManager.getRecipe(crafting.getRecipeID());
            if (recipe == null || recipe.getIntermediate() != Blocks.BREWING_STAND
                || recipe.getCleanedInput().size() < 2) {
                continue;
            }
            if (!ItemStackUtils.compareItemStacksIgnoreStackSize(
                recipe.getPrimaryOutput(), crafting.getStack())) {
                continue;
            }
            int outputPerBatch = Math.max(1, recipe.getPrimaryOutput().getCount());
            int required = Math.max(0, crafting.getCount()) * outputPerBatch;
            int delivered = coloniestrivia$deliveredItems(request, recipe.getPrimaryOutput());
            if (required <= delivered) {
                continue;
            }
            int tier = coloniestrivia$productTier(recipe.getPrimaryOutput());
            if (tier < 0) {
                continue;
            }
            requests.add(request);
            recipes.add(recipe);
            tiers.add(tier);
        }
        if (requests.isEmpty()) {
            this.coloniestrivia$probe("no queued brewing requests; vanilla AI resumes");
            this.coloniestrivia$clearBrewContext();
            return null;
        }

        // Keep a brewing recipe in the vanilla field so its fuel event handlers remain active.
        this.coloniestrivia$setCurrentRecipeStorage(recipes.get(0));
        this.coloniestrivia$setCurrentRequest(null);
        alchemistJob.setMaxCraftingCount(0);
        alchemistJob.setProgress(0);
        alchemistJob.setCraftCounter(0);

        int maxTier = 0;
        for (int tier : tiers) {
            maxTier = Math.max(maxTier, tier);
        }

        // First harvest already finished batches, highest product tier first.
        for (int tier = maxTier; tier >= 0; tier--) {
            for (int i = 0; i < requests.size(); i++) {
                if (tiers.get(i) != tier) {
                    continue;
                }
                IRecipeStorage recipe = recipes.get(i);
                BlockPos completed = coloniestrivia$findCompletedStand(recipe.getPrimaryOutput());
                if (completed == null) {
                    continue;
                }
                this.coloniestrivia$brewRecipe = recipe;
                this.coloniestrivia$brewRequest =
                    (IRequest<? extends PublicCrafting>) requests.get(i);
                this.coloniestrivia$brewTarget = completed;
                this.coloniestrivia$setCurrentRecipeStorage(recipe);
                this.coloniestrivia$probe("retrieving completed "
                    + coloniestrivia$labelOf(recipe.getPrimaryOutput())
                    + " (tier " + tier + ")");
                return AIWorkerState.RETRIEVING_END_PRODUCT_FROM_BREWINGSTAMD;
            }
        }

        int cap = this.coloniestrivia$standCap();
        int occupied = 0;
        BlockPos emptyStand = null;
        for (BlockPos pos : this.coloniestrivia$building().getAllBrewingStandPositions()) {
            if (!this.coloniestrivia$world().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            if (!(this.coloniestrivia$world().getBlockEntity(pos) instanceof BrewingStandBlockEntity stand)) {
                continue;
            }
            if (coloniestrivia$isStandOccupied(stand)) {
                occupied++;
            } else if (emptyStand == null) {
                emptyStand = pos;
            }
        }
        String queueSummary = "queue=" + requests.size() + " maxTier=" + maxTier
            + " cap=" + cap + " occupied=" + occupied + " emptyStand=" + (emptyStand != null);
        if (occupied >= cap || emptyStand == null) {
            this.coloniestrivia$probe("waiting for a free stand: " + queueSummary);
            return AIWorkerState.START_WORKING;
        }

        // Pick the highest-tier order that can start one batch. A higher tier requires a full
        // order batch plus its ingredients in the worker/hut; the lowest tier is selected even
        // when materials are missing so that they can be requested/harvested.
        int[] startablePerTier = new int[maxTier + 1];
        int[] lackingMaterialsPerTier = new int[maxTier + 1];
        int selected = -1;
        for (int tier = maxTier; tier >= 0 && selected < 0; tier--) {
            for (int i = 0; i < requests.size(); i++) {
                if (tiers.get(i) != tier) {
                    continue;
                }
                IRecipeStorage recipe = recipes.get(i);
                int outputPerBatch = Math.max(1, recipe.getPrimaryOutput().getCount());
                int outstanding = this.coloniestrivia$outstandingForRecipe(
                    recipe, requests, recipes);
                int inFlight = this.coloniestrivia$inFlightBatches(recipe) * outputPerBatch;
                int availableDemand = outstanding - inFlight;
                if (tier > 0) {
                    if (availableDemand < outputPerBatch) {
                        continue;
                    }
                    if (!this.coloniestrivia$hasMaterialsForOneBatch(recipe)) {
                        lackingMaterialsPerTier[tier]++;
                        continue;
                    }
                } else if (availableDemand <= 0) {
                    continue;
                }
                startablePerTier[tier]++;
                selected = i;
                break;
            }
        }
        if (selected < 0) {
            this.coloniestrivia$probe("waiting: " + queueSummary
                + " startable=" + Arrays.toString(startablePerTier)
                + " lackingMaterials=" + Arrays.toString(lackingMaterialsPerTier));
            return AIWorkerState.START_WORKING;
        }

        IRecipeStorage recipe = recipes.get(selected);
        this.coloniestrivia$probe("selected tier " + tiers.get(selected) + " "
            + coloniestrivia$labelOf(recipe.getPrimaryOutput()) + " " + queueSummary);
        this.coloniestrivia$setCurrentRecipeStorage(recipe);
        this.coloniestrivia$clearPending();

        if (tiers.get(selected) == 0) {
            boolean missingAny = false;
            boolean missingNetherwart = false;
            for (ItemStorage input : recipe.getCleanedInput()) {
                ItemStack stack = input.getItemStack();
                int available = this.coloniestrivia$countInWorker(stack)
                    + this.coloniestrivia$countInBuilding(stack);
                int needed = input.getAmount();
                if (available >= needed) {
                    continue;
                }
                missingAny = true;
                if (stack.is(Items.NETHER_WART)) {
                    missingNetherwart = true;
                }
                coloniestrivia$requestMissingInput(input, needed - available);
            }
            if (missingAny) {
                if (missingNetherwart
                    && !this.coloniestrivia$building().getAllSoilPositions().isEmpty()
                    && this.coloniestrivia$world().getGameTime() - this.coloniestrivia$lastNetherwartAttempt >= 100L) {
                    this.coloniestrivia$lastNetherwartAttempt = this.coloniestrivia$world().getGameTime();
                    this.coloniestrivia$probe("tier 0 missing nether wart; harvesting own plants");
                    return AIWorkerState.HARVEST_NETHERWART;
                }
                return AIWorkerState.START_WORKING;
            }
        }

        for (ItemStorage input : recipe.getCleanedInput()) {
            ItemStack stack = input.getItemStack();
            Predicate<ItemStack> predicate = stackx -> !ItemStackUtils.isEmpty(stackx)
                && ItemStackUtils.compareItemStacksIgnoreStackSize(stackx, stack);
            int inWorker = InventoryUtils.getItemCountInItemHandler(
                this.coloniestrivia$worker().getInventoryCitizen(), predicate);
            int needed = input.getAmount();
            if (inWorker >= needed) {
                continue;
            }
            int missing = needed - inWorker;
            int inBuilding = InventoryUtils.getCountFromBuilding(this.coloniestrivia$building(), predicate);
            if (inBuilding < missing) {
                this.coloniestrivia$probe("waiting for supplies: " + missing + "x"
                    + coloniestrivia$labelOf(stack) + " (worker=" + inWorker
                    + ", building=" + inBuilding + ")");
                return AIWorkerState.START_WORKING;
            }
            // needsCurrently's integer is the total the worker should end up holding, not the
            // remaining shortfall. Passing the shortfall makes getNeededItem treat a worker who
            // already holds some of the input as done, so the target amount is never reached and
            // the same input is gathered again forever instead of filling the next stand.
            this.coloniestrivia$setNeedsCurrently(new Tuple<>(predicate, needed));
            this.coloniestrivia$probe("gathering " + missing + "x" + coloniestrivia$labelOf(stack)
                + " to reach " + needed + " (worker=" + inWorker + ", building=" + inBuilding + ")");
            return AIWorkerState.GATHERING_REQUIRED_MATERIALS;
        }

        this.coloniestrivia$brewRecipe = recipe;
        this.coloniestrivia$brewRequest = null;
        this.coloniestrivia$brewTarget = emptyStand;
        return AIWorkerState.START_USING_BREWINGSTAND;
    }

    @Unique
    private IAIState coloniestrivia$fillOneBatch() {
        if (this.coloniestrivia$brewRecipe == null || this.coloniestrivia$brewTarget == null) {
            return AIWorkerState.START_WORKING;
        }
        if (!(this.coloniestrivia$world().getBlockEntity(this.coloniestrivia$brewTarget)
            instanceof BrewingStandBlockEntity stand)) {
            this.coloniestrivia$clearPending();
            return AIWorkerState.START_WORKING;
        }
        if (!EntityNavigationUtils.walkToPosInBuilding(
            this.coloniestrivia$worker(), this.coloniestrivia$brewTarget, this.coloniestrivia$building(),
            EntityNavigationUtils.WOKR_IN_BUILDING_DIST
        )) {
            this.coloniestrivia$probe("walking to stand " + this.coloniestrivia$brewTarget.toShortString()
                + " for " + coloniestrivia$labelOf(this.coloniestrivia$brewRecipe.getPrimaryOutput()));
            return AIWorkerState.START_USING_BREWINGSTAND;
        }
        for (int slot = 0; slot < 4; slot++) {
            if (!ItemStackUtils.isEmpty(stand.getItem(slot))) {
                this.coloniestrivia$probe("fill deferred: stand "
                    + this.coloniestrivia$brewTarget.toShortString() + " is no longer empty");
                this.coloniestrivia$clearPending();
                return AIWorkerState.START_WORKING;
            }
        }
        List<ItemStorage> inputs = this.coloniestrivia$brewRecipe.getCleanedInput();
        if (inputs.size() < 2) {
            this.coloniestrivia$clearPending();
            return AIWorkerState.START_WORKING;
        }
        for (ItemStorage input : inputs) {
            ItemStack target = input.getItemStack();
            int present = InventoryUtils.getItemCountInItemHandler(
                this.coloniestrivia$worker().getInventoryCitizen(),
                stack -> !ItemStackUtils.isEmpty(stack)
                    && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, target)
            );
            if (present < input.getAmount()) {
                this.coloniestrivia$probe("fill deferred: worker has " + present + "/"
                    + input.getAmount() + " " + coloniestrivia$labelOf(target));
                this.coloniestrivia$clearPending();
                return AIWorkerState.START_WORKING;
            }
        }

        ItemStorage baseInput = inputs.get(0);
        ItemStack baseStack = baseInput.getItemStack();
        Predicate<ItemStack> basePredicate = stack -> !ItemStackUtils.isEmpty(stack)
            && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, baseStack);
        if (this.coloniestrivia$worker().getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
            this.coloniestrivia$worker().setItemInHand(InteractionHand.MAIN_HAND, baseStack.copy());
        }
        int filled = 0;
        for (int slot = 0; slot < 3 && filled < baseInput.getAmount(); slot++) {
            CitizenItemUtils.hitBlockWithToolInHand(this.coloniestrivia$worker(), this.coloniestrivia$brewTarget);
            InventoryUtils.transferXInItemHandlerIntoSlotInItemHandler(
                this.coloniestrivia$worker().getInventoryCitizen(), basePredicate, 1,
                new InvWrapper(stand), slot);
            filled++;
        }

        ItemStorage ingredientInput = inputs.get(1);
        ItemStack ingredientStack = ingredientInput.getItemStack();
        Predicate<ItemStack> ingredientPredicate = stack -> !ItemStackUtils.isEmpty(stack)
            && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, ingredientStack);
        if (this.coloniestrivia$worker().getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
            this.coloniestrivia$worker().setItemInHand(InteractionHand.MAIN_HAND, ingredientStack.copy());
        }
        CitizenItemUtils.hitBlockWithToolInHand(this.coloniestrivia$worker(), this.coloniestrivia$brewTarget);
        InventoryUtils.transferXInItemHandlerIntoSlotInItemHandler(
            this.coloniestrivia$worker().getInventoryCitizen(), ingredientPredicate,
            Math.max(1, ingredientInput.getAmount()), new InvWrapper(stand), 3);

        this.coloniestrivia$probe("filled stand " + this.coloniestrivia$brewTarget.toShortString()
            + " with " + baseInput.getAmount() + "x" + coloniestrivia$labelOf(baseStack)
            + " + " + ingredientInput.getAmount() + "x"
            + coloniestrivia$labelOf(ingredientStack));
        this.coloniestrivia$clearPending();
        return AIWorkerState.START_WORKING;
    }

    @Unique
    private IAIState coloniestrivia$retrieveOneBatch() {
        if (this.coloniestrivia$brewRecipe == null || this.coloniestrivia$brewRequest == null
            || this.coloniestrivia$brewTarget == null) {
            return AIWorkerState.START_WORKING;
        }
        if (!(this.coloniestrivia$world().getBlockEntity(this.coloniestrivia$brewTarget)
            instanceof BrewingStandBlockEntity stand)) {
            this.coloniestrivia$clearPending();
            return AIWorkerState.START_WORKING;
        }
        if (!EntityNavigationUtils.walkToPosInBuilding(
            this.coloniestrivia$worker(), this.coloniestrivia$brewTarget, this.coloniestrivia$building(),
            EntityNavigationUtils.WOKR_IN_BUILDING_DIST
        )) {
            return AIWorkerState.RETRIEVING_END_PRODUCT_FROM_BREWINGSTAMD;
        }
        ItemStack requested = this.coloniestrivia$brewRequest.getRequest().getStack();
        int before = InventoryUtils.getItemCountInItemHandler(
            this.coloniestrivia$worker().getInventoryCitizen(),
            stack -> ItemStackUtils.compareItemStacksIgnoreStackSize(stack, requested)
        );
        for (int slot = 0; slot < 3; slot++) {
            if (!ItemStackUtils.isEmpty(stand.getItem(slot))) {
                this.coloniestrivia$extractSlot(stand, slot);
            }
        }
        int gained = InventoryUtils.getItemCountInItemHandler(
            this.coloniestrivia$worker().getInventoryCitizen(),
            stack -> ItemStackUtils.compareItemStacksIgnoreStackSize(stack, requested)
        ) - before;
        if (gained > 0) {
            ItemStack delivered = requested.copy();
            delivered.setCount(gained);
            this.coloniestrivia$brewRequest.addDelivery(delivered);
            int outputPerBatch = Math.max(1,
                this.coloniestrivia$brewRecipe.getPrimaryOutput().getCount());
            int required = Math.max(0, this.coloniestrivia$brewRequest.getRequest().getCount())
                * outputPerBatch;
            int deliveredTotal = coloniestrivia$deliveredItems(
                this.coloniestrivia$brewRequest, requested);
            boolean resolved = deliveredTotal >= required;
            if (resolved) {
                this.coloniestrivia$job().getColony().getRequestManager().updateRequestState(
                    this.coloniestrivia$brewRequest.getId(), RequestState.RESOLVED);
            }
            this.coloniestrivia$probe("retrieved " + gained + "x" + coloniestrivia$labelOf(requested)
                + (resolved ? " -> RESOLVED" : " (delivered " + deliveredTotal + "/" + required + ")"));
        }
        this.coloniestrivia$clearPending();
        return AIWorkerState.START_WORKING;
    }

    @Unique
    private void coloniestrivia$extractSlot(BrewingStandBlockEntity stand, int slot) {
        InvWrapper wrapper = new InvWrapper(stand);
        String name = wrapper.getStackInSlot(slot).getDescriptionId();
        int quantity = wrapper.getStackInSlot(slot).getCount();
        InventoryUtils.transferItemStackIntoNextFreeSlotInItemHandler(
            wrapper, slot, this.coloniestrivia$worker().getInventoryCitizen());
        StatsUtil.trackStatByName(this.coloniestrivia$building(), "items_brewed", name, quantity);
        this.coloniestrivia$worker().getCitizenExperienceHandler().addExperience(5.0);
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

    @Unique
    private static boolean coloniestrivia$isStandOccupied(BrewingStandBlockEntity stand) {
        for (int slot = 0; slot < 4; slot++) {
            if (!ItemStackUtils.isEmpty(stand.getItem(slot))) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private static boolean coloniestrivia$completedOutputMatches(
        BrewingStandBlockEntity stand, ItemStack output
    ) {
        if (!ItemStackUtils.isEmpty(stand.getItem(3))) {
            return false;
        }
        boolean any = false;
        for (int slot = 0; slot < 3; slot++) {
            ItemStack stack = stand.getItem(slot);
            if (ItemStackUtils.isEmpty(stack)) {
                continue;
            }
            any = true;
            if (!ItemStackUtils.compareItemStacksIgnoreStackSize(stack, output)) {
                return false;
            }
        }
        return any;
    }

    @Unique
    private static boolean coloniestrivia$inProgressMatches(
        BrewingStandBlockEntity stand, ItemStack base, ItemStack ingredient
    ) {
        boolean any = false;
        for (int slot = 0; slot < 3; slot++) {
            ItemStack stack = stand.getItem(slot);
            if (ItemStackUtils.isEmpty(stack)) {
                continue;
            }
            any = true;
            if (!ItemStackUtils.compareItemStacksIgnoreStackSize(stack, base)) {
                return false;
            }
        }
        if (!any) {
            return false;
        }
        ItemStack slot3 = stand.getItem(3);
        return !ItemStackUtils.isEmpty(slot3)
            && ItemStackUtils.compareItemStacksIgnoreStackSize(slot3, ingredient);
    }

    @Unique
    private BlockPos coloniestrivia$findCompletedStand(ItemStack output) {
        for (BlockPos pos : this.coloniestrivia$building().getAllBrewingStandPositions()) {
            if (!this.coloniestrivia$world().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            if (!(this.coloniestrivia$world().getBlockEntity(pos) instanceof BrewingStandBlockEntity stand)) {
                continue;
            }
            if (coloniestrivia$completedOutputMatches(stand, output)) {
                return pos;
            }
        }
        return null;
    }

    @Unique
    private int coloniestrivia$inFlightBatches(IRecipeStorage recipe) {
        List<ItemStorage> inputs = recipe.getCleanedInput();
        if (inputs.size() < 2) {
            return 0;
        }
        ItemStack base = inputs.get(0).getItemStack();
        ItemStack ingredient = inputs.get(1).getItemStack();
        ItemStack output = recipe.getPrimaryOutput();
        int count = 0;
        for (BlockPos pos : this.coloniestrivia$building().getAllBrewingStandPositions()) {
            if (!this.coloniestrivia$world().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            if (!(this.coloniestrivia$world().getBlockEntity(pos) instanceof BrewingStandBlockEntity stand)) {
                continue;
            }
            if (coloniestrivia$completedOutputMatches(stand, output)
                || coloniestrivia$inProgressMatches(stand, base, ingredient)) {
                count++;
            }
        }
        return count;
    }

    @Unique
    private int coloniestrivia$outstandingForRecipe(
        IRecipeStorage recipe, List<IRequest<?>> requests, List<IRecipeStorage> recipes
    ) {
        int outputPerBatch = Math.max(1, recipe.getPrimaryOutput().getCount());
        int total = 0;
        for (int i = 0; i < requests.size(); i++) {
            if (!recipes.get(i).getToken().equals(recipe.getToken())) {
                continue;
            }
            IRequest<?> request = requests.get(i);
            if (!(request.getRequest() instanceof PublicCrafting crafting)) {
                continue;
            }
            int required = Math.max(0, crafting.getCount()) * outputPerBatch;
            int delivered = coloniestrivia$deliveredItems(request, recipe.getPrimaryOutput());
            total += Math.max(0, required - delivered);
        }
        return total;
    }

    @Unique
    private int coloniestrivia$countInWorker(ItemStack target) {
        return InventoryUtils.getItemCountInItemHandler(
            this.coloniestrivia$worker().getInventoryCitizen(),
            stack -> !ItemStackUtils.isEmpty(stack)
                && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, target)
        );
    }

    @Unique
    private int coloniestrivia$countInBuilding(ItemStack target) {
        return InventoryUtils.getCountFromBuilding(
            this.coloniestrivia$building(),
            stack -> !ItemStackUtils.isEmpty(stack)
                && ItemStackUtils.compareItemStacksIgnoreStackSize(stack, target)
        );
    }

    @Unique
    private boolean coloniestrivia$hasMaterialsForOneBatch(IRecipeStorage recipe) {
        for (ItemStorage input : recipe.getCleanedInput()) {
            ItemStack stack = input.getItemStack();
            if (this.coloniestrivia$countInWorker(stack)
                + this.coloniestrivia$countInBuilding(stack)
                < input.getAmount()) {
                return false;
            }
        }
        return true;
    }

    @Unique
    private void coloniestrivia$requestMissingInput(ItemStorage input, int amount) {
        if (amount <= 0) {
            return;
        }
        if (this.coloniestrivia$hasOpenRequestFor(input.getItemStack())) {
            return;
        }
        ItemStack stack = input.getItemStack().copyWithCount(1);
        this.coloniestrivia$worker().getCitizenData().createRequestAsync(new Stack(stack, amount, 1));
        this.coloniestrivia$probe("requesting " + amount + "x"
            + coloniestrivia$labelOf(input.getItemStack()));
    }

    @Unique
    private boolean coloniestrivia$hasOpenRequestFor(ItemStack wanted) {
        return this.coloniestrivia$building().hasWorkerOpenRequestsFiltered(
            this.coloniestrivia$worker().getCitizenData().getId(),
            request -> request.getRequest() instanceof Stack stack
                && ItemStackUtils.compareItemStacksIgnoreStackSize(stack.getStack(), wanted)
        );
    }

    /**
     * Potion strength tier derived from effect amplifiers: II-level potions are 2, I-level are
     * 1, effect-less base potions such as awkward are 0, and water is excluded (-1).
     */
    @Unique
    private static int coloniestrivia$productTier(ItemStack output) {
        PotionContents contents = output.getOrDefault(
            DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        int maxAmplifier = -1;
        for (MobEffectInstance effect : contents.getAllEffects()) {
            maxAmplifier = Math.max(maxAmplifier, effect.getAmplifier());
        }
        if (maxAmplifier >= 0) {
            return maxAmplifier + 1;
        }
        String path = contents.potion()
            .flatMap(holder -> holder.unwrapKey().map(key -> key.location().getPath()))
            .orElse("");
        if ("water".equals(path)) {
            return -1;
        }
        return 0;
    }

    @Unique
    private void coloniestrivia$clearPending() {
        this.coloniestrivia$brewRecipe = null;
        this.coloniestrivia$brewRequest = null;
        this.coloniestrivia$brewTarget = null;
    }

    @Unique
    private void coloniestrivia$probe(String message) {
        if (message.equals(this.coloniestrivia$lastProbe)) {
            return;
        }
        this.coloniestrivia$lastProbe = message;
        ColoniesTrivia.LOGGER.info(
            "[coloniestrivia][alchemist] {}: {}", this.coloniestrivia$workerName(),
            message
        );
    }

    @Unique
    private String coloniestrivia$workerName() {
        var data = this.coloniestrivia$worker().getCitizenData();
        return data == null ? "unknown" : data.getName();
    }

    /** Short, stable item name for probes; potion variants are distinguished. */
    @Unique
    private static String coloniestrivia$labelOf(ItemStack stack) {
        if (ItemStackUtils.isEmpty(stack)) {
            return "empty";
        }
        String item = String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        return contents.potion()
            .flatMap(holder -> holder.unwrapKey().map(key -> key.location().getPath()))
            .map(path -> item + "[" + path + "]")
            .orElse(item);
    }

    @Unique
    private void coloniestrivia$clearBrewContext() {
        this.coloniestrivia$clearPending();
        if (this.coloniestrivia$currentRecipeStorage() != null
            && this.coloniestrivia$currentRecipeStorage().getIntermediate() == Blocks.BREWING_STAND) {
            this.coloniestrivia$setCurrentRecipeStorage(null);
            this.coloniestrivia$setCurrentRequest(null);
            JobAlchemist alchemistJob = this.coloniestrivia$job();
            alchemistJob.setMaxCraftingCount(0);
            alchemistJob.setProgress(0);
            alchemistJob.setCraftCounter(0);
        }
    }
}
