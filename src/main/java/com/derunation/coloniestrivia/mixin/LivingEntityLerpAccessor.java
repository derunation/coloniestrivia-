package com.derunation.coloniestrivia.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the interpolation targets stored by LivingEntity.lerpTo. */
@Mixin(value = LivingEntity.class, remap = false)
public interface LivingEntityLerpAccessor {
    @Accessor(value = "lerpSteps", remap = false)
    int coloniestrivia$getLerpSteps();

    @Accessor(value = "lerpSteps", remap = false)
    void coloniestrivia$setLerpSteps(int steps);

    @Accessor(value = "lerpX", remap = false)
    double coloniestrivia$getLerpX();

    @Accessor(value = "lerpY", remap = false)
    double coloniestrivia$getLerpY();

    @Accessor(value = "lerpZ", remap = false)
    double coloniestrivia$getLerpZ();

    @Accessor(value = "lerpYRot", remap = false)
    double coloniestrivia$getLerpYRot();

    @Accessor(value = "lerpXRot", remap = false)
    double coloniestrivia$getLerpXRot();
}
