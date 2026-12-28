package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.inventory.container.ContainerCitizenInventory;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MineColonies builds the client-side citizen inventory container with
 * {@code Optional.of(level.getEntity(entityId))}. Remote citizen GUIs allowed by this mod can be
 * opened while the citizen entity is not loaded on the client, so getEntity() returns null and
 * Optional.of throws a NullPointerException, causing NeoForge to disconnect the client.
 * Optional.ofNullable keeps the inventory usable; only the 3D citizen preview is omitted.
 */
@Mixin(value = ContainerCitizenInventory.class, remap = false)
public abstract class ContainerCitizenInventoryMixin {
    @Redirect(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;II)V",
        at = @At(value = "INVOKE", target = "Ljava/util/Optional;of(Ljava/lang/Object;)Ljava/util/Optional;"),
        remap = false
    )
    private static Optional<?> coloniestrivia$nullableCitizenEntity(Object entity) {
        return Optional.ofNullable(entity);
    }
}
