package com.derunation.coloniestrivia.combat;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Server-side damage and knockback for the single Epic Fight attack triggered by a cavalry charge.
 *
 * <p>The incoming-damage event scales the advertised Epic Fight attack damage before armor and the
 * usual Epic Fight damage pipeline run. The post-damage event applies knockback only after the hit
 * actually dealt damage, once per target per charge attack.</p>
 */
public final class CavalryChargeCombat {
    /** Vanilla knockback strength for Knockback II. */
    private static final double KNOCKBACK_STRENGTH = 1.0D;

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
        attack.hits++;
        ColoniesTrivia.LOGGER.info(
            "CT_CHARGE damage attacker={} target={} targetDistance={} speedBps={} "
                + "damageMultiplier={} amountBefore={} amountAfter={} source={}",
            citizen.getId(), target.getId(), round(citizen.distanceTo(target)),
            round(attack.speedBps), round(attack.damageMultiplier),
            round(before), round(after), event.getSource().getMsgId());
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
            ColoniesTrivia.LOGGER.info(
                "CT_CHARGE knockbackSkipped attacker={} target={} reason=zeroDamage "
                    + "blocked={} shield={}",
                citizen.getId(), target.getId(), round(event.getBlockedDamage()),
                round(event.getShieldDamage()));
            return;
        }
        if (!attack.knockedTargets.add(target.getId())) {
            ColoniesTrivia.LOGGER.info(
                "CT_CHARGE knockbackSkipped attacker={} target={} reason=alreadyKnocked "
                    + "knockbackTargets={}",
                citizen.getId(), target.getId(), attack.knockedTargets.size());
            return;
        }
        Vec3 direction = attack.knockbackDirection;
        // LivingEntity.knockback subtracts the supplied horizontal vector. Negating the charge
        // direction therefore pushes the target forward along the charge, matching vanilla's
        // player-attack convention (the vector passed by vanilla points from target to attacker).
        target.knockback(KNOCKBACK_STRENGTH, -direction.x, -direction.z);
        target.hurtMarked = true;
        ColoniesTrivia.LOGGER.info(
            "CT_CHARGE knockbackApplied attacker={} target={} strength={} "
                + "chargeDir=({},{}) damageApplied={} knockbackTargets={} targetPos={}",
            citizen.getId(), target.getId(), KNOCKBACK_STRENGTH,
            round(direction.x), round(direction.z), round(applied),
            attack.knockedTargets.size(), target.blockPosition());
    }

    private static double round(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }
}
