package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.derunation.coloniestrivia.combat.CavalryEquipmentTypes;
import com.derunation.coloniestrivia.combat.GuardReach;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import java.util.ArrayList;
import net.kenji.epic_colonies.gameasset.ai.goal.GatedAnimatedAttackGoal;
import net.kenji.epic_colonies.gameasset.ai.goal.GatedTargetChasingGoal;
import net.kenji.epic_colonies.gameasset.patch.base.AbstractExpressiveHumanoidPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;
import yesman.epicfight.world.entity.ai.goal.CombatBehaviors;

/**
 * Epic Colonies mounts every armed humanoid with Epic Fight's generic
 * {@code MOUNT_HUMANOID_BEHAVIORS}. That behavior is hard-coded to
 * {@code SWORD_MOUNT_ATTACK} within 1.8 blocks, regardless of the actual weapon.
 *
 * <p>For MineColonies cavalry this replaces the mounted goal with a dynamic version: when the
 * main-hand item is an Epic Fight SPEAR or TRIDENT polearm it plays Epic Fight's own
 * {@code SPEAR_MOUNT_ATTACK} and starts the attack at a conservative mounted range while retaining
 * the full weapon collider reach. Every other armed weapon keeps the previous sword-mount animation
 * and 1.8 block range, so ordinary cavalry behavior is unchanged. The item is checked on every
 * attack instead of only when mounting, so a polearm equipped by a logistics rule after mounting
 * is picked up correctly.</p>
 */
@Mixin(value = AbstractExpressiveHumanoidPatch.class, remap = false)
public abstract class EpicColoniesCavalryMountMixin {
    @Inject(method = "setAIAsMounted", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$cavalryMountBehavior(Entity ridingEntity, CallbackInfo ci) {
        AbstractExpressiveHumanoidPatch<?> self =
            (AbstractExpressiveHumanoidPatch<?>) (Object) this;
        if (!(ridingEntity instanceof AbstractHorse)
            || !(self.getOriginal() instanceof PathfinderMob mob)
            || !(mob instanceof AbstractEntityCitizen citizen)
            || !GuardReach.isCavalry(citizen)) {
            return;
        }

        CombatBehaviors<HumanoidMobPatch<?>> behaviors =
            CombatBehaviors.<HumanoidMobPatch<?>>builder()
                .newBehaviorSeries(CombatBehaviors.BehaviorSeries.<HumanoidMobPatch<?>>builder()
                    .weight(100.0F)
                    .canBeInterrupted(true)
                    .looping(true)
                    .nextBehavior(CombatBehaviors.Behavior.<HumanoidMobPatch<?>>builder()
                        .behavior(EpicColoniesCavalryMountMixin::playMountedAttack)
                        .withinEyeHeight()
                        .custom(EpicColoniesCavalryMountMixin::mountedInReach)))
                .build(self);

        ((MobGoalSelectorAccessor) mob).coloniestrivia$goalSelector().addGoal(0,
            new GatedAnimatedAttackGoal<>(
                self, behaviors, self::shouldSuppressCombatGoals));
        ((MobGoalSelectorAccessor) mob).coloniestrivia$goalSelector().addGoal(1,
            new GatedTargetChasingGoal(
                self, mob, 1.0D, true, self::shouldSuppressCombatGoals));
        // A charge needs its own MOVE/LOOK goal so it can take navigation away from the ordinary
        // chase goal. The attack goal has no flags and can keep ticking during the charge.
        var goalSelector = ((MobGoalSelectorAccessor) mob).coloniestrivia$goalSelector();
        var staleChargeGoals = new ArrayList<Goal>();
        for (var wrapped : goalSelector.getAvailableGoals()) {
            if (wrapped.getGoal() instanceof CavalryChargeGoal) {
                staleChargeGoals.add(wrapped.getGoal());
            }
        }
        for (Goal goal : staleChargeGoals) {
            goalSelector.removeGoal(goal);
        }
        goalSelector.addGoal(0, new CavalryChargeGoal(citizen));
        ci.cancel();
    }

    private static boolean mountedInReach(HumanoidMobPatch<?> patch) {
        if (!(patch.getOriginal() instanceof AbstractEntityCitizen citizen)) {
            return false;
        }
        LivingEntity target = patch.getTarget();
        if (target == null) {
            return false;
        }
        String category = LogisticsService.epicFightWeaponCategory(
            citizen.getMainHandItem());
        boolean polearm = CavalryEquipmentTypes.isEpicFightPolearm(
            citizen.getMainHandItem());
        if (!polearm && !isArmed(citizen)) {
            return false;
        }
        if (CavalryChargeGoal.isChargeInProgress(citizen)) {
            // Only the single attack fired in the calculated window is allowed while charging.
            return CavalryChargeGoal.isAttackAllowed(citizen);
        }
        double reach = polearm ? GuardReach.mountedCavalryAttackReach(citizen) : 1.8D;
        double distanceSqr = citizen.distanceToSqr(target);
        return distanceSqr > 0.0D && distanceSqr < reach * reach;
    }

    private static void playMountedAttack(HumanoidMobPatch<?> patch) {
        AbstractEntityCitizen citizen = patch.getOriginal() instanceof AbstractEntityCitizen c
            ? c : null;
        String category = citizen == null
            ? null : LogisticsService.epicFightWeaponCategory(citizen.getMainHandItem());
        boolean polearm = citizen != null
            && CavalryEquipmentTypes.isEpicFightPolearm(citizen.getMainHandItem());
        AssetAccessor<? extends StaticAnimation> animation = polearm
            ? Animations.SPEAR_MOUNT_ATTACK : Animations.SWORD_MOUNT_ATTACK;
        if (citizen != null) {
            if (CavalryChargeGoal.isAttackAllowed(citizen)) {
                ColoniesTrivia.LOGGER.info(
                    "CT_CHARGE attackLimit entity={} weapon={} category={} maxStrikes={}",
                    citizen.getId(),
                    BuiltInRegistries.ITEM.getKey(citizen.getMainHandItem().getItem()),
                    category, patch.getMaxStrikes(InteractionHand.MAIN_HAND));
            }
            CavalryChargeGoal.onAttackStarted(citizen, animation);
        }
        patch.playAnimationSynchronized(animation, 0.0F);
    }

    /** Mirrors the armed check Epic Fight's mounted humanoid AI applies when mounting. */
    private static boolean isArmed(AbstractEntityCitizen citizen) {
        Item item = citizen.getMainHandItem().getItem();
        return item instanceof SwordItem || item instanceof DiggerItem
            || item instanceof TridentItem;
    }
}
