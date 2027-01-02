package com.derunation.coloniestrivia.enchant;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.colony.requestsystem.manager.IRequestManager;
import com.minecolonies.api.colony.requestsystem.location.ILocation;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.colony.requestsystem.requestable.Stack;
import com.minecolonies.api.colony.requestsystem.requester.IRequester;
import com.minecolonies.api.colony.requestsystem.resolver.IRequestResolver;
import com.minecolonies.api.colony.requestsystem.resolver.player.IPlayerRequestResolver;
import com.minecolonies.api.colony.requestsystem.resolver.retrying.IRetryingRequestResolver;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.api.items.ModItems;
import com.minecolonies.api.util.ItemStackUtils;
import com.minecolonies.api.util.constant.TypeConstants;
import com.minecolonies.core.colony.buildings.workerbuildings.BuildingEnchanter;
import com.minecolonies.core.colony.buildings.workerbuildings.PostBox;
import com.minecolonies.core.colony.requestsystem.management.IStandardRequestManager;
import com.minecolonies.core.network.messages.client.CircleParticleEffectMessage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Server-side state machine for the request-production enchanter.
 *
 * <p>One enchanter processes one enchanted-item request at a time. The request tree is:
 * <pre>
 * main enchanted item
 *  ├─ blank base item (native Stack request)
 *  └─ 1× enchant XXX (EnchantStepRequest)
 *      ├─ target-level enchanted book ×1
 *      ├─ lower-level enchanted book ×2
 *      └─ ancient tome ×1
 * </pre>
 * The three children of the step are alternatives; any one that is satisfied or taken over can
 * be selected and the others are detached and cancelled. Book requests are kept while the
 * enchanter self-enchants with Mana or an ancient tome. All state is in memory; if the server is
 * stopped mid-order the request stays in the request system, but this prototype does not rebuild
 * the in-memory work state after a reload.</p>
 */
public final class EnchanterWorkService {
    private static final int BOOK_WAIT_TICKS = 200;
    private static final int MAX_PROGRESS_TICKS = 300;

    private static final Map<Key, State> STATES = new HashMap<>();
    private static final Map<Key, Pending> PENDING = new HashMap<>();
    private static final List<Item> SUPPORTED_ITEMS = new ArrayList<>();
    private static long tickCounter = 0L;
    private static int resolverCheckCounter = 20;

    private EnchanterWorkService() {
    }

    private record Key(int colonyId, BlockPos pos) {
    }

    private enum Phase {
        NOT_STARTED,
        WAIT_HIGH_BOOK,
        WAIT_LOW_BOOK,
        WAIT_MANUAL
    }

    public enum Route {
        NONE,
        HIGH_BOOK,
        LOW_BOOK,
        ANCIENT,
        MANA
    }

    public record EnchantEntry(ResourceLocation id, int level, boolean treasure, String displayName) {
    }

    private static final class Option {
        final IToken<?> token;
        final IToken<?> initialResolver;

        Option(IToken<?> token, IToken<?> initialResolver) {
            this.token = token;
            this.initialResolver = initialResolver;
        }
    }

    private static final class StepState {
        IToken<?> token;
        EnchantEntry entry;
        Phase phase = Phase.NOT_STARTED;
        long deadline;
        Option highBook;
        Option lowBook;
        Option ancientBook;
        Route route = Route.NONE;
        boolean routeFromCommit;
        int progress;
        boolean ancientRequested;
    }

    private static final class Pending {
        final BuildingEnchanter building;
        final Deque<IToken<?>> tokens = new ArrayDeque<>();

        Pending(BuildingEnchanter building) {
            this.building = building;
        }
    }

    private static final class State {
        final Key key;
        final BuildingEnchanter building;
        final IColony colony;
        final IToken<?> mainToken;
        final ItemStack target;
        final List<EnchantEntry> entries;
        final Map<ResourceLocation, Integer> applied = new LinkedHashMap<>();
        int nextIndex;
        IToken<?> basalToken;
        StepState step;
        ItemStack heldItem = ItemStack.EMPTY;

        State(Key key, BuildingEnchanter building, IToken<?> mainToken, ItemStack target, List<EnchantEntry> entries) {
            this.key = key;
            this.building = building;
            this.colony = building.getColony();
            this.mainToken = mainToken;
            this.target = target.copyWithCount(1);
            this.entries = entries;
        }
    }

    private static Key key(BuildingEnchanter building) {
        return new Key(building.getColony().getID(), building.getPosition().immutable());
    }

    // ------------------------------------------------------------------
    // Life-cycle and server tick
    // ------------------------------------------------------------------

