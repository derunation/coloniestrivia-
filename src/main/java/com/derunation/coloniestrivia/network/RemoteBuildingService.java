package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.structurize.api.RotationMirror;
import com.ldtteam.structurize.blueprints.v1.Blueprint;
import com.ldtteam.structurize.placement.AbstractBlueprintIterator;
import com.ldtteam.structurize.placement.BlockPlacementResult;
import com.ldtteam.structurize.placement.StructurePhasePlacementResult;
import com.ldtteam.structurize.placement.StructurePlacer;
import com.ldtteam.structurize.placement.structure.IStructureHandler;
import com.ldtteam.structurize.storage.StructurePacks;
import com.ldtteam.structurize.util.BlueprintPositionInfo;
import com.minecolonies.api.blocks.AbstractBlockHut;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.crafting.ItemStorage;
import com.minecolonies.api.entity.ai.workers.util.IBuilderUndestroyable;
import com.minecolonies.api.tileentities.AbstractTileEntityRack;
import com.minecolonies.api.util.IItemHandlerCapProvider;
import com.minecolonies.api.util.LoadOnlyStructureHandler;
import com.minecolonies.core.tileentities.TileEntityRack;
import com.minecolonies.core.tileentities.TileEntityDecorationController;
import com.minecolonies.core.tileentities.TileEntityPlantationField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriPredicate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Server-thread data collection for far-away buildings. Nothing is kept loaded or cached: work is
 * done only when the player opens the corresponding window.
 */
public final class RemoteBuildingService {
    private RemoteBuildingService() {
    }

