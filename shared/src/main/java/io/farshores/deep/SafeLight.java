package io.farshores.deep;

import io.farshores.ModContent;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The lights a lanternjaw will not come near: a diving bell, and a cold lantern, which it takes for a rival. */
public final class SafeLight {
	public static final double BELL_REACH = 9;
	public static final int LANTERN_REACH = 5;
	/** Bells report in as they tick, so there is no need to search the sea for them. */
	private static final Map<Level, Map<BlockPos, Long>> BELLS = new WeakHashMap<>();

	private SafeLight() {
	}

	public static void bellTicked(Level level, BlockPos pos) {
		BELLS.computeIfAbsent(level, l -> new HashMap<>()).put(pos.immutable(), level.getGameTime());
	}

	public static boolean bellWithin(Level level, Vec3 point, double reach) {
		return BELLS.getOrDefault(level, Map.of()).keySet().stream().anyMatch(bell -> bell.closerToCenterThan(point, reach));
	}

	/** The middle of a safe light close to this point, or null. */
	public static @Nullable Vec3 near(Level level, Vec3 point) {
		Map<BlockPos, Long> bells = BELLS.get(level);
		if (bells != null) {
			long now = level.getGameTime();
			bells.values().removeIf(last -> now - last > 40 || now < last);
			for (BlockPos bell : bells.keySet()) {
				if (bell.closerToCenterThan(point, BELL_REACH)) {
					return Vec3.atCenterOf(bell);
				}
			}
		}

		BlockPos middle = BlockPos.containing(point);
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-LANTERN_REACH, -LANTERN_REACH, -LANTERN_REACH), middle.offset(LANTERN_REACH, LANTERN_REACH, LANTERN_REACH))) {
			if (level.getBlockState(pos).is(ModContent.COLD_LANTERN)) {
				return Vec3.atCenterOf(pos);
			}
		}

		return null;
	}
}
