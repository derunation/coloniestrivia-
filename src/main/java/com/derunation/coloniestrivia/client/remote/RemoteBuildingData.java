package com.derunation.coloniestrivia.client.remote;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.BuildPlanner;
import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.client.MapIcons;
import com.derunation.coloniestrivia.mixin.TileEntityPlantationFieldAccessor;
import com.derunation.coloniestrivia.mixin.TileEntityScarecrowAccessor;
import com.derunation.coloniestrivia.network.RemoteBuildingRequestMessage;
import com.derunation.coloniestrivia.network.RemoteBuildingResponseMessage;
import com.derunation.coloniestrivia.network.RemoteChunkTicketMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationPreviewRequestMessage;
import com.derunation.coloniestrivia.network.RemotePlantationFieldRequestMessage;
import com.derunation.coloniestrivia.network.RemotePlantationFieldResponseMessage;
import com.derunation.coloniestrivia.network.RemoteFarmFieldRequestMessage;
import com.derunation.coloniestrivia.network.RemoteFarmFieldResponseMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusRequestMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusResponseMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsRequestMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsResponseMessage;
import com.ldtteam.blockui.BOScreen;
import com.ldtteam.structurize.api.RotationMirror;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.WindowPlantationField;
import com.minecolonies.core.client.gui.containers.WindowField;
import com.minecolonies.core.tileentities.TileEntityPlantationField;
import com.minecolonies.core.tileentities.TileEntityScarecrow;
import dev.diorama.MapScreen;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Client side request ids and response dispatch for the far-building statistics packets.
 */
public final class RemoteBuildingData {
    private static final AtomicInteger NEXT_REQUEST = new AtomicInteger();
    private static final Map<BlockPos, SlotStats> SLOT_STATS = new ConcurrentHashMap<>();
    private static final Map<DecorationKey, List<RemoteDecorationsResponseMessage.DecorationData>> DECORATIONS =
        new ConcurrentHashMap<>();
    private static int pendingPlantationFieldRequest = -1;
    private static MapIcon pendingPlantationFieldMarker;
    private static int pendingFarmFieldRequest = -1;
    private static MapIcon pendingFarmFieldMarker;
    private static final Map<FieldKey, String> FARM_FIELD_BIOMES = new ConcurrentHashMap<>();
    private static final Map<RepairKey, Boolean> REPAIR_NEEDED = new ConcurrentHashMap<>();
    private static final Map<RepairKey, RemoteRepairStatusResponseMessage.PlantationFieldInfo> PLANTATION_FIELD_META =
        new ConcurrentHashMap<>();
    private static int pendingRepairRequest = -1;
    private static ResourceKey<Level> pendingRepairDimension;
    private static List<BlockPos> pendingRepairPositions = List.of();

    private RemoteBuildingData() {
    }

    public static int requestInventory(IBuildingView building) {
        if (building.getColony() == null) {
            return -1;
        }
        int requestId = NEXT_REQUEST.incrementAndGet();
        try {
            int colonyId = building.getColony().getID();
            var buildingPos = building.getID();
            // WindowHutAllInventory asks for its data from its constructor, before the window
            // becomes the current screen. Send on the next client tick so the response cannot
            // arrive before the window is displayed.
            Minecraft.getInstance().submit(() -> {
                try {
                    new RemoteBuildingRequestMessage(requestId, colonyId, buildingPos).sendToServer();
                } catch (RuntimeException exception) {
                    ColoniesTrivia.LOGGER.warn("Could not request remote building inventory", exception);
                }
            });
            return requestId;
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not request remote building inventory", exception);
            return -1;
        }
    }

    public static int requestPreview(IBuildingView building, String style, int targetLevel) {
        if (building.getColony() == null) {
            return -1;
        }
        int requestId = NEXT_REQUEST.incrementAndGet();
        try {
            new RemoteBuildingRequestMessage(
                requestId, building.getColony().getID(), building.getID(), style, targetLevel
            ).sendToServer();
            return requestId;
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not request remote building preview", exception);
            return -1;
        }
    }

