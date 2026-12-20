package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.mixin.ClientHooksAccessor;
import dev.diorama.MapScreen;
import java.util.Stack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.ClientHooks;

/**
 * Access to NeoForge's GUI layer stack, used to keep the Diorama map below the windows opened from it.
 */
public final class MapLayers {
    private MapLayers() {
    }

    public static boolean mapIsBelow() {
        Stack<Screen> layers = ClientHooksAccessor.coloniestrivia$guiLayers();
        for (Screen layer : layers) {
            if (layer instanceof MapScreen) {
                return true;
            }
        }
        return false;
    }

    public static boolean contains(Screen target) {
        Stack<Screen> layers = ClientHooksAccessor.coloniestrivia$guiLayers();
        for (Screen layer : layers) {
            if (layer == target) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mimics Screen.setScreen(target) for a screen that is already somewhere in the layer stack:
     * remove the layers above it, then remove and re-add the target itself so its init() runs again.
     * The layers below the target (ultimately the map) are left untouched.
     */
    public static void revealAndReinitialize(Screen target) {
        Minecraft minecraft = Minecraft.getInstance();
        int guard = 0;
        while (minecraft.screen != target && contains(target) && minecraft.screen != null && guard++ < 100) {
            pop();
        }
        if (minecraft.screen == target) {
            pop();
            push(target);
        }
    }

    public static void push(Screen screen) {
        ClientHooks.pushGuiLayer(Minecraft.getInstance(), screen);
        // ClientHooks.pushGuiLayer() initializes the screen but, unlike Minecraft.setScreen(),
        // does not call Screen.added(). Match the normal screen lifecycle for container screens.
        screen.added();
    }

    public static void pop() {
        ClientHooks.popGuiLayer(Minecraft.getInstance());
    }
}
