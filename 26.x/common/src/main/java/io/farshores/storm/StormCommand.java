package io.farshores.storm;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.farshores.voyage.Logbook;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** For seeing a storm without waiting for one: /farshores storm, storm where, storm clear. */
public final class StormCommand {
	private static final double AHEAD = 330;

	private StormCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
			Commands.literal("farshores")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(
					Commands.literal("storm")
						.executes(StormCommand::call)
						.then(Commands.literal("where").executes(StormCommand::where))
						.then(Commands.literal("clear").executes(StormCommand::clear))
				)
		);
	}

	/** Raises one ahead of whoever asks, far enough off to be seen whole. */
	private static int call(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		CommandSourceStack source = context.getSource();
		ServerLevel level = source.getServer().overworld();
		Vec3 way = Vec3.directionFromRotation(0, source.getRotation().y);
		Vec3 from = source.getPosition();
		Storms.get(level).call(level, from.x + way.x * AHEAD, from.z + way.z * AHEAD);
		StormTicker.lookRound(level);
		source.sendSuccess(() -> Component.translatable("commands.farshores.storm.called", (int) (AHEAD - Storm.EDGE)), true);
		return 1;
	}

	private static int where(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerLevel level = source.getServer().overworld();
		Vec3 from = source.getPosition();
		long time = level.getGameTime();
		var storms = Storms.get(level).within(level, from.x, from.z, Storms.SIGHT * 2);
		storms.forEach(storm -> {
			BlockPos at = BlockPos.containing(storm.x(time), 0, storm.z(time));
			source.sendSuccess(
				() -> Component.translatable(
					"commands.farshores.storm.where",
					(int) storm.distance(time, from.x, from.z), Logbook.bearing(BlockPos.containing(from), at), at.getX(), at.getZ(), (storm.begins() + storm.lasts() - time) / 1200
				),
				false
			);
		});
		if (storms.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("commands.farshores.storm.none"), false);
		}
		return storms.size();
	}

	private static int clear(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		ServerLevel level = source.getServer().overworld();
		int stilled = Storms.get(level).clear(level, source.getPosition().x, source.getPosition().z, Storms.SIGHT * 2);
		StormTicker.lookRound(level);
		source.sendSuccess(() -> Component.translatable("commands.farshores.storm.cleared", stilled), true);
		return stilled;
	}
}
