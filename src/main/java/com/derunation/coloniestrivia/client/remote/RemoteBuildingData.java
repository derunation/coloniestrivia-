package com.derunation.coloniestrivia.client.remote;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.network.RemoteBuildingRequestMessage;
import com.derunation.coloniestrivia.network.RemoteBuildingResponseMessage;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;

/**
 * Client side request ids and response dispatch for the far-building statistics packets.
 */
public final class RemoteBuildingData {
    private static final AtomicInteger NEXT_REQUEST = new AtomicInteger();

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

    public static void handleResponse(RemoteBuildingResponseMessage response) {
        Object screen = Minecraft.getInstance().screen;
        if (response.preview()) {
            if (screen instanceof RemotePreviewReceiver receiver
                && receiver.coloniestrivia$buildingPos().equals(response.buildingPos())) {
                receiver.coloniestrivia$applyRemotePreview(
                    response.requestId(), response.ok(), response.stacks(), response.counts()
                );
            }
        } else if (screen instanceof RemoteInventoryReceiver receiver
            && receiver.coloniestrivia$buildingPos().equals(response.buildingPos())) {
            receiver.coloniestrivia$applyRemoteInventory(
                response.requestId(), response.ok(), response.stacks(), response.counts()
            );
        }
    }
}
