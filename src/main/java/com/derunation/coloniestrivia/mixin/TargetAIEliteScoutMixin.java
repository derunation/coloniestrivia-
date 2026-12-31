package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.EliteScout;
import com.minecolonies.api.entity.ai.statemachine.tickratestatemachine.ITickRateStateMachine;
import com.minecolonies.api.entity.ai.statemachine.tickratestatemachine.ITickingTransition;
import com.minecolonies.api.entity.ai.statemachine.tickratestatemachine.TickingTransition;
import com.minecolonies.api.entity.ai.statemachine.transitions.IStateMachineTransition;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.combat.TargetAI;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.Sensing;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Elite Scouts: guards with a high enough guard-job primary skill search more often, over a wider
 * box, and may see through the doors/gates they can open. Attack reach and the cavalry charge
 * implementation are deliberately untouched.
 */
@Mixin(value = TargetAI.class, remap = false)
public abstract class TargetAIEliteScoutMixin {
    /**
     * TargetAI registers two transitions in its constructor: the 5-tick threat-table check and the
     * targetFrequency scan. Only the slower scan is shortened for an enhanced guard.
     */
    @Redirect(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/api/entity/ai/statemachine/tickratestatemachine/ITickRateStateMachine;addTransition(Lcom/minecolonies/api/entity/ai/statemachine/transitions/IStateMachineTransition;)V"
        ),
        remap = false
    )
    private void coloniestrivia$enhanceSearchFrequency(
        ITickRateStateMachine<?> stateMachine, IStateMachineTransition<?> transition
    ) {
        Mob user = ((TargetAIAccessor) this).coloniestrivia$getUser();
        if (EliteScout.isEnhancedGuard(user)
            && transition instanceof ITickingTransition<?> ticking
            && ticking.getTickRate() > EliteScout.ENHANCED_SEARCH_INTERVAL_TICKS) {
            ITickingTransition<?> faster = new TickingTransition<>(
                ticking.getState(),
                ticking::checkCondition,
                ticking::getNextState,
                EliteScout.ENHANCED_SEARCH_INTERVAL_TICKS
            );
            coloniestrivia$addTransition(stateMachine, faster);
        } else {
            coloniestrivia$addTransition(stateMachine, transition);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void coloniestrivia$addTransition(
        ITickRateStateMachine stateMachine, IStateMachineTransition transition
    ) {
        stateMachine.addTransition(transition);
    }

    /** Double the horizontal and vertical search box around the guard's block position. */
    @Inject(method = "getSearchArea", at = @At("RETURN"), cancellable = true, remap = false)
    private void coloniestrivia$doubleSearchArea(CallbackInfoReturnable<AABB> cir) {
        Mob user = ((TargetAIAccessor) this).coloniestrivia$getUser();
        if (!EliteScout.isEnhancedGuard(user)) {
            return;
        }
        AABB box = cir.getReturnValue();
        BlockPos center = user.blockPosition();
        double factor = EliteScout.SEARCH_RANGE_MULTIPLIER;
        cir.setReturnValue(new AABB(
            center.getX() + (box.minX - center.getX()) * factor,
            center.getY() + (box.minY - center.getY()) * factor,
            center.getZ() + (box.minZ - center.getZ()) * factor,
            center.getX() + (box.maxX - center.getX()) * factor,
            center.getY() + (box.maxY - center.getY()) * factor,
            center.getZ() + (box.maxZ - center.getZ()) * factor
        ));
    }

    /** TargetAI's scan is the call redirected here; AttackMoveAI's runtime visibility is untouched. */
    @Redirect(
        method = "searchNearbyTarget",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/sensing/Sensing;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$enhancedSightLine(Sensing sensing, Entity target) {
        Mob user = ((TargetAIAccessor) this).coloniestrivia$getUser();
        if (user instanceof AbstractEntityCitizen citizen && EliteScout.isEnhancedGuard(citizen)) {
            int baseSearchRange = ((TargetAIAccessor) this).coloniestrivia$getSearchRange();
            return EliteScout.hasLineOfSight(
                citizen, target, EliteScout.doorSightRange(baseSearchRange)
            );
        }
        return sensing.hasLineOfSight(target);
    }
}
