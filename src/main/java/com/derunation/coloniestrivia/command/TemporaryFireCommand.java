package com.derunation.coloniestrivia.command;

import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.mojang.brigadier.Command;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * TEMPORARY debug helper: /minecoloniest fire fires the employed citizen under the player's
 * crosshair. Scheduled to be removed in the next iteration unless requested otherwise.
 */
public final class TemporaryFireCommand {
    private static final double RANGE = 64.0D;

    private TemporaryFireCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("minecoloniest")
            .then(Commands.literal("fire")
                .requires(source -> source.hasPermission(2))
                .executes(context -> fire(context.getSource()))));
    }

    private static int fire(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("coloniestrivia.command.fire.player_only"));
            return 0;
        }
        AbstractEntityCitizen target = pointedCitizen(player);
        if (target == null) {
            source.sendFailure(Component.translatable("coloniestrivia.command.fire.no_target"));
            return 0;
        }
        ICitizenData data = target.getCitizenData();
        if (data == null) {
            source.sendFailure(Component.translatable("coloniestrivia.command.fire.no_target"));
            return 0;
        }
        IJob<?> job = data.getJob();
        IAssignsJob module = job == null ? null : job.getWorkModule();
        if (module == null || !module.hasAssignedCitizen(data)) {
            source.sendFailure(Component.translatable("coloniestrivia.command.fire.not_employed",
                data.getName()));
            return 0;
        }
        boolean removed = module.removeCitizen(data);
        if (!removed) {
            source.sendFailure(Component.translatable("coloniestrivia.command.fire.failed",
                data.getName()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(
            "coloniestrivia.command.fire.success", data.getName()), false);
        return Command.SINGLE_SUCCESS;
    }

    private static AbstractEntityCitizen pointedCitizen(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 view = player.getViewVector(1.0F).normalize();
        Vec3 end = eye.add(view.scale(RANGE));
        AABB search = player.getBoundingBox().expandTowards(view.scale(RANGE)).inflate(1.5D);
        List<Entity> entities = player.level().getEntities(player, search,
            entity -> entity instanceof AbstractEntityCitizen);
        AbstractEntityCitizen best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : entities) {
            if (!(entity instanceof AbstractEntityCitizen citizen) || !citizen.isAlive()) {
                continue;
            }
            Optional<Vec3> hit = citizen.getBoundingBox().inflate(0.3D).clip(eye, end);
            if (hit.isEmpty()) {
                continue;
            }
            double distance = eye.distanceToSqr(hit.get());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = citizen;
            }
        }
        return best;
    }
}
