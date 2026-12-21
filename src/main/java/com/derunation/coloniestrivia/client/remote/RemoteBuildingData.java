package com.derunation.coloniestrivia.client.remote;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.client.MapIcons;
import com.derunation.coloniestrivia.network.RemoteBuildingRequestMessage;
import com.derunation.coloniestrivia.network.RemoteBuildingResponseMessage;
import com.derunation.coloniestrivia.network.RemoteChunkTicketMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationPreviewRequestMessage;
import com.derunation.coloniestrivia.network.RemotePlantationFieldRequestMessage;
import com.derunation.coloniestrivia.network.RemotePlantationFieldResponseMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsRequestMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsResponseMessage;
import com.ldtteam.blockui.BOScreen;
import com.ldtteam.structurize.api.RotationMirror;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.client.gui.WindowPlantationField;
import com.minecolonies.core.tileentities.TileEntityPlantationField;
import dev.diorama.MapScreen;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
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
    }

    private record DecorationKey(ResourceKey<Level> dimension, int colonyId) {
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
