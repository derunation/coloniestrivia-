package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.MapIcon;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * One tooltip content module. Providers are called in registration order and append zero or more
 * lines for the hovered icon. New information (workers, status, requests, ...) can be added by
 * registering another provider with {@link MapTooltips#register(IconTooltipProvider)}.
 */
@FunctionalInterface
public interface IconTooltipProvider {
    void append(MapIcon icon, List<Component> lines);
}
