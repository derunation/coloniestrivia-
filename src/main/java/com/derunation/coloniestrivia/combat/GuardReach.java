package com.derunation.coloniestrivia.combat;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * Reads the "entity interaction range" bonus a weapon advertises through its item attribute
 * modifiers (Epic Knights / Antique Legacy spears add this via
 * {@code Attributes.ENTITY_INTERACTION_RANGE} on the main hand).
 *
 * <p>We read the item component instead of the entity attribute because most modded mobs do not
 * register {@code entity_interaction_range} in their attribute map, so their equipment modifier
 * would otherwise be silently ignored.</p>
 */
public final class GuardReach {
    /** Vanilla cavalry stop distance; used as a conservative mounted attack-start range. */
    public static final double MOUNTED_CAVALRY_ATTACK_REACH = 2.4D;

    private GuardReach() {
    }

    public static double weaponReachBonus(LivingEntity entity) {
        if (entity == null) {
            return 0.0D;
        }
        ItemStack stack = entity.getMainHandItem();
        if (stack == null || stack.isEmpty()) {
            return 0.0D;
        }
        double[] bonus = {0.0D};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.value() == Attributes.ENTITY_INTERACTION_RANGE.value()
                && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                bonus[0] += modifier.amount();
            }
        });
        return Math.max(0.0D, bonus[0]);
    }

    /**
     * MeleeCombatAI uses 2.0 as its base attack distance while CavalryCombatAI multiplies the
     * whole result by 1.2. Epic Colonies' distance conditions only need the raw weapon bonus;
     * this helper returns the scaled bonus for callers that do not multiply afterwards.
     */
    public static double attackDistanceBonus(LivingEntity entity) {
        double bonus = weaponReachBonus(entity);
        if (bonus <= 0.0D || !(entity instanceof AbstractEntityCitizen citizen)) {
            return bonus;
        }
        if (isCavalry(citizen)) {
            return bonus * 1.2D;
        }
        return bonus;
    }

    /**
     * Effective guard hitbox reach: MeleeCombatAI's ground base (2.0) or cavalry base (2.4) plus
     * the weapon bonus. Epic Fight's Collider takes max(model length, entitypatch.getReach), so
     * returning this from getReach makes the hitbox cover the same distance the weapon advertises.
     * Mounted cavalry attack starts use {@link #mountedCavalryAttackReach} instead.
     */
    public static double guardAttackReach(AbstractEntityCitizen citizen) {
        double bonus = weaponReachBonus(citizen);
        return (isCavalry(citizen) ? 2.4D + bonus * 1.2D : 2.0D + bonus);
    }

    /**
     * Attack-start range for mounted cavalry. The long-weapon collider still uses the full
     * {@link #guardAttackReach} reach, but starting mounted attacks while the horse is still far
     * away and moving made the mounted animation whiff repeatedly. Starting at the vanilla cavalry
     * distance lets the horse settle before swinging.
     */
    public static double mountedCavalryAttackReach(AbstractEntityCitizen citizen) {
        return Math.min(guardAttackReach(citizen), MOUNTED_CAVALRY_ATTACK_REACH);
    }

    public static boolean isCavalry(AbstractEntityCitizen citizen) {
        if (citizen == null) {
            return false;
        }
        var data = citizen.getCitizenData();
        return data != null && data.getJob() != null && data.getJob().getJobRegistryEntry() != null
            && "cavalry".equals(data.getJob().getJobRegistryEntry().getKey().getPath());
    }
}