    public static RemoteBuildingResponseMessage collectInventory(ServerLevel world, IBuilding building, int requestId) {
        Set<BlockPos> containers = new HashSet<>(building.getContainers());
        containers.add(building.getID());
        Map<ItemStorage, Integer> stored = new HashMap<>();
        for (BlockPos pos : containers) {
            ensureChunk(world, pos);
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof TileEntityRack rack) {
                for (Map.Entry<ItemStorage, Integer> entry : rack.getAllContent().entrySet()) {
                    stored.merge(entry.getKey(), entry.getValue(), Integer::sum);
                }
            }
        }
        List<ItemStack> stacks = new ArrayList<>(stored.size());
        int[] counts = new int[stored.size()];
        int index = 0;
        for (Map.Entry<ItemStorage, Integer> entry : stored.entrySet()) {
            ItemStack stack = entry.getKey().getItemStack().copy();
            stack.setCount(1);
            stacks.add(stack);
            counts[index++] = entry.getValue();
        }
        return new RemoteBuildingResponseMessage(requestId, building.getID(), false, true, stacks, counts);
    }

    public static void sendPreview(
        ServerPlayer player, IBuilding building, int requestId, String style, int targetLevel
    ) {
        ServerLevel world = player.serverLevel();
        String path = building.getBlueprintPath();
        if (path == null || path.isEmpty()) {
            sendEmpty(player, building, requestId, true);
            return;
        }
        String stripped = path.replace(".blueprint", "");
        if (stripped.isEmpty()) {
            sendEmpty(player, building, requestId, true);
            return;
        }
        String name = stripped.substring(0, stripped.length() - 1) + targetLevel + ".blueprint";
        try {
            CompletableFuture<Blueprint> future = StructurePacks.getBlueprintFuture(style, name, world.registryAccess());
            future.whenCompleteAsync((blueprint, error) -> {
                if (player.isRemoved()) {
                    return;
                }
                if (error != null || blueprint == null) {
                    ColoniesTrivia.LOGGER.warn("Could not load blueprint {} for remote preview", name, error);
                    sendEmpty(player, building, requestId, false);
                    return;
                }
                try {
                    List<ItemStack> stacks = new ArrayList<>();
                    List<Integer> counts = new ArrayList<>();
                    computePreview(world, building, blueprint, stacks, counts);
                    int[] countArray = counts.stream().mapToInt(Integer::intValue).toArray();
                    new RemoteBuildingResponseMessage(
                        requestId, building.getID(), true, true, stacks, countArray
                    ).sendToPlayer(player);
                } catch (Throwable throwable) {
                    ColoniesTrivia.LOGGER.warn("Could not compute remote preview for building {}", building.getID(), throwable);
                    sendEmpty(player, building, requestId, false);
                }
            }, world.getServer());
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn("Could not start remote preview for building {}", building.getID(), throwable);
            sendEmpty(player, building, requestId, false);
        }
    }

    private static void sendEmpty(ServerPlayer player, IBuilding building, int requestId, boolean ok) {
        new RemoteBuildingResponseMessage(requestId, building.getID(), true, ok, List.of(), new int[0]).sendToPlayer(player);
    }

    private static void computePreview(
        ServerLevel world, IBuilding building, Blueprint blueprint,
        List<ItemStack> stacks, List<Integer> counts
    ) {
        BlockPos center = building.getID();
        ensureChunk(world, center);
        blueprint.setRotationMirror(building.getRotationMirror(), world);

        // The blueprint may extend into chunks outside the player's view. Load only the footprint
        // of this one building while its preview is being computed.
        int extentX = 0;
        int extentZ = 0;
        for (BlockPos offset : blueprint.getBlockInfoAsMap().keySet()) {
            extentX = Math.max(extentX, Math.abs(offset.getX()));
            extentZ = Math.max(extentZ, Math.abs(offset.getZ()));
        }
        int minChunkX = (center.getX() - extentX) >> 4;
        int maxChunkX = (center.getX() + extentX) >> 4;
        int minChunkZ = (center.getZ() - extentZ) >> 4;
        int maxChunkZ = (center.getZ() + extentZ) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!world.hasChunk(chunkX, chunkZ)) {
                    world.getChunk(chunkX, chunkZ);
                }
            }
        }

        TriPredicate<BlueprintPositionInfo, BlockPos, IStructureHandler> dontTouch = (info, worldPos, handler) -> {
            BlockState worldState = handler.getWorld().getBlockState(worldPos);
            return worldState.getBlock() instanceof IBuilderUndestroyable
                || worldState.getBlock() == Blocks.BEDROCK
                || info.getBlockInfo().getState().getBlock() instanceof AbstractBlockHut
                    && handler.getCenterPos().equals(worldPos);
        };

        LoadOnlyStructureHandler handler = new LoadOnlyStructureHandler(world, center, blueprint, RotationMirror.NONE);
        StructurePlacer placer = new StructurePlacer(handler);
        Map<String, ItemStorage> resources = new HashMap<>();
        BlockPos progressPos = AbstractBlueprintIterator.NULL_POS;
        StructurePhasePlacementResult result;
        do {
            result = placer.executeStructureStep(
                world, null, progressPos, StructurePlacer.Operation.GET_RES_REQUIREMENTS,
                () -> placer.getIterator().increment(dontTouch.and((info, pos, h) -> false)), true
            );
            if (result == null) {
                break;
            }
            progressPos = result.getIteratorPos();
            for (ItemStack stack : result.getBlockResult().getRequiredItems()) {
                addResource(resources, stack, stack.getCount());
            }
        } while (result.getBlockResult().getResult() != BlockPlacementResult.Result.FINISHED);

        for (ItemStorage resource : resources.values()) {
            ItemStack stack = resource.getItemStack().copy();
            stack.setCount(1);
            stacks.add(stack);
            counts.add(resource.getAmount());
        }
    }

    /**
     * Server-side resource scan for WindowBuildDecoration. Mirrors WindowBuildDecoration's client
     * LoadOnlyStructureHandler/StructurePlacer pass (no building DONT_TOUCH predicate), but reads
     * the server world and the server-side blueprint so far-away chunks/entities are present.
     */
    public static void sendDecorationPreview(
        ServerPlayer player, int requestId, BlockPos center, String packName, String path, int rotationOrdinal
    ) {
        ServerLevel world = player.serverLevel();
        try {
            RotationMirror[] mirrors = RotationMirror.values();
            RotationMirror rotation = mirrors[Math.max(0, Math.min(mirrors.length - 1, rotationOrdinal))];
            CompletableFuture<Blueprint> future = StructurePacks.getBlueprintFuture(packName, path, world.registryAccess());
            future.whenCompleteAsync((blueprint, error) -> {
                if (player.isRemoved()) {
                    return;
                }
                if (error != null || blueprint == null) {
                    ColoniesTrivia.LOGGER.warn("Could not load blueprint {}:{} for remote decoration preview", packName, path, error);
                    new RemoteBuildingResponseMessage(requestId, center, true, false, List.of(), new int[0]).sendToPlayer(player);
                    return;
                }
                try {
                    List<ItemStack> stacks = new ArrayList<>();
                    List<Integer> counts = new ArrayList<>();
                    computeDecorationPreview(world, center, rotation, blueprint, stacks, counts);
                    int[] countArray = counts.stream().mapToInt(Integer::intValue).toArray();
                    new RemoteBuildingResponseMessage(requestId, center, true, true, stacks, countArray).sendToPlayer(player);
                } catch (Throwable throwable) {
                    ColoniesTrivia.LOGGER.warn("Could not compute remote decoration preview at {}", center, throwable);
                    new RemoteBuildingResponseMessage(requestId, center, true, false, List.of(), new int[0]).sendToPlayer(player);
                }
            }, world.getServer());
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn("Could not start remote decoration preview at {}", center, throwable);
            new RemoteBuildingResponseMessage(requestId, center, true, false, List.of(), new int[0]).sendToPlayer(player);
        }
    }

    private static void computeDecorationPreview(
        ServerLevel world, BlockPos center, RotationMirror rotation, Blueprint blueprint,
        List<ItemStack> stacks, List<Integer> counts
    ) {
        ensureChunk(world, center);
        blueprint.setRotationMirror(rotation, world);
        int extentX = 0;
        int extentZ = 0;
        for (BlockPos offset : blueprint.getBlockInfoAsMap().keySet()) {
            extentX = Math.max(extentX, Math.abs(offset.getX()));
            extentZ = Math.max(extentZ, Math.abs(offset.getZ()));
        }
        int minChunkX = (center.getX() - extentX) >> 4;
        int maxChunkX = (center.getX() + extentX) >> 4;
        int minChunkZ = (center.getZ() - extentZ) >> 4;
        int maxChunkZ = (center.getZ() + extentZ) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!world.hasChunk(chunkX, chunkZ)) {
                    world.getChunk(chunkX, chunkZ);
                }
            }
        }

        LoadOnlyStructureHandler handler = new LoadOnlyStructureHandler(world, center, blueprint, RotationMirror.NONE);
        StructurePlacer placer = new StructurePlacer(handler);
        Map<String, ItemStorage> resources = new HashMap<>();
        BlockPos progressPos = AbstractBlueprintIterator.NULL_POS;
        StructurePhasePlacementResult result;
        do {
            result = placer.executeStructureStep(
                world, null, progressPos, StructurePlacer.Operation.GET_RES_REQUIREMENTS,
                () -> placer.getIterator().increment(), true
            );
            if (result == null) {
                break;
            }
            progressPos = result.getIteratorPos();
            for (ItemStack stack : result.getBlockResult().getRequiredItems()) {
                addResource(resources, stack, stack.getCount());
            }
        } while (result.getBlockResult().getResult() != BlockPlacementResult.Result.FINISHED);

        for (ItemStorage resource : resources.values()) {
            ItemStack stack = resource.getItemStack().copy();
            stack.setCount(1);
            stacks.add(stack);
            counts.add(resource.getAmount());
        }
    }

    /**
     * Batch repair check for the planner's 维修 page.
     *
     * <p>This intentionally mirrors MineColonies Tweaks' town-hall "Repair buildings" scan:
     * load the building's current-level blueprint, rotate it, run a plain
     * {@code GET_RES_REQUIREMENTS} pass with an always-false iterator predicate (no DONT_TOUCH
     * exclusions) against the server world, and report the building only when at least one
     * required item is returned. The vanilla client repair screen and the Tweaks window remain
     * the source of the blueprint path/level and rotation.</p>
     */
    public static void sendRepairStatus(ServerPlayer player, int requestId, List<BlockPos> positions) {
        ServerLevel world = player.serverLevel();
        List<RepairTarget> targets = new ArrayList<>();
        for (BlockPos pos : positions) {
            try {
                var colony = com.minecolonies.api.colony.IColonyManager.getInstance().getColonyByPosFromWorld(world, pos);
                if (colony == null || !colony.getPermissions().hasPermission(player, com.minecolonies.api.colony.permissions.Action.ACCESS_HUTS)) {
                    continue;
                }
                IBuilding building = colony.getServerBuildingManager().getBuilding(pos);
                if (building != null) {
                    if (building.getBuildingLevel() <= 0) {
                        continue;
                    }
                    String path = building.getBlueprintPath();
                    if (path == null || path.isEmpty()) {
                        continue;
                    }
                    String stripped = path.replace(".blueprint", "");
                    if (stripped.isEmpty()) {
                        continue;
                    }
                    String name = stripped.substring(0, stripped.length() - 1) + building.getBuildingLevel() + ".blueprint";
                    String style = building.getStructurePack();
                    if (style == null || style.isEmpty()) {
                        continue;
                    }
                    targets.add(new RepairTarget(pos.immutable(), style, name, building.getRotationMirror(), false));
                    continue;
                }
                // Plantation fields and decorations do not have an IBuilding server entry; compare
                // their current blueprint from the block entity instead.
                ensureChunk(world, pos);
                var blockEntity = world.getBlockEntity(pos);
                if (blockEntity instanceof TileEntityPlantationField field) {
                    String pack = field.getPackName();
                    String path = field.getBlueprintPath();
                    if (pack != null && !pack.isEmpty() && path != null && !path.isEmpty()) {
                        targets.add(new RepairTarget(pos.immutable(), pack, path,
                            field.getRotationMirror() == null ? RotationMirror.NONE : field.getRotationMirror(), true));
                    }
                } else if (blockEntity instanceof TileEntityDecorationController decoration) {
                    String pack = decoration.getPackName();
                    String path = decoration.getBlueprintPath();
                    if (pack != null && !pack.isEmpty() && path != null && !path.isEmpty()) {
                        targets.add(new RepairTarget(pos.immutable(), pack, path,
                            decoration.getRotationMirror() == null ? RotationMirror.NONE : decoration.getRotationMirror(), false));
                    }
                }
            } catch (Throwable throwable) {
                ColoniesTrivia.LOGGER.warn("Could not prepare repair check for building at {}", pos, throwable);
            }
        }
        if (targets.isEmpty()) {
            new RemoteRepairStatusResponseMessage(requestId, List.of()).sendToPlayer(player);
            return;
        }

        List<BlockPos> needingRepair = java.util.Collections.synchronizedList(new ArrayList<>());
        List<RemoteRepairStatusResponseMessage.PlantationFieldInfo> fieldInfos =
            java.util.Collections.synchronizedList(new ArrayList<>());
        AtomicInteger remaining = new AtomicInteger(targets.size());
        for (RepairTarget target : targets) {
            try {
                CompletableFuture<Blueprint> future = StructurePacks.getBlueprintFuture(
                    target.style(), target.name(), world.registryAccess()
                );
                future.whenCompleteAsync((blueprint, error) -> {
                    try {
                        if (error == null && blueprint != null
                            && computeRepairNeeded(world, target.pos(), target.rotation(), blueprint)) {
                            needingRepair.add(target.pos());
                            if (target.plantationField()) {
                                fieldInfos.add(new RemoteRepairStatusResponseMessage.PlantationFieldInfo(
                                    target.pos(), target.style(), target.name(), target.rotation().ordinal()
                                ));
                            }
                        }
                    } catch (Throwable throwable) {
                        ColoniesTrivia.LOGGER.warn("Could not compare repair blueprint for building at {}", target.pos(), throwable);
                    } finally {
                        if (remaining.decrementAndGet() == 0 && !player.isRemoved()) {
                            new RemoteRepairStatusResponseMessage(
                                requestId, List.copyOf(needingRepair), List.copyOf(fieldInfos)
                            ).sendToPlayer(player);
                        }
                    }
                }, world.getServer());
            } catch (Throwable throwable) {
                ColoniesTrivia.LOGGER.warn("Could not load repair blueprint for building at {}", target.pos(), throwable);
                if (remaining.decrementAndGet() == 0 && !player.isRemoved()) {
                    new RemoteRepairStatusResponseMessage(
                        requestId, List.copyOf(needingRepair), List.copyOf(fieldInfos)
                    ).sendToPlayer(player);
                }
            }
        }
    }

    private record RepairTarget(
        BlockPos pos, String style, String name, RotationMirror rotation, boolean plantationField
    ) {
    }

    private static boolean computeRepairNeeded(
        ServerLevel world, BlockPos center, RotationMirror rotation, Blueprint blueprint
    ) {
        ensureChunk(world, center);
        blueprint.setRotationMirror(rotation == null ? RotationMirror.NONE : rotation, world);
        int extentX = 0;
        int extentZ = 0;
        for (BlockPos offset : blueprint.getBlockInfoAsMap().keySet()) {
            extentX = Math.max(extentX, Math.abs(offset.getX()));
            extentZ = Math.max(extentZ, Math.abs(offset.getZ()));
        }
        int minChunkX = (center.getX() - extentX) >> 4;
        int maxChunkX = (center.getX() + extentX) >> 4;
        int minChunkZ = (center.getZ() - extentZ) >> 4;
        int maxChunkZ = (center.getZ() + extentZ) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!world.hasChunk(chunkX, chunkZ)) {
                    world.getChunk(chunkX, chunkZ);
                }
            }
        }

        LoadOnlyStructureHandler handler = new LoadOnlyStructureHandler(world, center, blueprint, RotationMirror.NONE);
        StructurePlacer placer = new StructurePlacer(handler);
        BlockPos progressPos = AbstractBlueprintIterator.NULL_POS;
        StructurePhasePlacementResult result;
        do {
            // Tweaks' batch-repair pass uses an always-false increment predicate: no DONT_TOUCH
            // exclusions, so every blueprint position is compared with the actual building.
            result = placer.executeStructureStep(
                world, null, progressPos, StructurePlacer.Operation.GET_RES_REQUIREMENTS,
                () -> placer.getIterator().increment((info, pos, structureHandler) -> false), true
            );
            if (result == null) {
                break;
            }
            progressPos = result.getIteratorPos();
            for (ItemStack required : result.getBlockResult().getRequiredItems()) {
                if (required != null && !required.isEmpty() && required.getCount() > 0) {
                    return true;
                }
            }
        } while (result.getBlockResult().getResult() != BlockPlacementResult.Result.FINISHED);
        return false;
    }

    private static void addResource(Map<String, ItemStorage> resources, ItemStack stack, int amount) {
        if (stack == null || stack.isEmpty() || amount == 0) {
            return;
        }
        String key = stack.getDescriptionId() + "-" + stack.getComponentsPatch().hashCode();
        ItemStorage storage = resources.get(key);
        if (storage == null) {
            storage = new ItemStorage(stack);
            storage.setAmount(amount);
        } else {
            storage.setAmount(storage.getAmount() + amount);
        }
        resources.put(key, storage);
    }

    /**
     * The same containers MineColonies Tweaks counts in the building main window: the building's
     * own block entity plus every registered container. Near a building Tweaks reads those from
     * the client level; for far buildings those chunks (and their block entities) are absent there,
     * so count them on the server instead.
     */
    public static RemoteSlotsResponseMessage collectSlots(ServerLevel world, IBuilding building) {
        Set<BlockPos> containers = new HashSet<>(building.getContainers());
        containers.add(building.getID());
        int emptySlots = 0;
        int totalSlots = 0;
        for (BlockPos pos : containers) {
            ensureChunk(world, pos);
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity == null) {
                continue;
            }
            IItemHandler handler;
            if (blockEntity instanceof AbstractTileEntityRack rack) {
                handler = rack.getInventory();
            } else {
                handler = IItemHandlerCapProvider.wrap(blockEntity).getItemHandlerCap();
            }
            if (handler == null) {
                continue;
            }
            int slots = handler.getSlots();
            totalSlots += slots;
            for (int slot = 0; slot < slots; slot++) {
                if (handler.getStackInSlot(slot).isEmpty()) {
                    emptySlots++;
                }
            }
        }
        return new RemoteSlotsResponseMessage(building.getID(), true, emptySlots, totalSlots);
    }

    private static void ensureChunk(ServerLevel world, BlockPos pos) {
        if (!world.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            world.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        }
    }
}
