package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.MapIcon;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import java.util.ArrayList;
import java.util.List;

/**
 * Live client-side lookup helpers shared by tooltip modules.
 */
public final class IconLookup {
    private IconLookup() {
    }

    public static IColonyView colony(MapIcon icon) {
        return IColonyManager.getInstance().getColonyView(icon.colonyId(), icon.dimension());
    }

    public static IBuildingView building(MapIcon icon) {
        return IColonyManager.getInstance().getBuildingView(icon.dimension(), icon.pos());
    }

    public static <T extends IBuildingExtension> List<T> extensions(MapIcon icon, Class<T> type) {
        IColonyView colony = colony(icon);
        if (colony == null || colony.getClientBuildingManager() == null) {
            return List.of();
        }
        List<T> result = new ArrayList<>();
        for (IBuildingExtension extension : colony.getClientBuildingManager().getBuildingExtensions(
            candidate -> candidate.getPosition().equals(icon.pos()) && type.isInstance(candidate))) {
            result.add(type.cast(extension));
        }
        return result;
    }
}
