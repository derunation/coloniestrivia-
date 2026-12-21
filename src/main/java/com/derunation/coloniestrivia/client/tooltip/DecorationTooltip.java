package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage.DecorationData;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Tooltip for MineColonies decoration controller markers. The server sends the schematic metadata
 * with the decoration position list, so this also works while the client chunk is unloaded.
 */
public final class DecorationTooltip implements IconTooltipProvider {
    @Override
    public void append(MapIcon icon, List<Component> lines) {
        if (icon.kind() != MapIcon.Kind.DECORATION) {
            return;
        }
        lines.add(title(icon));
    }

    public static Component title(MapIcon icon) {
        DecorationData data = RemoteBuildingData.decoration(icon.dimension(), icon.pos());
        if (data == null) {
            return Component.translatable("coloniestrivia.tooltip.decoration.unknown");
        }
        return Component.translatable("coloniestrivia.tooltip.decoration", displayName(data));
    }

    public static String displayName(DecorationData data) {
        if (data.schematicName() != null && !data.schematicName().isBlank()) {
            return data.schematicName();
        }
        String path = data.blueprintPath() == null ? "" : data.blueprintPath().replace('\\', '/');
        int slash = path.lastIndexOf('/');
        String name = slash >= 0 ? path.substring(slash + 1) : path;
        if (name.endsWith(".blueprint")) {
            name = name.substring(0, name.length() - ".blueprint".length());
        }
        return name.isBlank() ? "?" : name;
    }
}
