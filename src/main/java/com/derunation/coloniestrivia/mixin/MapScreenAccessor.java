package com.derunation.coloniestrivia.mixin;

import dev.diorama.MapScreen;
import dev.diorama.drawing.DrawMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Read-only access to Diorama's control hit test and the top-left layer tab layout. */
@Mixin(value = MapScreen.class, remap = false)
public interface MapScreenAccessor {
    @Invoker("overControls")
    boolean coloniestrivia$overControls(double x, double y);

    @Invoker("tabs")
    int coloniestrivia$tabs();

    @Accessor("tabX")
    int[] coloniestrivia$tabX();

    @Accessor("tabWidth")
    int[] coloniestrivia$tabWidth();

    @Invoker("roughSpot")
    BlockPos coloniestrivia$roughSpot(double screenX, double screenY);

    @Accessor("draw")
    DrawMode coloniestrivia$getDrawMode();
}
