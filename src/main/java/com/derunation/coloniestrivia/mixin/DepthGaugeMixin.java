package com.derunation.coloniestrivia.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Diorama's depth gauge starts at y=44 with its up-arrow at y=30, which overlaps the third
 * Colonies Trivia filter button (y=20..36) in cave mode. Move its top down so the up arrow starts
 * at y=44 and the gauge itself is slightly shorter; all hit-testing uses the same top field.
 */
@Mixin(targets = "dev.diorama.DepthGauge")
public abstract class DepthGaugeMixin {
    @Shadow
    private int top;

    @Inject(method = "layout", at = @At("TAIL"), remap = false)
    private void coloniestrivia$shortenHeightGauge(CallbackInfo ci) {
        this.top = Math.max(this.top, 58);
    }
}
