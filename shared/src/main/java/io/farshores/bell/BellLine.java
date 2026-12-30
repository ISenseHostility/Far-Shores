package io.farshores.bell;

import io.farshores.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Lowers a bell and its rope through a column of water, and hauls them back up. */
public final class BellLine {
	public static final int MAX_DEPTH = 72;
	/** The bell hangs this far above the sea floor, leaving room to stand with your head inside. */
	private static final int CLEARANCE = 3;

	private BellLine() {
	}

	public enum Result {
		LOWERED, TOO_SHALLOW, BLOCKED
	}

	public static Result lower(Level level, BlockPos waterPos) {
		BlockPos surface = waterPos;
		while (isOpenWater(level, surface.above())) {
			surface = surface.above();
		}

		if (!level.getBlockState(surface.above()).canBeReplaced() && !level.getBlockState(surface.above()).isAir()) {
			return Result.BLOCKED;
		}

		int depth = 0;
		while (depth < MAX_DEPTH + CLEARANCE && isOpenWater(level, surface.below(depth))) {
			depth++;
		}

		// In very deep water the bell simply stops at the end of its rope.
		int drop = Math.min(depth - CLEARANCE, MAX_DEPTH);
		if (drop < 2) {
			return Result.TOO_SHALLOW;
		}

		// Bottom up, so every piece has something to hold on to when it is placed.
		level.setBlock(surface.below(drop), ModContent.DIVING_BELL.defaultBlockState(), Block.UPDATE_ALL);
		for (int i = drop - 1; i >= 0; i--) {
			level.setBlock(surface.below(i), ModContent.BELL_ROPE.defaultBlockState().setValue(BellRopeBlock.FLOAT, i == 0), Block.UPDATE_ALL);
		}

		return Result.LOWERED;
	}

	/** Removes the whole line from any block on it. Returns false if there was no bell on the end. */
	public static boolean haulUp(Level level, BlockPos pos) {
		BlockPos bell = pos;
		while (level.getBlockState(bell).is(ModContent.BELL_ROPE)) {
			bell = bell.below();
		}

		if (!level.getBlockState(bell).is(ModContent.DIVING_BELL)) {
			return false;
		}

		BlockPos top = bell;
		while (level.getBlockState(top.above()).is(ModContent.BELL_ROPE)) {
			top = top.above();
		}

		for (BlockPos at = top; at.getY() >= bell.getY(); at = at.below()) {
			level.setBlock(at, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		}

		return true;
	}

	/** Water, or something that only grows in it (kelp, seagrass) and can be pushed aside. */
	private static boolean isOpenWater(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getFluidState().is(FluidTags.WATER) && state.getFluidState().isSource() && state.getCollisionShape(level, pos).isEmpty()
			&& !state.is(ModContent.BELL_ROPE);
	}
}
