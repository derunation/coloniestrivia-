package com.derunation.coloniestrivia.combat;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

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
    private static final List<PendingKnockback> PENDING = new ArrayList<>();

    private record PendingKnockback(
        LivingEntity target, int targetId, Vec3 start, Vec3 appliedVelocity,
        long dueTick, double strength, double resistance
    ) {
    }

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
            citizen.getId(), target.getId(), round(horizontalDistance(citizen, target)),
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
        double resistance = Mth.clamp(
            target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0D, 1.0D);
        double strength = CavalryChargeGoal.KNOCKBACK_STRENGTH * (1.0D - resistance);
        if (strength <= 0.0D) {
            ColoniesTrivia.LOGGER.info(
                "CT_CHARGE knockbackSkipped attacker={} target={} reason=knockbackResistance "
                    + "resistance={}",
                citizen.getId(), target.getId(), round(resistance));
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
        PENDING.add(new PendingKnockback(
            target, target.getId(), target.position(), appliedVelocity,
            target.level().getGameTime() + 10L, strength, resistance));
        ColoniesTrivia.LOGGER.info(
            "CT_CHARGE knockbackApplied attacker={} target={} strength={} resistance={} "
                + "chargeDir=({},{}) velocity=({},{},{}) damageApplied={} "
                + "knockbackTargets={} targetPos={}",
            citizen.getId(), target.getId(), round(strength), round(resistance),
            round(direction.x), round(direction.z), round(appliedVelocity.x),
            round(appliedVelocity.y), round(appliedVelocity.z), round(applied),
            attack.knockedTargets.size(), target.blockPosition());
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<PendingKnockback> iterator = PENDING.iterator();
        while (iterator.hasNext()) {
            PendingKnockback pending = iterator.next();
            if (pending.target.level().getGameTime() < pending.dueTick) {
                continue;
            }
            iterator.remove();
            Vec3 end = pending.target.position();
            Vec3 moved = end.subtract(pending.start);
            ColoniesTrivia.LOGGER.info(
                "CT_CHARGE knockbackResult target={} alive={} displacement=({},{},{}) "
                    + "start={} end={} strength={} resistance={} appliedVelocity=({},{},{})",
                pending.targetId, pending.target.isAlive(), round(moved.x), round(moved.y),
                round(moved.z), pending.start, end, round(pending.strength),
                round(pending.resistance), round(pending.appliedVelocity.x),
                round(pending.appliedVelocity.y), round(pending.appliedVelocity.z));
        }
    }

    public static void clearAll() {
        PENDING.clear();
    }

    private static double horizontalDistance(
        AbstractEntityCitizen citizen, LivingEntity target
    ) {
        double dx = citizen.getX() - target.getX();
        double dz = citizen.getZ() - target.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static double round(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }
}
