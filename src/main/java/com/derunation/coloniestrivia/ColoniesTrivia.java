package com.derunation.coloniestrivia;

import com.derunation.coloniestrivia.client.ClientBootstrap;
import com.derunation.coloniestrivia.command.DrinkDebugCommand;
import com.derunation.coloniestrivia.combat.CavalryEquipmentTypes;
import com.derunation.coloniestrivia.combat.CavalryChargeCombat;
import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.derunation.coloniestrivia.curfew.CurfewService;
import com.derunation.coloniestrivia.employment.TrainingStudentHiring;
import com.derunation.coloniestrivia.enchant.EnchantItemRequestFactory;
import com.derunation.coloniestrivia.enchant.EnchantItemRequestable;
import com.derunation.coloniestrivia.enchant.EnchantItemRequest;
import com.derunation.coloniestrivia.enchant.EnchantStepRequest;
import com.derunation.coloniestrivia.enchant.EnchantStepRequestFactory;
import com.derunation.coloniestrivia.enchant.EnchantStepRequestable;
import com.derunation.coloniestrivia.enchant.EnchanterRequestResolverFactory;
import com.derunation.coloniestrivia.enchant.EnchanterSettings;
import com.derunation.coloniestrivia.enchant.EnchanterWorkService;
import com.derunation.coloniestrivia.formation.FormationService;
import com.derunation.coloniestrivia.formation.FormationCombatAid;
import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.derunation.coloniestrivia.logistics.GuardConsumableService;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.derunation.coloniestrivia.network.RemoteBuildingRequestMessage;
import com.derunation.coloniestrivia.network.RemoteBuildingResponseMessage;
import com.derunation.coloniestrivia.network.EnchantItemRequestMessage;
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
import com.derunation.coloniestrivia.network.RemoteLogisticsRequestMessage;
import com.derunation.coloniestrivia.network.RemoteLogisticsStateMessage;
import com.derunation.coloniestrivia.network.RemoteTroopCompositionRequestMessage;
import com.derunation.coloniestrivia.network.RemoteTroopCompositionStateMessage;
import com.derunation.coloniestrivia.network.RemoteDeployStateRequestMessage;
import com.derunation.coloniestrivia.network.RemoteDeployStateResponseMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusRequestMessage;
import com.derunation.coloniestrivia.network.RemoteRepairStatusResponseMessage;
import com.derunation.coloniestrivia.network.RemoteFormationActionMessage;
import com.derunation.coloniestrivia.network.RemoteFormationRequestMessage;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsRequestMessage;
import com.derunation.coloniestrivia.network.RemoteSlotsResponseMessage;
import com.derunation.coloniestrivia.network.RemoteStockRequestMessage;
import com.derunation.coloniestrivia.network.RemoteStockResponseMessage;
import com.derunation.coloniestrivia.stock.StockScanService;
import com.minecolonies.api.colony.requestsystem.StandardFactoryController;
import com.minecolonies.api.colony.requestsystem.manager.RequestMappingHandler;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Colonies Trivia: shows MineColonies huts and farm fields on Diorama's full map.
 */
@Mod(ColoniesTrivia.MODID)
public final class ColoniesTrivia {
    public static final String MODID = "coloniestrivia";
    public static final Logger LOGGER = LoggerFactory.getLogger("Colonies Trivia");

    public ColoniesTrivia(IEventBus modEventBus, ModContainer container) {
        CavalryEquipmentTypes.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        TrainingStudentHiring.init();
        EnchanterSettings.init();
        modEventBus.addListener(ColoniesTrivia::registerPayloads);
        modEventBus.addListener(ColoniesTrivia::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            GuardCommandService.clearAll();
            FormationService.reset();
            StockScanService.clearAll();
            LogisticsService.clear();
            GuardConsumableService.clear();
            TroopCompositionService.clear();
            CavalryChargeGoal.clearAll();
            CurfewService.clear();
            EnchanterWorkService.clear();
        });
        NeoForge.EVENT_BUS.addListener(CavalryChargeCombat::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(CavalryChargeCombat::onDamagePost);
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> {
            LogisticsService.load(event.getServer());
            TroopCompositionService.load(event.getServer());
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                TroopCompositionService.syncOverview(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                TroopCompositionService.syncOverview(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event ->
            GuardConsumableService.cancelDrink(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event ->
            StockScanService.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event ->
            GuardConsumableService.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event ->
            FormationCombatAid.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event ->
            CurfewService.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event ->
            EnchanterWorkService.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class,
            CurfewService::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class,
            CurfewService::onBlockBroken);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event ->
            DrinkDebugCommand.register(event.getDispatcher()));
        if (FMLEnvironment.dist.isClient()) {
            ClientBootstrap.init(container);
        }
        LOGGER.info("Colonies Trivia 0.9.18 loaded: common server logic and client map UI are initialized by side.");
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
        RemoteStockRequestMessage.TYPE.register(registrar);
        RemoteStockResponseMessage.TYPE.register(registrar);
        RemoteLogisticsRequestMessage.TYPE.register(registrar);
        RemoteLogisticsStateMessage.TYPE.register(registrar);
        RemoteTroopCompositionRequestMessage.TYPE.register(registrar);
        RemoteTroopCompositionStateMessage.TYPE.register(registrar);
        EnchantItemRequestMessage.TYPE.register(registrar);
    }

    /** Registers the custom enchanted-item requests and their resolver with MineColonies. */
    private static void onCommonSetup(FMLCommonSetupEvent event) {
        try {
            StandardFactoryController controller = StandardFactoryController.getInstance();
            controller.registerNewFactory(new EnchanterRequestResolverFactory());
            controller.registerNewFactory(new EnchantItemRequestFactory());
            controller.registerNewFactory(new EnchantStepRequestFactory());
            RequestMappingHandler.registerRequestableTypeMapping(
                EnchantItemRequestable.class, EnchantItemRequest.class);
            RequestMappingHandler.registerRequestableTypeMapping(
                EnchantStepRequestable.class, EnchantStepRequest.class);
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to register enchantment request factories", exception);
        }
    }
}
