package com.derunation.coloniestrivia;

import com.derunation.coloniestrivia.client.MapIcons;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientTickEvent;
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
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> MapIcons.tick());
        LOGGER.info("Colonies Trivia 0.0.1 loaded: MineColonies huts and farm fields will be drawn on Diorama's map.");
    }
}