    public static int requestDecorationPreview(
        String packName, String path, RotationMirror rotation, BlockPos center
    ) {
        int requestId = NEXT_REQUEST.incrementAndGet();
        try {
            new RemoteDecorationPreviewRequestMessage(
                requestId, center, packName, path, rotation == null ? 0 : rotation.ordinal()
            ).sendToServer();
            return requestId;
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not request remote decoration preview at {}", center, exception);
            return -1;
        }
    }

    /**
     * Ask the server to load a small temporary area around a clicked map icon. This happens only
     * for an explicit click, never for every icon rendered on the map.
     */
    public static void requestChunkLoad(MapIcon marker) {
        int primaryRadius = marker.kind() == MapIcon.Kind.HUT ? 2 : 1;
        BlockPos secondary = marker.ownerBuildingPos();
        if (secondary != null && (secondary.equals(BlockPos.ZERO) || secondary.equals(marker.pos()))) {
            secondary = null;
        }
        int secondaryRadius = secondary != null ? 2 : 0;
        try {
            new RemoteChunkTicketMessage(
                marker.colonyId(), marker.pos(), secondary, primaryRadius, secondaryRadius
            ).sendToServer();
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not request chunk loading for {} at {}", marker.kind(), marker.pos(), exception);
        }
    }

    /**
     * Ask for the server's container slot stats. The result is cached by building position and is
     * picked up by the local counter once it arrives.
     */
    public static boolean requestSlots(IBuildingView building) {
        if (building.getColony() == null) {
            return false;
        }
        try {
            new RemoteSlotsRequestMessage(building.getColony().getID(), building.getID()).sendToServer();
            return true;
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not request remote slot stats for {}", building.getID(), exception);
            return false;
        }
    }

    /** @return the last server-computed slot stats for this building, or {@code null} if none arrived yet. */
    public static SlotStats slotStats(BlockPos buildingPos) {
        return SLOT_STATS.get(buildingPos);
    }

    public static void handleSlots(RemoteSlotsResponseMessage response) {
        if (!response.ok()) {
            return;
        }
        SLOT_STATS.put(response.buildingPos().immutable(), new SlotStats(response.emptySlots(), response.totalSlots()));
    }

    public record SlotStats(int emptySlots, int totalSlots) {
    }

    public static List<RemoteDecorationsResponseMessage.DecorationData> decorations(
        ResourceKey<Level> dimension, int colonyId
    ) {
        return DECORATIONS.getOrDefault(new DecorationKey(dimension, colonyId), List.of());
    }

    public static RemoteDecorationsResponseMessage.DecorationData decoration(
        ResourceKey<Level> dimension, BlockPos pos
    ) {
        for (var entry : DECORATIONS.entrySet()) {
            if (!entry.getKey().dimension().equals(dimension)) {
                continue;
            }
            for (RemoteDecorationsResponseMessage.DecorationData data : entry.getValue()) {
                if (data.pos().equals(pos)) {
                    return data;
                }
            }
        }
        return null;
    }

    public static void handleDecorations(RemoteDecorationsResponseMessage response) {
        if (!response.ok()) {
            return;
        }
        DECORATIONS.put(
            new DecorationKey(response.dimension(), response.colonyId()),
            List.copyOf(response.decorations())
        );
        BuildPlanner.onDecorationsUpdated();
    }

    private record DecorationKey(ResourceKey<Level> dimension, int colonyId) {
    }

