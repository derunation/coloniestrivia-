package com.derunation.coloniestrivia.command;

import com.derunation.coloniestrivia.logistics.GuardConsumableService;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Debug command: makes the entity under the crosshair drink a level-I regeneration potion. */
public final class DrinkDebugCommand {
    private static final double REACH = 32.0D;

    private DrinkDebugCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("coloniestrivia")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("debug")
                .then(Commands.literal("drink")
                    .executes(DrinkDebugCommand::execute))));
    }

    private static int execute(CommandContext<CommandSourceStack> context)
        throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        LivingEntity target = targetEntity(player);
        if (target == null) {
            source.sendFailure(Component.translatable(
                "coloniestrivia.command.debug.drink.no_target"));
            return 0;
        }
        if (!GuardConsumableService.startDebugDrink(target)) {
            source.sendFailure(Component.translatable(
                "coloniestrivia.command.debug.drink.busy", target.getDisplayName()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(
            "coloniestrivia.command.debug.drink.started", target.getDisplayName()), true);
        return 1;
    }

    private static LivingEntity targetEntity(ServerPlayer player) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(REACH));
        AABB box = player.getBoundingBox().expandTowards(look.scale(REACH)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
            player.level(), player, eye, end, box, entity -> isTarget(entity, player));
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    private static boolean isTarget(Entity entity, ServerPlayer player) {
        return entity != player && entity instanceof LivingEntity && entity.isAlive()
            && entity.isPickable() && !entity.isSpectator();
    }
}
