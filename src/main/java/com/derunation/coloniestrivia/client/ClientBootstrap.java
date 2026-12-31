package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.TriviaConfig;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.network.ClientMessageRouter;
import com.derunation.coloniestrivia.network.RemoteBuildingResponseMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage;
import com.derunation.coloniestrivia.network.RemoteDeployStateResponseMessage;
import com.derunation.coloniestrivia.network.RemoteFarmFieldResponseMessage;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage;
import com.derunation.coloniestrivia.network.RemoteLogisticsStateMessage;
import com.derunation.coloniestrivia.network.RemoteTroopCompositionStateMessage;
import com.derunation.coloniestrivia.network.RemotePlantationFieldResponseMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusResponseMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsResponseMessage;
import com.derunation.coloniestrivia.network.RemoteStockResponseMessage;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Physical-client-only setup. This class is referenced from ColoniesTrivia only inside an
 * FMLEnvironment.dist.isClient() branch, so a dedicated server never loads Diorama/GUI classes.
 */
public final class ClientBootstrap {
    private ClientBootstrap() {
    }

    public static void init(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, TriviaConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            MapIcons.tick();
            BuildPlanner.tick();
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class,
            event -> TroopCompositionClient.clear());
        NeoForge.EVENT_BUS.addListener(ScreenEvent.CharacterTyped.Pre.class, event -> {
            if (event.getScreen() instanceof dev.diorama.MapScreen) {
                if (BuildPlanner.handleCharTyped(event.getCodePoint(), event.getModifiers())
                    || StockView.handleCharTyped(event.getCodePoint(), event.getModifiers())) {
                    event.setCanceled(true);
                }
            }
        });
        ClientMessageRouter.setHandler(ClientBootstrap::handleClientMessage);
    }

    /** Dispatches common S2C payloads to the physical client's existing handlers. */
    private static void handleClientMessage(Object raw) {
        if (raw instanceof RemoteBuildingResponseMessage message) {
            RemoteBuildingData.handleResponse(message);
        } else if (raw instanceof RemoteDecorationsResponseMessage message) {
            RemoteBuildingData.handleDecorations(message);
        } else if (raw instanceof RemoteDeployStateResponseMessage message) {
            BuildPlanner.handleDeployStateResponse(message.requestId(), message.states());
        } else if (raw instanceof RemoteFarmFieldResponseMessage message) {
            RemoteBuildingData.handleFarmField(message);
        } else if (raw instanceof RemoteFormationStateMessage message) {
            BuildPlanner.handleFormationState(message.formations(), message.capacity());
        } else if (raw instanceof RemotePlantationFieldResponseMessage message) {
            RemoteBuildingData.handlePlantationField(message);
        } else if (raw instanceof RemoteRepairStatusResponseMessage message) {
            RemoteBuildingData.handleRepairStatus(message);
        } else if (raw instanceof RemoteSlotsResponseMessage message) {
            RemoteBuildingData.handleSlots(message);
        } else if (raw instanceof RemoteStockResponseMessage message) {
            StockView.handleResponse(message);
        } else if (raw instanceof RemoteLogisticsStateMessage message) {
            LogisticsPanel.handleState(message.colonyId(), message.error(), message.entries());
        } else if (raw instanceof RemoteTroopCompositionStateMessage message) {
            if (!message.preview()
                && (message.error() == null || message.error().isEmpty())) {
                TroopCompositionClient.updateColony(message.colonyId(), message.entries());
            }
            if (!message.overview()) {
                TroopCompositionPanel.handleState(message.colonyId(), message.error(),
                    message.entries(), message.preview(), message.conflictCount());
            }
        }
    }
}