    private record FieldKey(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private record RepairKey(ResourceKey<Level> dimension, BlockPos pos) {
    }

    public static boolean repairNeeded(ResourceKey<Level> dimension, BlockPos pos) {
        return Boolean.TRUE.equals(REPAIR_NEEDED.get(new RepairKey(dimension, pos)));
    }

    public static RemoteRepairStatusResponseMessage.PlantationFieldInfo plantationFieldMeta(
        ResourceKey<Level> dimension, BlockPos pos
    ) {
        return PLANTATION_FIELD_META.get(new RepairKey(dimension, pos));
    }

    public static void requestRepairStatus(ResourceKey<Level> dimension, List<BlockPos> positions) {
        REPAIR_NEEDED.clear();
        PLANTATION_FIELD_META.clear();
        pendingRepairRequest = -1;
        pendingRepairPositions = List.of();
        pendingRepairDimension = dimension;
        if (positions.isEmpty()) {
            return;
        }
        int requestId = NEXT_REQUEST.incrementAndGet();
        pendingRepairRequest = requestId;
        pendingRepairDimension = dimension;
        pendingRepairPositions = List.copyOf(positions);
        try {
            new RemoteRepairStatusRequestMessage(requestId, positions).sendToServer();
        } catch (RuntimeException exception) {
            pendingRepairRequest = -1;
            pendingRepairPositions = List.of();
            ColoniesTrivia.LOGGER.warn("Could not request remote repair status", exception);
        }
    }

    public static void handleRepairStatus(RemoteRepairStatusResponseMessage response) {
        if (response.requestId() != pendingRepairRequest || pendingRepairDimension == null) {
            return;
        }
        ResourceKey<Level> dimension = pendingRepairDimension;
        List<BlockPos> requested = pendingRepairPositions;
        pendingRepairRequest = -1;
        pendingRepairPositions = List.of();
        pendingRepairDimension = null;
        Set<BlockPos> needing = new HashSet<>(response.needingRepair());
        for (BlockPos pos : requested) {
            REPAIR_NEEDED.put(new RepairKey(dimension, pos), needing.contains(pos));
        }
        for (RemoteRepairStatusResponseMessage.PlantationFieldInfo field : response.plantationFields()) {
            PLANTATION_FIELD_META.put(new RepairKey(dimension, field.pos()), field);
        }
    }

    public static String farmFieldBiome(ResourceKey<Level> dimension, BlockPos pos) {
        return FARM_FIELD_BIOMES.get(new FieldKey(dimension, pos));
    }

    public static boolean requestFarmField(MapIcon marker) {
        int requestId = NEXT_REQUEST.incrementAndGet();
        try {
            new RemoteFarmFieldRequestMessage(requestId, marker.colonyId(), marker.pos()).sendToServer();
            pendingFarmFieldRequest = requestId;
            pendingFarmFieldMarker = marker;
            return true;
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not request farm field metadata at {}", marker.pos(), exception);
            return false;
        }
    }

    public static void handleFarmField(RemoteFarmFieldResponseMessage response) {
        if (response.requestId() != pendingFarmFieldRequest || pendingFarmFieldMarker == null) {
            return;
        }
        MapIcon marker = pendingFarmFieldMarker;
        pendingFarmFieldRequest = -1;
        pendingFarmFieldMarker = null;
        if (!response.ok() || !(Minecraft.getInstance().screen instanceof MapScreen)
            || Minecraft.getInstance().level == null
            || !Minecraft.getInstance().level.dimension().equals(marker.dimension())) {
            MapIcons.openFarmFieldFallback(marker);
            return;
        }
        try {
            TileEntityScarecrow placeholder = new TileEntityScarecrow(
                marker.pos(), ModBlocks.blockScarecrow.defaultBlockState()
            );
            int[] sizes = response.fieldSizes();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int index = direction.get2DDataValue();
                if (index >= 0 && index < sizes.length) {
                    placeholder.setFieldSize(direction, sizes[index]);
                }
            }
            placeholder.setLevel(Minecraft.getInstance().level);
            IColonyView colonyView = IColonyManager.getInstance().getColonyView(marker.colonyId(), marker.dimension());
            if (colonyView != null) {
                ((TileEntityScarecrowAccessor) placeholder).coloniestrivia$setCurrentColony(colonyView);
            }
            if (response.biomeId() != null && !response.biomeId().isEmpty()) {
                FARM_FIELD_BIOMES.put(new FieldKey(marker.dimension(), marker.pos()), response.biomeId());
            }
            new WindowField(placeholder).openAsLayer();
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn("Could not open remote farm field GUI at {}", marker.pos(), throwable);
            MapIcons.openFarmFieldFallback(marker);
        }
    }

