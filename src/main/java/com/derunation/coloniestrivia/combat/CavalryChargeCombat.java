package com.derunation.coloniestrivia.combat;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Server-side damage and knockback for the single Epic Fight attack triggered by a cavalry charge.
 *
 * <p>The incoming-damage event scales the advertised Epic Fight attack damage before armor and the
 * usual Epic Fight damage pipeline run. The post-damage event applies knockback only after the hit
 * actually dealt damage, once per target per charge attack. The knockback is applied as the same
 * velocity change vanilla uses, but directly: Epic Fight cancels the ordinary
 * {@code LivingKnockBackEvent} while the hit target is being stunned, which made a
 * {@code LivingEntity.knockback(...)} call from the post-damage event silently do nothing.</p>
 */
public final class CavalryChargeCombat {
    private CavalryChargeCombat() {
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof AbstractEntityCitizen citizen)
            || target == citizen) {
            return;
        }
        CavalryChargeGoal.ChargeAttack attack = CavalryChargeGoal.activeAttack(citizen);
        if (attack == null) {
            return;
        }
        float before = event.getAmount();
        if (before <= 0.0F) {
            return;
        }
        float after = (float) (before * attack.damageMultiplier);
        event.setAmount(after);
    }

    public static void onDamagePost(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof AbstractEntityCitizen citizen)
            || target == citizen) {
            return;
        }
        CavalryChargeGoal.ChargeAttack attack = CavalryChargeGoal.activeAttack(citizen);
        if (attack == null) {
            return;
        }
        float applied = event.getNewDamage();
        if (applied <= 0.0F) {
            return;
        }
        if (!attack.knockedTargets.add(target.getId())) {
            return;
        }
        Vec3 direction = attack.knockbackDirection;
        double resistance = Mth.clamp(
            target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0D, 1.0D);
        double strength = CavalryChargeGoal.KNOCKBACK_STRENGTH * (1.0D - resistance);
        if (strength <= 0.0D) {
            return;
        }
        // Vanilla LivingEntity.knockback is posted as LivingKnockBackEvent, and Epic Fight cancels
        // that event while a stun is active. Apply the same velocity change directly so the
        // charge's Knockback II still lands after the target's hit-stun has been applied.
        Vec3 before = target.getDeltaMovement();
        Vec3 appliedVelocity = new Vec3(
            before.x / 2.0D + direction.x * strength,
            target.onGround() ? Math.min(0.4D, before.y / 2.0D + strength) : before.y,
            before.z / 2.0D + direction.z * strength);
        target.setDeltaMovement(appliedVelocity);
        target.hasImpulse = true;
        target.hurtMarked = true;
    }
}
