package io.farshores.current;

import io.farshores.storm.Gales;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class CurrentRider {
	/** Boats keep 90% of their speed each tick, so this adds about 9 blocks a second to a boat's own 8. */
	private static final double PUSH = 0.045;
	/** A light pull to the middle, so a lane carries you round its bends. */
	private static final double CENTERING = 0.009;
	/** Rowing against a current is slower, never impossible. */
	private static final double HEADWIND = 0.25;

	private CurrentRider() {
	}

	public static SeaCurrents.Flow flowAt(Level level, double x, double y, double z) {
		if (level.dimension() != Level.OVERWORLD) {
			return SeaCurrents.Flow.NONE;
		}

		OptionalLong seed = CurrentSeed.of(level);
		if (seed.isEmpty()) {
			return SeaCurrents.Flow.NONE;
		}

		SeaCurrents.Flow flow = SeaCurrents.at(seed.getAsLong(), x, z);
		// Nothing moves in the eye of a storm.
		return flow.isPresent() && Gales.eyeAt(level, x, z) == null && level.getBiome(BlockPos.containing(x, y, z)).is(BiomeTags.IS_OCEAN) ? flow : SeaCurrents.Flow.NONE;
	}

	/** The sea a conch raises: as strong as a current, but it goes where the bow points. */
	public static Vec3 followingSea(Vec3 heading) {
		return heading.scale(PUSH);
	}

	public static Vec3 push(SeaCurrents.Flow flow, Vec3 heading) {
		double along = heading.x * flow.x() + heading.z * flow.z();
		double help = along >= 0 ? 1 : 1 + along * (1 - HEADWIND);
		double push = PUSH * flow.strength() * help;
		double pull = CENTERING * help;
		return new Vec3(flow.x() * push + flow.inwardX() * pull, 0, flow.z() * push + flow.inwardZ() * pull);
	}
}
