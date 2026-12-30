package io.farshores.storm;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Lighthouses keep storms off. Every lamp that is loaded is listed here, on both sides. */
public final class Lamps {
	private static final double QUIET = 72;
	private static final double REACH = 104;
	private static final Map<Level, Set<BlockPos>> LIT = new WeakHashMap<>();

	private Lamps() {
	}

	private static Set<BlockPos> in(Level level) {
		synchronized (LIT) {
			return LIT.computeIfAbsent(level, l -> ConcurrentHashMap.newKeySet());
		}
	}

	public static void light(Level level, BlockPos pos) {
		in(level).add(pos.immutable());
	}

	public static void douse(Level level, BlockPos pos) {
		in(level).remove(pos);
	}

	/** 1 in the lee of a lamp, 0 out of its reach. */
	static double shelter(Level level, double x, double z) {
		double nearest = Double.MAX_VALUE;
		for (BlockPos lamp : in(level)) {
			nearest = Math.min(nearest, Math.hypot(lamp.getX() + 0.5 - x, lamp.getZ() + 0.5 - z));
		}

		return 1 - Storm.smooth((nearest - QUIET) / (REACH - QUIET));
	}
}