    public static boolean requestPlantationField(MapIcon marker) {
        int requestId = NEXT_REQUEST.incrementAndGet();
        try {
            new RemotePlantationFieldRequestMessage(requestId, marker.colonyId(), marker.pos()).sendToServer();
            pendingPlantationFieldRequest = requestId;
            pendingPlantationFieldMarker = marker;
            return true;
        } catch (RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not request plantation field metadata at {}", marker.pos(), exception);
            return false;
        }
    }

    public static void handlePlantationField(RemotePlantationFieldResponseMessage response) {
        if (response.requestId() != pendingPlantationFieldRequest || pendingPlantationFieldMarker == null) {
            return;
        }
        MapIcon marker = pendingPlantationFieldMarker;
        pendingPlantationFieldRequest = -1;
        pendingPlantationFieldMarker = null;
        if (!response.ok() || !(Minecraft.getInstance().screen instanceof MapScreen)
            || Minecraft.getInstance().level == null
            || !Minecraft.getInstance().level.dimension().equals(marker.dimension())) {
            MapIcons.openOwnerBuilding(marker);
            return;
        }
        try {
            TileEntityPlantationField placeholder = new TileEntityPlantationField(
                marker.pos(), ModBlocks.blockPlantationField.defaultBlockState()
            );
            placeholder.setPackName(response.packName());
            placeholder.setBlueprintPath(response.blueprintPath());
            placeholder.setSchematicName(response.schematicName());
            RotationMirror[] mirrors = RotationMirror.values();
            placeholder.rotateAndMirror(mirrors[Math.max(0, Math.min(mirrors.length - 1, response.rotationMirrorOrdinal()))]);
            placeholder.setPositionedTags(Map.of(BlockPos.ZERO, response.fieldTags()));
            placeholder.setLevel(Minecraft.getInstance().level);
            IColonyView colonyView = IColonyManager.getInstance().getColonyView(marker.colonyId(), marker.dimension());
            if (colonyView != null) {
                ((TileEntityPlantationFieldAccessor) placeholder).coloniestrivia$setCurrentColony(colonyView);
            }
            new WindowPlantationField(placeholder).openAsLayer();
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn("Could not open remote plantation field GUI at {}", marker.pos(), throwable);
            MapIcons.openOwnerBuilding(marker);
        }
    }

    public static void handleResponse(RemoteBuildingResponseMessage response) {
        Object screen = Minecraft.getInstance().screen;
        // BlockUI keeps the actual window in BOScreen#getWindow(); Minecraft.screen is the
        // wrapper BOScreen, not the WindowHutAllInventory/WindowBuildBuilding instance carrying
        // our receiver interface. Checking the wrapper first made every response a no-op.
        Object window = screen instanceof BOScreen boScreen ? boScreen.getWindow() : screen;
        if (response.preview()) {
            if (window instanceof RemotePreviewReceiver receiver
                && receiver.coloniestrivia$buildingPos().equals(response.buildingPos())) {
                receiver.coloniestrivia$applyRemotePreview(
                    response.requestId(), response.ok(), response.stacks(), response.counts()
                );
            }
        } else if (window instanceof RemoteInventoryReceiver receiver
            && receiver.coloniestrivia$buildingPos().equals(response.buildingPos())) {
            receiver.coloniestrivia$applyRemoteInventory(
                response.requestId(), response.ok(), response.stacks(), response.counts()
            );
        }
    }
}
