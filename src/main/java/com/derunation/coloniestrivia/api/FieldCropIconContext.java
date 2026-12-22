package com.derunation.coloniestrivia.api;

import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildingextensions.IBuildingExtension;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Read-only context passed to a {@link FieldCropIconProvider}.
 *
 * <p>The extension list is the live client-side MineColonies building-extension data at the
 * field position. For farm fields it normally contains one {@code FarmField}; for plantation
 * fields it may contain several {@code PlantationField} entries (one per crop/module). Addons
 * should read the current value through the extensions rather than caching a seed or module:
 * crop-rotation mods (for example Colony Pathing Edition) make {@code FarmField#getSeed()}
 * return a different seed as the season/rotation advances.</p>
 */
public final class FieldCropIconContext {
    public enum Kind {
        FARM,
        PLANTATION
    }

    private final Kind kind;
    private final IColonyView colony;
    private final BlockPos pos;
    private final List<IBuildingExtension> extensions;

    public FieldCropIconContext(
        Kind kind, IColonyView colony, BlockPos pos, List<? extends IBuildingExtension> extensions
    ) {
        this.kind = kind;
        this.colony = colony;
        this.pos = pos.immutable();
        this.extensions = List.copyOf(extensions);
    }

    public Kind kind() {
        return this.kind;
    }

    public IColonyView colony() {
        return this.colony;
    }

    public BlockPos pos() {
        return this.pos;
    }

    public List<IBuildingExtension> extensions() {
        return this.extensions;
    }

    public <T extends IBuildingExtension> List<T> extensions(Class<T> type) {
        List<T> result = new ArrayList<>();
        for (IBuildingExtension extension : this.extensions) {
            if (type.isInstance(extension)) {
                result.add(type.cast(extension));
            }
        }
        return result;
    }
}