    public static void clear() {
        STATES.clear();
        PENDING.clear();
        resolverCheckCounter = 20;
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        tickCounter++;
        if (++resolverCheckCounter >= 20) {
            resolverCheckCounter = 0;
            try {
                ensureMatchingCoverage();
                for (IColony colony : IColonyManager.getInstance().getAllColonies()) {
                    if (colony != null) {
                        ensureResolvers(colony);
                    }
                }
            } catch (RuntimeException exception) {
                ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] resolver registration check failed", exception);
            }
        }
        for (State state : new ArrayList<>(STATES.values())) {
            try {
                tickState(state);
            } catch (RuntimeException exception) {
                ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] tick failed for {}", state.key, exception);
            }
        }
        for (Key key : new ArrayList<>(PENDING.keySet())) {
            Pending pending = PENDING.get(key);
            if (pending == null || pending.building == null || pending.building.getColony() == null) {
                PENDING.remove(key);
                continue;
            }
            IRequestManager manager = pending.building.getColony().getRequestManager();
            if (manager == null) {
                continue;
            }
            try {
                tryStartNext(key, manager);
            } catch (RuntimeException exception) {
                ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] queue start failed for {}", key, exception);
            }
        }
    }

    /**
     * MineColonies only compares components registered in its compatibility data. Most modded
     * equipment is not registered, which would make the native Stack request for a blank base
     * item accept an already-enchanted item. Register the enchantment-related components for
     * every enchantable piece of armor/tool/weapon this mod's picker offers. The compatibility
     * map is rebuilt by MineColonies on resource reload, so this is re-applied periodically
     * (cheaply, from a cached item list).
     */
    private static void ensureMatchingCoverage() {
        if (SUPPORTED_ITEMS.isEmpty()) {
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack sample = new ItemStack(item);
                if (EnchanterItemCategories.isSupported(sample)) {
                    SUPPORTED_ITEMS.add(item);
                }
            }
        }
        if (SUPPORTED_ITEMS.isEmpty()) {
            return;
        }
        Map<Item, Set<DataComponentType<?>>> map = ItemStackUtils.CHECKED_NBT_KEYS;
        if (map == null) {
            return;
        }
        for (Item item : SUPPORTED_ITEMS) {
            Set<DataComponentType<?>> existing = map.get(item);
            if (existing != null && existing.contains(DataComponents.ENCHANTMENTS)) {
                continue;
            }
            Set<DataComponentType<?>> keys = existing == null ? new HashSet<>() : new HashSet<>(existing);
            keys.add(DataComponents.ENCHANTMENTS);
            map.put(item, keys);
        }
        Set<DataComponentType<?>> bookKeys = map.get(Items.ENCHANTED_BOOK);
        if (bookKeys == null || !bookKeys.contains(DataComponents.STORED_ENCHANTMENTS)) {
            Set<DataComponentType<?>> keys = bookKeys == null ? new HashSet<>() : new HashSet<>(bookKeys);
            keys.add(DataComponents.STORED_ENCHANTMENTS);
            map.put(Items.ENCHANTED_BOOK, keys);
        }
    }

    private static void ensureResolvers(IColony colony) {
        IRequestManager manager = colony.getRequestManager();
        if (!(manager instanceof IStandardRequestManager standard)) {
            return;
        }
        if (!(colony.getWorld() instanceof ServerLevel)) {
            return;
        }
        for (IBuilding building : colony.getServerBuildingManager().getBuildings().values()) {
            if (!(building instanceof BuildingEnchanter enchanter)) {
                continue;
            }
            try {
                ensureOurResolverRegistered(enchanter, manager, standard);
                recoverStates(colony, enchanter, manager);
                if (EnchanterSettings.isRequestMode(enchanter)) {
                    reassignOrphanedMains(enchanter, manager, standard);
                }
            } catch (RuntimeException exception) {
                ColoniesTrivia.LOGGER.warn("[coloniestrivia][enchant] could not register resolver for {}", building.getPosition(), exception);
            }
        }
    }

    /**
     * Makes sure this building's own {@link EnchanterRequestResolver} is registered, without
     * re-registering the native resolvers that other modules (for example the enchanter's
     * crafting worker module) already provide. The enchanter always has a native crafting
     * resolver, so the old "no resolver registered at all" check never fired for existing saves.
     */
    private static void ensureOurResolverRegistered(
        BuildingEnchanter building, IRequestManager manager, IStandardRequestManager standard
    ) {
        Collection<IToken<?>> tokens = standard.getProviderHandler().getRegisteredResolvers(building);
        for (IToken<?> token : new ArrayList<>(tokens)) {
            try {
                IRequestResolver<?> resolver = manager.getResolverForToken(token);
                if (resolver instanceof EnchanterRequestResolver
                    && resolver.getLocation().getInDimensionLocation().equals(building.getPosition())) {
                    return;
                }
            } catch (RuntimeException ignored) {
                // Stale token in the provider assignment; a fresh resolver is appended below.
            }
        }
        try {
            ILocation location = building.getRequester().getLocation();
            IToken<?> resolverToken = manager.getFactoryController().getNewInstance(TypeConstants.ITOKEN);
            EnchanterRequestResolver resolver = new EnchanterRequestResolver(location, resolverToken);
            List<IRequestResolver<?>> resolvers = List.of(resolver);
            Collection<IToken<?>> newTokens = standard.getResolverHandler().registerResolvers(resolvers);
            Map<IToken<?>, Collection<IToken<?>>> assignments =
                standard.getProviderResolverAssignmentDataStore().getAssignments();
            Collection<IToken<?>> existing = assignments.get(building.getId());
            List<IToken<?>> updated = existing == null ? new ArrayList<>() : new ArrayList<>(existing);
            updated.addAll(newTokens);
            assignments.put(building.getId(), updated);
            manager.markDirty();
            ColoniesTrivia.LOGGER.info(
                "[coloniestrivia][enchant] 已为附魔师 {} 补注册附魔请求解析器", building.getPosition().toShortString());
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.error(
                "[coloniestrivia][enchant] 为附魔师 {} 补注册附魔请求解析器失败",
                building.getPosition().toShortString(), exception);
        }
    }

    /**
     * Moves an enchanted-item main request that is still sitting on the player/retry fallback
     * resolver (or was left unassigned before this resolver existed) over to this enchanter.
     * This makes orders created by an earlier version of the mod, or while the enchanter was
     * briefly switched to random production, continue without the player having to re-order.
     */
    private static void reassignOrphanedMains(
        BuildingEnchanter building, IRequestManager manager, IStandardRequestManager standard
    ) {
        for (IRequest<?> request : new ArrayList<>(standard.getRequestIdentitiesDataStore().getIdentities().values())) {
            if (request == null || !(request.getRequest() instanceof EnchantItemRequestable)
                || request.hasChildren()) {
                continue;
            }
            RequestState state = request.getState();
            if (state == RequestState.IN_PROGRESS) {
                try {
                    IRequestResolver<?> resolver = manager.getResolverForRequest(request.getId());
                    if (resolver instanceof EnchanterRequestResolver) {
                        continue;
                    }
                    if (!(resolver instanceof IPlayerRequestResolver)
                        && !(resolver instanceof IRetryingRequestResolver)) {
                        continue;
                    }
                    manager.reassignRequest(request.getId(), List.of());
                } catch (RuntimeException ignored) {
                    // Request state is changing; the next periodic pass retries.
                }
            } else if (state == RequestState.ASSIGNING || state == RequestState.REPORTED) {
                try {
                    manager.assignRequest(request.getId());
                } catch (RuntimeException ignored) {
                    // No request-mode enchanter has registered yet; the next pass retries.
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Recovery after a world reload
    // ------------------------------------------------------------------

    /**
     * Rebuilds the in-memory work state from the persisted request tree. MineColonies persists
     * the parent/child links of our main, step and option requests, so an order that was in
     * progress when the world was saved can continue after a reload. Only requests still
     * assigned to this building's custom resolver are considered.
     */
    private static void recoverStates(IColony colony, BuildingEnchanter building, IRequestManager manager) {
        if (!(manager instanceof IStandardRequestManager standard)) {
            return;
        }
        Key key = key(building);
        List<IRequest<?>> snapshot;
        try {
            snapshot = new ArrayList<>(standard.getRequestIdentitiesDataStore().getIdentities().values());
        } catch (RuntimeException exception) {
            return;
        }
        for (IRequest<?> request : snapshot) {
            if (request == null || request.getState() != RequestState.IN_PROGRESS
                || !(request.getRequest() instanceof EnchantItemRequestable itemRequest)) {
                continue;
            }
            State active = STATES.get(key);
            if (active != null && active.mainToken.equals(request.getId())) {
                continue;
            }
            Pending pending = PENDING.get(key);
            if (pending != null && pending.tokens.contains(request.getId())) {
                continue;
            }
            try {
                IRequestResolver<?> resolver = manager.getResolverForRequest(request.getId());
                if (!(resolver instanceof EnchanterRequestResolver)
                    || !resolver.getLocation().getInDimensionLocation().equals(building.getPosition())) {
                    continue;
                }
            } catch (RuntimeException exception) {
                continue;
            }
            if (active != null) {
                PENDING.computeIfAbsent(key, ignored -> new Pending(building)).tokens.addLast(request.getId());
                continue;
            }
            State recovered = recoverState(building, request, itemRequest, manager);
            if (recovered != null) {
                STATES.put(key, recovered);
            } else {
                PENDING.computeIfAbsent(key, ignored -> new Pending(building)).tokens.addLast(request.getId());
            }
        }
    }

    private static State recoverState(
        BuildingEnchanter building, IRequest<?> mainRequest, EnchantItemRequestable itemRequest, IRequestManager manager
    ) {
        if (!(building.getColony().getWorld() instanceof ServerLevel level)) {
            return null;
        }
        List<EnchantEntry> entries = entriesOf(level, itemRequest.getTarget());
        if (entries.isEmpty()) {
            return null;
        }
        State state = new State(key(building), building, mainRequest.getId(), itemRequest.getTarget(), entries);
        IToken<?> stepToken = null;
        EnchantStepRequestable stepRequestable = null;
        for (IToken<?> childToken : mainRequest.getChildren()) {
            IRequest<?> child = requestOrNull(manager, childToken);
            if (child == null) {
                continue;
            }
            if (child.getState() == RequestState.IN_PROGRESS
                && child.getRequest() instanceof EnchantStepRequestable step) {
                stepToken = childToken;
                stepRequestable = step;
            } else if (child.getRequest() instanceof Stack stack
                && !stack.getStack().isEmpty()
                && stack.getStack().getItem() == state.target.getItem()) {
                state.basalToken = childToken;
            }
        }
        int stepIndex = -1;
        if (stepRequestable != null) {
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).id().equals(stepRequestable.getEnchantId())
                    && entries.get(i).level() == stepRequestable.getLevel()) {
                    stepIndex = i;
                    break;
                }
            }
        }
        int prefix = findAppliedPrefix(state);
        state.nextIndex = stepIndex >= 0 ? stepIndex : prefix;
        for (int i = 0; i < state.nextIndex && i < entries.size(); i++) {
            state.applied.put(entries.get(i).id(), entries.get(i).level());
        }
        if (stepRequestable != null && stepToken != null) {
            StepState step = new StepState();
            step.token = stepToken;
            step.entry = stepIndex >= 0 ? entries.get(stepIndex)
                : entries.get(Math.min(prefix, entries.size() - 1));
            IRequest<?> stepRequest = requestOrNull(manager, stepToken);
            if (stepRequest != null) {
                for (IToken<?> childToken : stepRequest.getChildren()) {
                    IRequest<?> child = requestOrNull(manager, childToken);
                    if (child == null || !(child.getRequest() instanceof Stack stack)) {
                        continue;
                    }
                    ItemStack sample = stack.getStack();
                    if (sample.getItem() == Items.ENCHANTED_BOOK) {
                        if (isEnchantedBook(sample, state, step.entry.id(), step.entry.level())) {
                            step.highBook = new Option(childToken, resolverId(manager, childToken));
                        } else if (step.entry.level() > 1 && stack.getCount() == 2
                            && isEnchantedBook(sample, state, step.entry.id(), step.entry.level() - 1)) {
                            step.lowBook = new Option(childToken, resolverId(manager, childToken));
                        }
                    } else if (isAncientTome(sample)) {
                        step.ancientBook = new Option(childToken, resolverId(manager, childToken));
                    }
                }
            }
            step.phase = step.lowBook != null ? Phase.WAIT_LOW_BOOK
                : (step.highBook != null ? Phase.WAIT_HIGH_BOOK
                : (step.ancientBook != null ? Phase.WAIT_MANUAL : Phase.NOT_STARTED));
            if (step.phase == Phase.WAIT_LOW_BOOK || step.phase == Phase.WAIT_HIGH_BOOK) {
                step.deadline = tickCounter + BOOK_WAIT_TICKS;
            }
            state.step = step;
        }
        log(state, "从持久化请求树恢复附魔工作状态（步骤 "
            + (Math.min(state.nextIndex + 1, entries.size())) + "/" + entries.size()
            + (state.step != null ? "，阶段 " + state.step.phase : "，尚未创建步骤") + "）");
        return state;
    }

    private static int findAppliedPrefix(State state) {
        if (!(state.colony.getWorld() instanceof ServerLevel level)) {
            return 0;
        }
        int best = 0;
        for (IItemHandler handler : state.building.getHandlers()) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (stack.isEmpty() || stack.getItem() != state.target.getItem() || stack.getDamageValue() != 0) {
                    continue;
                }
                ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
                int max = Math.min(state.entries.size(), enchantments.size());
                for (int k = max; k >= 1; k--) {
                    if (enchantments.size() != k) {
                        continue;
                    }
                    boolean matches = true;
                    for (int i = 0; i < k; i++) {
                        Holder<Enchantment> holder = holder(level, state.entries.get(i).id());
                        if (holder == null || enchantments.getLevel(holder) != state.entries.get(i).level()) {
                            matches = false;
                            break;
                        }
                    }
                    if (matches) {
                        best = Math.max(best, k);
                        break;
                    }
                }
            }
        }
        return best;
    }

    private static IToken<?> resolverId(IRequestManager manager, IToken<?> requestToken) {
        try {
            IRequestResolver<?> resolver = manager.getResolverForRequest(requestToken);
            return resolver == null ? null : resolver.getId();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static void tickState(State state) {
        IRequestManager manager = state.colony.getRequestManager();
        if (manager == null) {
            STATES.remove(state.key);
            return;
        }
        IRequest<?> main = requestOrNull(manager, state.mainToken);
        if (main == null) {
            STATES.remove(state.key);
            return;
        }
        RequestState mainState = main.getState();
        if (mainState == RequestState.CANCELLED || mainState == RequestState.FAILED
            || mainState == RequestState.OVERRULED || mainState == RequestState.COMPLETED
            || mainState == RequestState.RECEIVED) {
            STATES.remove(state.key);
            return;
        }
        if (mainState != RequestState.IN_PROGRESS) {
            return;
        }
        if (state.step == null) {
            ensureMainProgress(state, manager, main);
            return;
        }
        refreshStep(state, manager);
    }

    // ------------------------------------------------------------------
    // Resolver callbacks
    // ------------------------------------------------------------------

    public static void onMainReady(BuildingEnchanter building, IRequestManager manager, IToken<?> mainToken) {
        if (building == null || manager == null || mainToken == null) {
            return;
        }
        Key key = key(building);
        State active = STATES.get(key);
        if (active != null && active.mainToken.equals(mainToken)) {
            IRequest<?> main = requestOrNull(manager, mainToken);
            if (main != null) {
                ensureMainProgress(active, manager, main);
            }
            return;
        }
        Pending pending = PENDING.computeIfAbsent(key, ignored -> new Pending(building));
        if (!pending.tokens.contains(mainToken)) {
            pending.tokens.addLast(mainToken);
        }
        if (active == null) {
            tryStartNext(key, manager);
        }
    }

    public static void onStepReady(BuildingEnchanter building, IRequestManager manager, IToken<?> stepToken) {
        if (building == null || manager == null || stepToken == null) {
            return;
        }
        State state = STATES.get(key(building));
        if (state == null || state.step == null || !state.step.token.equals(stepToken)) {
            return;
        }
        refreshStep(state, manager);
    }

    public static void onRequestUnassigned(
        EnchanterRequestResolver resolver, IRequestManager manager, IRequest<?> request
    ) {
        if (resolver == null || manager == null || request == null || manager.getColony() == null) {
            return;
        }
        try {
            BuildingEnchanter building = manager.getColony().getServerBuildingManager()
                .getBuilding(resolver.getLocation().getInDimensionLocation(), BuildingEnchanter.class);
            if (building == null) {
                Pending pending = null;
                for (Map.Entry<Key, Pending> entry : PENDING.entrySet()) {
                    if (entry.getKey().pos().equals(resolver.getLocation().getInDimensionLocation())) {
                        pending = entry.getValue();
                    }
                }
                if (pending != null) {
                    pending.tokens.remove(request.getId());
                }
                return;
            }
            Key key = key(building);
            if (request.getRequest() instanceof EnchantItemRequestable) {
                State state = STATES.get(key);
                if (state != null && state.mainToken.equals(request.getId())) {
                    STATES.remove(key);
                    log(state, "主请求被取消或重新分配");
                }
                Pending pending = PENDING.get(key);
                if (pending != null) {
                    pending.tokens.remove(request.getId());
                }
            } else if (request.getRequest() instanceof EnchantStepRequestable) {
                State state = STATES.get(key);
                if (state != null && state.step != null && state.step.token.equals(request.getId())) {
                    // The native request system cancels all children and reassigns a parent when
                    // one of its children is cancelled directly. The step token stays the same, so
                    // keep the step and reset its timeline instead of creating a duplicate step.
                    StepState step = state.step;
                    step.highBook = null;
                    step.lowBook = null;
                    step.ancientBook = null;
                    step.route = Route.NONE;
                    step.routeFromCommit = false;
                    step.progress = 0;
                    step.phase = Phase.NOT_STARTED;
                    step.deadline = 0L;
                }
            }
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("[coloniestrivia][enchant] cleanup failed for {}", request.getId(), exception);
        }
    }

    // ------------------------------------------------------------------
    // Queue and step setup
    // ------------------------------------------------------------------

    private static void tryStartNext(Key key, IRequestManager manager) {
        if (STATES.containsKey(key)) {
            return;
        }
        Pending pending = PENDING.get(key);
        if (pending == null) {
            return;
        }
        BuildingEnchanter building = pending.building;
        if (building == null || building.getColony() == null || building.getColony().getRequestManager() != manager) {
            PENDING.remove(key);
            return;
        }
        while (!pending.tokens.isEmpty()) {
            IToken<?> token = pending.tokens.pollFirst();
            IRequest<?> request = requestOrNull(manager, token);
            if (request == null || request.getState() != RequestState.IN_PROGRESS
                || !(request.getRequest() instanceof EnchantItemRequestable itemRequest)) {
                continue;
            }
            State state = initialize(building, token, itemRequest);
            if (state == null) {
                continue;
            }
            STATES.put(key, state);
            createBasalChild(state, manager, request);
            startStep(state, manager, request);
            return;
        }
        if (pending.tokens.isEmpty()) {
            PENDING.remove(key);
        }
    }

    private static State initialize(BuildingEnchanter building, IToken<?> mainToken, EnchantItemRequestable itemRequest) {
        if (building.getColony() == null || !(building.getColony().getWorld() instanceof ServerLevel level)) {
            return null;
        }
        ItemStack target = itemRequest.getTarget();
        List<EnchantEntry> entries = entriesOf(level, target);
        if (entries.isEmpty()) {
            notifyColony(level, "附魔请求没有可处理的附魔，已跳过");
            return null;
        }
        return new State(key(building), building, mainToken, target, entries);
    }

    private static List<EnchantEntry> entriesOf(ServerLevel level, ItemStack stack) {
        List<EnchantEntry> entries = new ArrayList<>();
        if (stack.isEmpty()) {
            return entries;
        }
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        for (var entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            int enchantLevel = entry.getIntValue();
            Optional<ResourceKey<Enchantment>> key = holder.unwrapKey();
            if (key.isEmpty() || enchantLevel < 1) {
                continue;
            }
            ResourceLocation id = key.get().location();
            boolean treasure = holder.is(EnchantmentTags.TREASURE);
            String name = Enchantment.getFullname(holder, enchantLevel).getString();
            entries.add(new EnchantEntry(id, enchantLevel, treasure, name));
        }
        entries.sort((a, b) -> a.id().toString().compareTo(b.id().toString()));
        return entries;
    }

    private static void ensureMainProgress(State state, IRequestManager manager, IRequest<?> mainRequest) {
        if (mainRequest.getState() != RequestState.IN_PROGRESS) {
            return;
        }
        if (state.step == null) {
            if (state.nextIndex < state.entries.size()) {
                startStep(state, manager, mainRequest);
            } else {
                finishMain(state, manager, mainRequest);
            }
        }
    }

    private static void createBasalChild(State state, IRequestManager manager, IRequest<?> mainRequest) {
        try {
            IRequester resolver = manager.getResolverForRequest(state.mainToken);
            if (resolver == null) {
                return;
            }
            ItemStack base = new ItemStack(state.target.getItem());
            IToken<?> token = manager.createRequest(resolver, new Stack(base, 1, 1));
            IRequest<?> child = requestOrNull(manager, token);
            if (child == null) {
                return;
            }
            child.setParent(state.mainToken);
            mainRequest.addChild(token);
            state.basalToken = token;
            manager.assignRequest(token);
            log(state, "挂载基底装备请求：" + base.getHoverName().getString() + "（无附魔、满耐久）");
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] failed to create base item request", exception);
            log(state, "创建基底装备请求失败");
        }
    }

    private static void startStep(State state, IRequestManager manager, IRequest<?> mainRequest) {
        if (state.nextIndex >= state.entries.size()) {
            finishMain(state, manager, mainRequest);
            return;
        }
        try {
            IRequester resolver = manager.getResolverForRequest(state.mainToken);
            if (resolver == null) {
                return;
            }
            EnchantEntry entry = state.entries.get(state.nextIndex);
            EnchantStepRequestable requestable = new EnchantStepRequestable(entry.id(), entry.level(), entry.displayName());
            IToken<?> token = manager.createRequest(resolver, requestable);
            IRequest<?> stepRequest = requestOrNull(manager, token);
            if (stepRequest == null) {
                return;
            }
            stepRequest.setParent(state.mainToken);
            mainRequest.addChild(token);
            StepState step = new StepState();
            step.token = token;
            step.entry = entry;
            state.step = step;
            log(state, "开始附魔步骤：1×附魔 " + entry.displayName());
            manager.assignRequest(token);
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] failed to create step request", exception);
            log(state, "创建附魔步骤请求失败");
        }
    }

    // ------------------------------------------------------------------
    // Step timeline, option detection and self-enchant selection
    // ------------------------------------------------------------------

    private static void refreshStep(State state, IRequestManager manager) {
        StepState step = state.step;
        if (step == null) {
            return;
        }
        IRequest<?> stepRequest = requestOrNull(manager, step.token);
        if (stepRequest == null || isFinished(stepRequest.getState())) {
            state.step = null;
            return;
        }
        try {
            IRequestResolver<?> assigned = manager.getResolverForRequest(step.token);
            if (!(assigned instanceof EnchanterRequestResolver)
                || !assigned.getLocation().getInDimensionLocation().equals(state.building.getPosition())) {
                // The step has been reassigned away (for example after switching back to random
                // production). Leave it alone; if it later returns to this resolver, onStepReady
                // resumes it with the same token.
                return;
            }
        } catch (RuntimeException ignored) {
            return;
        }
        if (step.phase == Phase.NOT_STARTED) {
            step.phase = Phase.WAIT_HIGH_BOOK;
            step.deadline = tickCounter + BOOK_WAIT_TICKS;
            step.highBook = createBookOption(state, step, manager,
                bookStack(state, step.entry.id(), step.entry.level()),
                1, "目标等级附魔书 " + step.entry.displayName());
            return;
        }

        Route committed = detectCommitted(state, step, manager);
        if (committed != Route.NONE) {
            Option chosen = optionFor(step, committed);
            if (step.route != committed || !step.routeFromCommit) {
                step.route = committed;
                step.routeFromCommit = true;
                step.progress = 0;
                log(state, "附魔书/古魔法书子请求已被满足或被接管，采用 " + routeName(state, step, committed)
                    + " 路线，并注销其它同级子请求");
                cancelOtherOptions(state, step, manager, chosen == null ? null : chosen.token);
            }
            return;
        }
        if (step.routeFromCommit) {
            return;
        }

        if (step.phase == Phase.WAIT_HIGH_BOOK && tickCounter >= step.deadline) {
            if (step.entry.level() > 1) {
                String lowName = lowBookName(state, step.entry.id(), step.entry.level() - 1);
                step.phase = Phase.WAIT_LOW_BOOK;
                step.deadline = tickCounter + BOOK_WAIT_TICKS;
                step.lowBook = createBookOption(state, step, manager,
                    bookStack(state, step.entry.id(), step.entry.level() - 1),
                    2, "低一级附魔书 " + lowName + " ×2");
                log(state, "等待目标等级附魔书超时（200 tick），追加 2×低一级附魔书请求");
            } else {
                step.phase = Phase.WAIT_MANUAL;
                log(state, "等待 I 级附魔书超时（200 tick），评估自行附魔");
            }
        }
        if (step.phase == Phase.WAIT_LOW_BOOK && tickCounter >= step.deadline) {
            step.phase = Phase.WAIT_MANUAL;
            log(state, "等待低一级附魔书超时（200 tick），评估自行附魔");
        }
        if (step.phase != Phase.WAIT_MANUAL || step.entry.treasure()) {
            return;
        }

        if (step.route == Route.MANA || step.route == Route.ANCIENT) {
            if (selfResourceAvailable(state, step, step.route)) {
                return;
            }
            step.route = Route.NONE;
            step.routeFromCommit = false;
            step.progress = 0;
        }
        if (step.route == Route.NONE) {
            Route self = chooseSelfResource(state, step);
            if (self != Route.NONE) {
                step.route = self;
                step.routeFromCommit = false;
                step.progress = 0;
                log(state, "开始自行附魔，本轮使用" + (self == Route.MANA ? "附魔师魔力" : "古魔法书")
                    + "；保留附魔书请求作为备用");
            } else if (step.ancientBook == null && !step.ancientRequested) {
                step.ancientRequested = true;
                step.ancientBook = createOption(state, step, manager, new ItemStack(ModItems.ancientTome, 1),
                    1, "古魔法书");
                log(state, "魔力与古魔法书均不足，追加古魔法书子请求（与附魔书请求同级）");
            }
        }
    }

    private static Option createBookOption(
        State state, StepState step, IRequestManager manager, ItemStack book, int count, String label
    ) {
        if (book.isEmpty()) {
            log(state, "无法构造附魔书物品：" + label);
            return null;
        }
        return createOption(state, step, manager, book, count, label);
    }

    private static Option createOption(
        State state, StepState step, IRequestManager manager, ItemStack stack, int count, String label
    ) {
        try {
            IRequester resolver = manager.getResolverForRequest(state.mainToken);
            IRequest<?> stepRequest = requestOrNull(manager, step.token);
            if (resolver == null || stepRequest == null) {
                return null;
            }
            IToken<?> token = manager.createRequest(resolver, new Stack(stack, count, count));
            IRequest<?> child = requestOrNull(manager, token);
            if (child == null) {
                return null;
            }
            child.setParent(step.token);
            stepRequest.addChild(token);
            manager.assignRequest(token);
            IToken<?> initialResolver = null;
            try {
                IRequestResolver<?> assigned = manager.getResolverForRequest(token);
                if (assigned != null) {
                    initialResolver = assigned.getId();
                }
            } catch (RuntimeException ignored) {
                // Assigned lazily; takeover detection will simply start from the next resolver.
            }
            log(state, "挂载子请求：" + label + " ×" + count);
            return new Option(token, initialResolver);
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] failed to create child request {}", label, exception);
            return null;
        }
    }

    private static Route detectCommitted(State state, StepState step, IRequestManager manager) {
        if (isCommitted(step.highBook, manager)) {
            return Route.HIGH_BOOK;
        }
        if (isCommitted(step.lowBook, manager)) {
            return Route.LOW_BOOK;
        }
        if (isCommitted(step.ancientBook, manager)) {
            return Route.ANCIENT;
        }
        return Route.NONE;
    }

    private static boolean isCommitted(Option option, IRequestManager manager) {
        if (option == null || option.token == null) {
            return false;
        }
        IRequest<?> child = requestOrNull(manager, option.token);
        if (child == null) {
            // Completed children are removed from the request identities after their Delivery.
            return true;
        }
        RequestState state = child.getState();
        if (state == RequestState.RESOLVED || state == RequestState.FOLLOWUP_IN_PROGRESS
            || state == RequestState.COMPLETED || state == RequestState.RECEIVED) {
            return true;
        }
        try {
            IRequestResolver<?> resolver = manager.getResolverForRequest(option.token);
            if (resolver == null) {
                return false;
            }
            boolean fallback = resolver instanceof IPlayerRequestResolver || resolver instanceof IRetryingRequestResolver;
            if (!fallback && option.initialResolver != null && !resolver.getId().equals(option.initialResolver)) {
                // Reassigned away from the resolver that first held it (e.g. Caravan took it over from
                // the player/retry fallback). This is a commitment, not just the native resolver holding it.
                return true;
            }
        } catch (RuntimeException ignored) {
            // Request is being assigned/reassigned right now; check again next tick.
        }
        return false;
    }

    private static Option optionFor(StepState step, Route route) {
        return switch (route) {
            case HIGH_BOOK -> step.highBook;
            case LOW_BOOK -> step.lowBook;
            case ANCIENT -> step.ancientBook;
            default -> null;
        };
    }

    private static String routeName(State state, StepState step, Route route) {
        return switch (route) {
            case HIGH_BOOK -> "目标等级附魔书（" + step.entry.displayName() + "）";
            case LOW_BOOK -> "2×低一级附魔书";
            case ANCIENT -> "古魔法书";
            case MANA -> "附魔师魔力";
            default -> "无";
        };
    }

    private static void cancelOtherOptions(State state, StepState step, IRequestManager manager, IToken<?> keep) {
        if (step.highBook != null && !Objects.equals(step.highBook.token, keep)) {
            cancelOption(manager, step.token, step.highBook.token);
            step.highBook = null;
        }
        if (step.lowBook != null && !Objects.equals(step.lowBook.token, keep)) {
            cancelOption(manager, step.token, step.lowBook.token);
            step.lowBook = null;
        }
        if (step.ancientBook != null && !Objects.equals(step.ancientBook.token, keep)) {
            cancelOption(manager, step.token, step.ancientBook.token);
            step.ancientBook = null;
        }
    }

    private static void cancelAllOptions(State state, StepState step, IRequestManager manager) {
        cancelOtherOptions(state, step, manager, null);
    }

    private static void cancelOption(IRequestManager manager, IToken<?> parentToken, IToken<?> optionToken) {
        if (optionToken == null) {
            return;
        }
        IRequest<?> parent = requestOrNull(manager, parentToken);
        if (parent != null) {
            parent.removeChild(optionToken);
        }
        IRequest<?> child = requestOrNull(manager, optionToken);
        if (child == null) {
            return;
        }
        child.setParent(null);
        RequestState state = child.getState();
        if (state == RequestState.CANCELLED || state == RequestState.COMPLETED
            || state == RequestState.RECEIVED || state == RequestState.FAILED
            || state == RequestState.OVERRULED) {
            return;
        }
        try {
            manager.updateRequestState(optionToken, RequestState.CANCELLED);
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("[coloniestrivia][enchant] failed to cancel child {}", optionToken, exception);
        }
    }

    private static void cancelBasalIfOpen(State state, IRequestManager manager) {
        if (state.basalToken == null) {
            return;
        }
        IRequest<?> main = requestOrNull(manager, state.mainToken);
        if (main == null || !main.getChildren().contains(state.basalToken)) {
            state.basalToken = null;
            return;
        }
        IRequest<?> basal = requestOrNull(manager, state.basalToken);
        main.removeChild(state.basalToken);
        if (basal != null) {
            basal.setParent(null);
            RequestState basalState = basal.getState();
            if (basalState != RequestState.CANCELLED && basalState != RequestState.COMPLETED
                && basalState != RequestState.RECEIVED && basalState != RequestState.FAILED
                && basalState != RequestState.OVERRULED) {
                try {
                    manager.updateRequestState(state.basalToken, RequestState.CANCELLED);
                } catch (RuntimeException ignored) {
                }
            }
        }
        state.basalToken = null;
        log(state, "小屋中已有空白基底装备，注销剩余基底装备请求");
    }

    private static Route chooseSelfResource(State state, StepState step) {
        int mana = currentMana(state);
        boolean manaOk = mana >= step.entry.level();
        boolean ancientOk = countMatching(state, EnchanterWorkService::isAncientTome) >= 1;
        boolean manaFirst = EnchanterSettings.prefersMana(state.building);
        if (manaFirst) {
            if (manaOk) {
                return Route.MANA;
            }
            return ancientOk ? Route.ANCIENT : Route.NONE;
        }
        if (ancientOk) {
            return Route.ANCIENT;
        }
        return manaOk ? Route.MANA : Route.NONE;
    }

    private static boolean selfResourceAvailable(State state, StepState step, Route route) {
        if (route == Route.MANA) {
            return currentMana(state) >= step.entry.level();
        }
        if (route == Route.ANCIENT) {
            return countMatching(state, EnchanterWorkService::isAncientTome) >= 1;
        }
        return false;
    }

    private static boolean materialsReady(State state, StepState step) {
        if (step.route == Route.NONE) {
            return false;
        }
        if (!hasWorkingItem(state)) {
            return false;
        }
        return switch (step.route) {
            case HIGH_BOOK -> countMatching(state,
                stack -> isEnchantedBook(stack, state, step.entry.id(), step.entry.level())) >= 1;
            case LOW_BOOK -> step.entry.level() > 1 && countMatching(state,
                stack -> isEnchantedBook(stack, state, step.entry.id(), step.entry.level() - 1)) >= 2;
            case ANCIENT -> countMatching(state, EnchanterWorkService::isAncientTome) >= 1;
            case MANA -> currentMana(state) >= step.entry.level();
            default -> false;
        };
    }

    private static boolean hasWorkingItem(State state) {
        if (!state.heldItem.isEmpty()) {
            return true;
        }
        return countMatching(state, stack -> matchesApplied(state, stack)) >= 1;
    }

    /**
     * Matches the working base item by item, full durability and the exact set of enchantments
     * applied so far. Unrelated components (custom name, dye, ...) are deliberately preserved
     * and ignored here, so a requested base item delivered by a warehouse with extra components
     * is still usable.
     */
    private static boolean matchesApplied(State state, ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != state.target.getItem() || stack.getDamageValue() != 0) {
            return false;
        }
        if (!(state.colony.getWorld() instanceof ServerLevel level)) {
            return false;
        }
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        if (enchantments.size() != state.applied.size()) {
            return false;
        }
        for (Map.Entry<ResourceLocation, Integer> entry : state.applied.entrySet()) {
            Holder<Enchantment> holder = holder(level, entry.getKey());
            if (holder == null || enchantments.getLevel(holder) != entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesTarget(State state, ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != state.target.getItem() || stack.getDamageValue() != 0) {
            return false;
        }
        if (!(state.colony.getWorld() instanceof ServerLevel level)) {
            return false;
        }
        ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        ItemEnchantments desired = EnchantmentHelper.getEnchantmentsForCrafting(state.target);
        if (current.size() != desired.size()) {
            return false;
        }
        for (var entry : desired.entrySet()) {
            if (current.getLevel(entry.getKey()) != entry.getIntValue()) {
                return false;
            }
        }
        return true;
    }

    private static boolean isEnchantedBook(ItemStack stack, State state, ResourceLocation id, int level) {
        if (stack.isEmpty() || stack.getItem() != Items.ENCHANTED_BOOK) {
            return false;
        }
        Holder<Enchantment> holder = holder((ServerLevel) state.colony.getWorld(), id);
        if (holder == null) {
            return false;
        }
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        return enchantments.size() == 1 && enchantments.getLevel(holder) == level;
    }

    private static boolean isAncientTome(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == ModItems.ancientTome;
    }

    // ------------------------------------------------------------------
    // Worker progress and completion
    // ------------------------------------------------------------------

    /** True while this building has an active custom enchanted-item request being processed. */
    public static boolean hasActiveWork(BuildingEnchanter building) {
        return building != null && building.getColony() != null && STATES.containsKey(key(building));
    }

    /** True when this exact step request is the currently tracked step of the building. */
    public static boolean isOwnedStep(BuildingEnchanter building, IToken<?> stepToken) {
        if (building == null || building.getColony() == null || stepToken == null) {
            return false;
        }
        State state = STATES.get(key(building));
        return state != null && state.step != null && state.step.token.equals(stepToken);
    }

    /** True when the enchanter has an executable step (base item plus the chosen resource). */
    public static boolean canWork(BuildingEnchanter building) {
        if (building == null || building.getColony() == null) {
            return false;
        }
        State state = STATES.get(key(building));
        if (state == null || state.step == null) {
            return false;
        }
        StepState step = state.step;
        if (step.route == Route.NONE) {
            IRequestManager manager = state.colony.getRequestManager();
            if (manager != null) {
                refreshStep(state, manager);
            }
        }
        return step.route != Route.NONE && materialsReady(state, step);
    }

    public static IAIState workerTick(BuildingEnchanter building, AbstractEntityCitizen worker) {
        if (building == null || worker == null || building.getColony() == null) {
            return AIWorkerState.IDLE;
        }
        State state = STATES.get(key(building));
        if (state == null || state.step == null) {
            return AIWorkerState.IDLE;
        }
        IRequestManager manager = state.colony.getRequestManager();
        if (manager == null) {
            return AIWorkerState.IDLE;
        }
        StepState step = state.step;
        if (step.route == Route.NONE) {
            refreshStep(state, manager);
        }
        if (step.route == Route.NONE) {
            return AIWorkerState.IDLE;
        }
        if (!materialsReady(state, step)) {
            step.progress = 0;
            return AIWorkerState.IDLE;
        }
        if (state.nextIndex == 0) {
            cancelBasalIfOpen(state, manager);
        }
        int required = Math.max(1, MAX_PROGRESS_TICKS / Math.max(1, building.getBuildingLevel()));
        if (step.progress++ < required) {
            emitEnchantEffects(worker, step.progress);
            return AIWorkerState.ENCHANT;
        }
        step.progress = 0;
        completeStep(state, manager, building, worker);
        return AIWorkerState.IDLE;
    }

    private static void emitEnchantEffects(AbstractEntityCitizen worker, int progress) {
        var pos = worker.position();
        new CircleParticleEffectMessage(pos.add(0.0, 2.0, 0.0), net.minecraft.core.particles.ParticleTypes.ENCHANT, progress)
            .sendToTrackingEntity(worker);
        new CircleParticleEffectMessage(pos.add(0.0, 1.5, 0.0), net.minecraft.core.particles.ParticleTypes.ENCHANT, progress)
            .sendToTrackingEntity(worker);
        new CircleParticleEffectMessage(pos.add(0.0, 1.0, 0.0), net.minecraft.core.particles.ParticleTypes.ENCHANT, progress)
            .sendToTrackingEntity(worker);
        worker.queueSound(SoundEvents.ENCHANTMENT_TABLE_USE, worker.blockPosition().above(), 20, 0, 0.5F, worker.getRandom().nextFloat());
        if (worker.getRandom().nextBoolean()) {
            worker.swing(InteractionHand.MAIN_HAND);
        } else {
            worker.swing(InteractionHand.OFF_HAND);
        }
    }

    private static boolean completeStep(State state, IRequestManager manager, BuildingEnchanter building, AbstractEntityCitizen worker) {
        StepState step = state.step;
        if (step == null || step.route == Route.NONE || !(state.colony.getWorld() instanceof ServerLevel level)) {
            return false;
        }
        EnchantEntry entry = step.entry;
        Holder<Enchantment> holder = holder(level, entry.id());
        if (holder == null || !materialsReady(state, step)) {
            step.progress = 0;
            return false;
        }
        ItemStack working = extractWorkingItem(state);
        if (working.isEmpty()) {
            step.progress = 0;
            return false;
        }
        Route route = step.route;
        if (!consumeResource(state, step, route, building)) {
            returnWorkingItem(state, working);
            step.progress = 0;
            log(state, "附魔资源在完成前变得不足，已中止本次进度并等待重试");
            return false;
        }
        EnchantmentHelper.updateEnchantments(working, mutable -> mutable.set(holder, entry.level()));
        state.applied.put(entry.id(), entry.level());
        returnWorkingItem(state, working);

        IToken<?> stepToken = step.token;
        cancelAllOptions(state, step, manager);
        state.step = null;
        state.nextIndex++;
        log(state, "完成附魔：" + entry.displayName() + "（来源：" + routeName(state, step, route) + "）");
        IRequest<?> stepRequest = requestOrNull(manager, stepToken);
        if (stepRequest != null && stepRequest.getState() == RequestState.IN_PROGRESS) {
            try {
                manager.updateRequestState(stepToken, RequestState.RESOLVED);
            } catch (RuntimeException exception) {
                ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] failed to resolve finished step", exception);
            }
        }
        return true;
    }

    private static boolean consumeResource(State state, StepState step, Route route, BuildingEnchanter building) {
        int level = step.entry.level();
        switch (route) {
            case MANA -> {
                ICitizenData citizen = firstCitizen(state);
                if (citizen == null || citizen.getCitizenSkillHandler().getLevel(Skill.Mana) < level) {
                    return false;
                }
                citizen.getCitizenSkillHandler().incrementLevel(Skill.Mana, -level);
                citizen.markDirty(80);
                log(state, "消耗附魔师魔力 " + level + " 级，剩余 "
                    + citizen.getCitizenSkillHandler().getLevel(Skill.Mana));
                return true;
            }
            case ANCIENT -> {
                ItemStack taken = extractMatching(state, EnchanterWorkService::isAncientTome, 1);
                if (taken.isEmpty()) {
                    return false;
                }
                log(state, "消耗古魔法书 ×1");
                return true;
            }
            case HIGH_BOOK -> {
                ItemStack taken = extractMatching(state,
                    stack -> isEnchantedBook(stack, state, step.entry.id(), step.entry.level()), 1);
                if (taken.isEmpty()) {
                    return false;
                }
                log(state, "消耗目标等级附魔书 ×1：" + step.entry.displayName());
                return true;
            }
            case LOW_BOOK -> {
                if (step.entry.level() <= 1) {
                    return false;
                }
                ItemStack taken = extractMatching(state,
                    stack -> isEnchantedBook(stack, state, step.entry.id(), step.entry.level() - 1), 2);
                if (taken.isEmpty()) {
                    return false;
                }
                log(state, "直接消耗低一级附魔书 ×2（跳过合并步骤）");
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static ItemStack extractWorkingItem(State state) {
        if (!state.heldItem.isEmpty()) {
            ItemStack working = state.heldItem.copy();
            state.heldItem = ItemStack.EMPTY;
            return working;
        }
        for (IItemHandler handler : state.building.getHandlers()) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty() && matchesApplied(state, stack)) {
                    ItemStack extracted = handler.extractItem(slot, 1, false);
                    if (!extracted.isEmpty()) {
                        return extracted;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static void returnWorkingItem(State state, ItemStack stack) {
        ItemStack remainder = insertIntoBuilding(state, stack);
        if (!remainder.isEmpty()) {
            state.heldItem = remainder;
            log(state, "小屋库存无法放回附魔装备，暂存于附魔师工作区");
        }
    }

    private static ItemStack insertIntoBuilding(State state, ItemStack stack) {
        ItemStack remainder = stack.copy();
        for (IItemHandler handler : state.building.getHandlers()) {
            for (int slot = 0; slot < handler.getSlots() && !remainder.isEmpty(); slot++) {
                remainder = handler.insertItem(slot, remainder, false);
            }
            if (remainder.isEmpty()) {
                break;
            }
        }
        return remainder;
    }

    private static ItemStack extractMatching(State state, Predicate<ItemStack> predicate, int count) {
        if (count <= 0 || countMatching(state, predicate) < count) {
            return ItemStack.EMPTY;
        }
        int remaining = count;
        ItemStack result = ItemStack.EMPTY;
        for (IItemHandler handler : state.building.getHandlers()) {
            for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (stack.isEmpty() || !predicate.test(stack)) {
                    continue;
                }
                int take = Math.min(remaining, stack.getCount());
                ItemStack extracted = handler.extractItem(slot, take, false);
                if (extracted.isEmpty()) {
                    continue;
                }
                if (result.isEmpty()) {
                    result = extracted.copy();
                } else {
                    result.grow(extracted.getCount());
                }
                remaining -= extracted.getCount();
            }
            if (remaining <= 0) {
                break;
            }
        }
        if (remaining > 0) {
            insertIntoBuilding(state, result);
            return ItemStack.EMPTY;
        }
        return result;
    }

    private static int countMatching(State state, Predicate<ItemStack> predicate) {
        int total = 0;
        for (IItemHandler handler : state.building.getHandlers()) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty() && predicate.test(stack)) {
                    total += stack.getCount();
                }
            }
        }
        return total;
    }

    private static void finishMain(State state, IRequestManager manager, IRequest<?> mainRequest) {
        if (state.nextIndex < state.entries.size()) {
            startStep(state, manager, mainRequest);
            return;
        }
        ItemStack result;
        if (!state.heldItem.isEmpty()) {
            result = state.heldItem.copyWithCount(1);
            state.heldItem = ItemStack.EMPTY;
        } else {
            result = extractFinalItem(state);
        }
        if (result.isEmpty()) {
            return;
        }
        cancelMainChildren(state, manager, mainRequest);
        if (!(mainRequest.getRequest() instanceof EnchantItemRequestable requestable)) {
            return;
        }
        requestable.setResult(result.copyWithCount(1));
        STATES.remove(state.key);
        log(state, "主请求完成，交付附魔装备：" + result.getHoverName().getString());
        try {
            manager.updateRequestState(state.mainToken, RequestState.RESOLVED);
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] failed to resolve main request", exception);
        }
    }

    private static ItemStack extractFinalItem(State state) {
        for (IItemHandler handler : state.building.getHandlers()) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack stack = handler.getStackInSlot(slot);
                if (!stack.isEmpty() && matchesTarget(state, stack)) {
                    ItemStack extracted = handler.extractItem(slot, 1, false);
                    if (!extracted.isEmpty()) {
                        return extracted;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static void cancelMainChildren(State state, IRequestManager manager, IRequest<?> mainRequest) {
        for (IToken<?> token : new ArrayList<>(mainRequest.getChildren())) {
            mainRequest.removeChild(token);
            IRequest<?> child = requestOrNull(manager, token);
            if (child == null) {
                continue;
            }
            child.setParent(null);
            RequestState childState = child.getState();
            if (childState == RequestState.CANCELLED || childState == RequestState.COMPLETED
                || childState == RequestState.RECEIVED || childState == RequestState.FAILED
                || childState == RequestState.OVERRULED) {
                continue;
            }
            try {
                manager.updateRequestState(token, RequestState.CANCELLED);
            } catch (RuntimeException ignored) {
            }
        }
        state.basalToken = null;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static ICitizenData firstCitizen(State state) {
        for (ICitizenData citizen : state.building.getAllAssignedCitizen()) {
            if (citizen != null) {
                return citizen;
            }
        }
        return null;
    }

    private static int currentMana(State state) {
        ICitizenData citizen = firstCitizen(state);
        return citizen == null ? 0 : citizen.getCitizenSkillHandler().getLevel(Skill.Mana);
    }

    private static Holder<Enchantment> holder(ServerLevel level, ResourceLocation id) {
        try {
            var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            return registry.getHolder(ResourceKey.create(Registries.ENCHANTMENT, id)).map(h -> (Holder<Enchantment>) h).orElse(null);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static ItemStack bookStack(State state, ResourceLocation id, int level) {
        if (!(state.colony.getWorld() instanceof ServerLevel serverLevel)) {
            return ItemStack.EMPTY;
        }
        Holder<Enchantment> holder = holder(serverLevel, id);
        if (holder == null) {
            return ItemStack.EMPTY;
        }
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        EnchantmentHelper.updateEnchantments(book, mutable -> mutable.set(holder, level));
        return book;
    }

    private static String lowBookName(State state, ResourceLocation id, int level) {
        if (state.colony.getWorld() instanceof ServerLevel serverLevel) {
            Holder<Enchantment> holder = holder(serverLevel, id);
            if (holder != null) {
                return Enchantment.getFullname(holder, level).getString();
            }
        }
        return id + " " + level;
    }

    private static IRequest<?> requestOrNull(IRequestManager manager, IToken<?> token) {
        if (manager == null || token == null) {
            return null;
        }
        try {
            return manager.getRequestForToken(token);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static boolean isFinished(RequestState state) {
        return state == RequestState.CANCELLED || state == RequestState.FAILED
            || state == RequestState.OVERRULED || state == RequestState.COMPLETED
            || state == RequestState.RECEIVED;
    }

    // ------------------------------------------------------------------
    // Public entry point: mailbox request creation
    // ------------------------------------------------------------------

    /**
     * Validates the client-provided target item and creates the custom enchanted-item request on
     * the mailbox building. The server rebuilds the clean base stack and re-checks every
     * enchantment, level, compatibility and applicability; nothing from the client is trusted.
     */
    public static boolean createMainRequest(ServerPlayer player, IColony colony, PostBox postBox, ItemStack rawTarget) {
        if (player == null || colony == null || postBox == null || !(colony.getWorld() instanceof ServerLevel level)) {
            return false;
        }
        if (postBox.getColony() != colony) {
            return false;
        }
        if (!colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            notifyPlayer(player, "没有权限在这座信箱发出附魔请求");
            return false;
        }
        ItemStack clean = validateAndCleanTarget(level, rawTarget);
        if (clean.isEmpty()) {
            notifyPlayer(player, "附魔请求无效：请选择可附魔的装备，并至少选择一项互不冲突的附魔");
            return false;
        }
        boolean hasRequestEnchanter = false;
        for (IBuilding colonyBuilding : colony.getServerBuildingManager().getBuildings().values()) {
            if (colonyBuilding instanceof BuildingEnchanter enchanter
                && EnchanterSettings.isRequestMode(enchanter)) {
                hasRequestEnchanter = true;
                break;
            }
        }
        if (!hasRequestEnchanter) {
            notifyPlayer(player, "殖民地中没有设置为“请求生产”的附魔师");
            return false;
        }
        try {
            EnchantItemRequestable requestable = new EnchantItemRequestable(clean);
            postBox.createRequest(requestable, false);
            int count = EnchantmentHelper.getEnchantmentsForCrafting(clean).size();
            notifyPlayer(player, "已发送附魔请求：" + clean.getHoverName().getString() + "（" + count + " 项附魔）");
            return true;
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.error("[coloniestrivia][enchant] failed to create main request", exception);
            notifyPlayer(player, "附魔请求创建失败，请查看日志");
            return false;
        }
    }

    /** Returns a clean base stack carrying only validated enchantments, or EMPTY when invalid. */
    public static ItemStack validateAndCleanTarget(ServerLevel level, ItemStack raw) {
        if (raw == null || raw.isEmpty() || !raw.isDamageableItem() || raw.getDamageValue() != 0) {
            return ItemStack.EMPTY;
        }
        ItemStack base = new ItemStack(raw.getItem());
        if (!EnchanterItemCategories.isSupported(base)) {
            return ItemStack.EMPTY;
        }
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(raw);
        if (enchantments.isEmpty()) {
            return ItemStack.EMPTY;
        }
        List<Holder<Enchantment>> chosen = new ArrayList<>();
        for (var entry : enchantments.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            int enchantLevel = entry.getIntValue();
            if (enchantLevel < 1 || enchantLevel > holder.value().getMaxLevel()
                || !holder.value().canEnchant(base)) {
                return ItemStack.EMPTY;
            }
            for (Holder<Enchantment> previous : chosen) {
                if (!Enchantment.areCompatible(previous, holder)) {
                    return ItemStack.EMPTY;
                }
            }
            chosen.add(holder);
        }
        ItemStack clean = new ItemStack(raw.getItem());
        EnchantmentHelper.updateEnchantments(clean, mutable -> {
            for (var entry : enchantments.entrySet()) {
                mutable.set(entry.getKey(), entry.getIntValue());
            }
        });
        return clean;
    }

    // ------------------------------------------------------------------
    // Probes and chat hints
    // ------------------------------------------------------------------

    private static void log(State state, String message) {
        String position = state.key.pos().getX() + "," + state.key.pos().getY() + "," + state.key.pos().getZ();
        ColoniesTrivia.LOGGER.info("[coloniestrivia][enchant] [{}] {}", position, message);
        if (state.colony.getWorld() instanceof ServerLevel level) {
            notifyColony(level, message);
        }
    }

    private static void notifyColony(ServerLevel level, String message) {
        Component component = Component.literal("[附魔] " + message);
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(component);
        }
    }

    public static void notifyPlayer(ServerPlayer player, String message) {
        ColoniesTrivia.LOGGER.info("[coloniestrivia][enchant] {}", message);
        if (player != null) {
            player.sendSystemMessage(Component.literal("[附魔] " + message));
        }
    }
}
