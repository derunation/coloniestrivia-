package com.derunation.coloniestrivia.client.remote;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.network.RemoteBuildingRequestMessage;
import com.derunation.coloniestrivia.network.RemoteBuildingResponseMessage;
import com.derunation.coloniestrivia.network.RemoteChunkTicketMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsRequestMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsResponseMessage;
import com.ldtteam.blockui.BOScreen;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Client side request ids and response dispatch for the far-building statistics packets.
 */
public final class RemoteBuildingData {
    private static final AtomicInteger NEXT_REQUEST = new AtomicInteger();
    private static final Map<BlockPos, SlotStats> SLOT_STATS = new ConcurrentHashMap<>();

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
            ColoniesTrivia.LOGGER.info(
                "PROBE [client] icon click: kind={} colony={} pos={} secondary={}",
                marker.kind(), marker.colonyId(), marker.pos(), secondary
            );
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
        ColoniesTrivia.LOGGER.info(
            "PROBE [slots response] building={} ok={} empty={} total={}",
            response.buildingPos(), response.ok(), response.emptySlots(), response.totalSlots()
        );
        if (!response.ok()) {
            return;
        }
        SLOT_STATS.put(response.buildingPos().immutable(), new SlotStats(response.emptySlots(), response.totalSlots()));
    }

    public record SlotStats(int emptySlots, int totalSlots) {
    }

    public static void handleResponse(RemoteBuildingResponseMessage response) {
        ColoniesTrivia.LOGGER.info(
            "PROBE [remote response] type={} ok={} entries={} building={} request={}",
            response.preview() ? "preview" : "inventory", response.ok(),
            response.stacks().size(), response.buildingPos(), response.requestId()
        );
        Object screen = Minecraft.getInstance().screen;
        // BlockUI keeps the actual window in BOScreen#getWindow(); Minecraft.screen is the
        // wrapper BOScreen, not the WindowHutAllInventory/WindowBuildBuilding instance carrying
        // our receiver interface. Checking the wrapper first made every response a no-op.
        Object window = screen instanceof BOScreen boScreen ? boScreen.getWindow() : screen;
        boolean applied = false;
        if (response.preview()) {
            if (window instanceof RemotePreviewReceiver receiver
                && receiver.coloniestrivia$buildingPos().equals(response.buildingPos())) {
                receiver.coloniestrivia$applyRemotePreview(
                    response.requestId(), response.ok(), response.stacks(), response.counts()
                );
                applied = true;
            }
        } else if (window instanceof RemoteInventoryReceiver receiver
            && receiver.coloniestrivia$buildingPos().equals(response.buildingPos())) {
            receiver.coloniestrivia$applyRemoteInventory(
                response.requestId(), response.ok(), response.stacks(), response.counts()
            );
            applied = true;
        }
        if (!applied) {
            ColoniesTrivia.LOGGER.info(
                "PROBE [remote response] not applied: screen={} window={} building={} request={}",
                screen == null ? "null" : screen.getClass().getName(),
                window == null ? "null" : window.getClass().getName(),
                response.buildingPos(), response.requestId()
            );
        }
    }
}
