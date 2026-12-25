package com.derunation.coloniestrivia;

import com.derunation.coloniestrivia.client.BuildPlanner;
import com.derunation.coloniestrivia.client.MapIcons;
import com.derunation.coloniestrivia.command.TemporaryFireCommand;
import com.derunation.coloniestrivia.formation.FormationService;
import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.derunation.coloniestrivia.network.RemoteBuildingRequestMessage;
import com.derunation.coloniestrivia.network.RemoteBuildingResponseMessage;
import com.derunation.coloniestrivia.network.RemoteChunkTicketMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationsRequestMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage;
import com.derunation.coloniestrivia.network.RemoteDecorationPreviewRequestMessage;
import com.derunation.coloniestrivia.network.RemotePlantationFieldRequestMessage;
import com.derunation.coloniestrivia.network.RemotePlantationFieldResponseMessage;
import com.derunation.coloniestrivia.network.RemoteFarmFieldRequestMessage;
import com.derunation.coloniestrivia.network.RemoteFarmFieldResponseMessage;
import com.derunation.coloniestrivia.network.RemoteGuardOrderMessage;
import com.derunation.coloniestrivia.network.RemoteGuardPatrolMessage;
import com.derunation.coloniestrivia.network.RemoteGuardDefenseLineMessage;
import com.derunation.coloniestrivia.network.RemoteGuardFollowMessage;
import com.derunation.coloniestrivia.network.RemoteDeployStateRequestMessage;
import com.derunation.coloniestrivia.network.RemoteDeployStateResponseMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusRequestMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusResponseMessage;
import com.derunation.coloniestrivia.network.RemoteFormationActionMessage;
import com.derunation.coloniestrivia.network.RemoteFormationRequestMessage;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsRequestMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsResponseMessage;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Colonies Trivia: shows MineColonies huts and farm fields on Diorama's full map.
 */
@Mod(value = ColoniesTrivia.MODID, dist = Dist.CLIENT)
public final class ColoniesTrivia {
    public static final String MODID = "coloniestrivia";
    public static final Logger LOGGER = LoggerFactory.getLogger("Colonies Trivia");

    public ColoniesTrivia(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, TriviaConfig.SPEC);
        modEventBus.addListener(ColoniesTrivia::registerPayloads);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            MapIcons.tick();
            BuildPlanner.tick();
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            GuardCommandService.clearAll();
            FormationService.reset();
        });
        NeoForge.EVENT_BUS.addListener(TemporaryFireCommand::register);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.CharacterTyped.Pre.class, event -> {
            if (event.getScreen() instanceof dev.diorama.MapScreen
                && BuildPlanner.handleCharTyped(event.getCodePoint(), event.getModifiers())) {
                event.setCanceled(true);
            }
        });
        LOGGER.info("Colonies Trivia 0.3.10 loaded: MineColonies huts and fields will be drawn on Diorama's map.");
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        RemoteBuildingRequestMessage.TYPE.register(registrar);
        RemoteBuildingResponseMessage.TYPE.register(registrar);
        RemoteChunkTicketMessage.TYPE.register(registrar);
        RemoteSlotsRequestMessage.TYPE.register(registrar);
        RemoteSlotsResponseMessage.TYPE.register(registrar);
        RemoteDecorationsRequestMessage.TYPE.register(registrar);
        RemoteDecorationsResponseMessage.TYPE.register(registrar);
        RemoteDecorationPreviewRequestMessage.TYPE.register(registrar);
        RemotePlantationFieldRequestMessage.TYPE.register(registrar);
        RemotePlantationFieldResponseMessage.TYPE.register(registrar);
        RemoteFarmFieldRequestMessage.TYPE.register(registrar);
        RemoteFarmFieldResponseMessage.TYPE.register(registrar);
        RemoteRepairStatusRequestMessage.TYPE.register(registrar);
        RemoteRepairStatusResponseMessage.TYPE.register(registrar);
        RemoteGuardOrderMessage.TYPE.register(registrar);
        RemoteGuardPatrolMessage.TYPE.register(registrar);
        RemoteGuardDefenseLineMessage.TYPE.register(registrar);
        RemoteGuardFollowMessage.TYPE.register(registrar);
        RemoteDeployStateRequestMessage.TYPE.register(registrar);
        RemoteDeployStateResponseMessage.TYPE.register(registrar);
        RemoteFormationRequestMessage.TYPE.register(registrar);
        RemoteFormationActionMessage.TYPE.register(registrar);
        RemoteFormationStateMessage.TYPE.register(registrar);
    }
}
