package com.derunation.coloniestrivia.mixin;

import java.util.Stack;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.ClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Read access to NeoForge's static GUI layer stack.
 */
@Mixin(value = ClientHooks.class, remap = false)
public interface ClientHooksAccessor {
    @Accessor("guiLayers")
    static Stack<Screen> coloniestrivia$guiLayers() {
        throw new AssertionError();
    }
}
