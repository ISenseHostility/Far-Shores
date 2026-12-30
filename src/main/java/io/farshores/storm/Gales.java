package io.farshores.storm;

import io.farshores.ModContent;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What the weather is doing at one spot, asked the same way on either side. */
public final class Gales {
	/** Added to a boat each tick; about 4 blocks a second once it has built up. */
	private static final double PUSH = 0.02;
	/** Rowing into the wind is slower, never impossible. */
	private static final double HEADWIND = 0.35;

	/** What the server last reported. Null until then, so there are no storms on servers without the mod. */
	private static volatile @Nullable List<Storm> received;

	private Gales() {
	}

	/** @param strength 0 to 1, after lighthouses have had their say */
	public record Gale(@Nullable Storm storm, double strength, Vec3 wind) {
		public static final Gale NONE = new Gale(null, 0, Vec3.ZERO);
	}

	public static void receive(@Nullable List<Storm> storms) {
		received = storms;
	}

	public static List<Storm> known(Level level) {
		if (level.dimension() != Level.OVERWORLD) {
			return List.of();
		}
		if (level instanceof ServerLevel serverLevel) {
			return Storms.get(serverLevel).near();
		}

		List<Storm> storms = received;
		return storms == null ? List.of() : storms;
	}

	public static Gale at(Level level, double x, double z) {
		Gale strongest = Gale.NONE;
		long time = level.getGameTime();
		for (Storm storm : known(level)) {
			double strength = storm.isBlowing(time) ? storm.strength(time, x, z) : 0;
			if (strength > strongest.strength) {
				strongest = new Gale(storm, strength, storm.wind(time, x, z));
			}
		}
		if (strongest.storm == null) {
			return strongest;
		}

		double shelter = Lamps.shelter(level, x, z);
		return shelter <= 0 ? strongest : new Gale(strongest.storm, strongest.strength * (1 - shelter), strongest.wind);
	}

	/** As felt by someone who may be carrying their own calm. */
	public static Gale around(LivingEntity sailor) {
		return sailor.hasEffect(ModContent.STILLNESS) ? Gale.NONE : at(sailor.level(), sailor.getX(), sailor.getZ());
	}

	/** The storm whose eye this is, if it is one. */
	public static @Nullable Storm eyeAt(Level level, double x, double z) {
		long time = level.getGameTime();
		for (Storm storm : known(level)) {
			if (storm.isBlowing(time) && storm.inEye(time, x, z)) {
				return storm;
			}
		}

		return null;
	}

	public static @Nullable Storm nearest(Level level, double x, double z) {
		long time = level.getGameTime();
		Storm nearest = null;
		for (Storm storm : known(level)) {
			if (storm.isBlowing(time) && (nearest == null || storm.distance(time, x, z) < nearest.distance(time, x, z))) {
				nearest = storm;
			}
		}

		return nearest;
	}

	/** Rain falls in a storm whatever the rest of the sky is doing: tridents and fires go by this. */
	public static boolean rainsAt(Level level, BlockPos pos) {
		return !known(level).isEmpty() && at(level, pos.getX() + 0.5, pos.getZ() + 0.5).strength > 0.2;
	}

	public static Vec3 push(Gale gale, Vec3 heading) {
		double along = heading.dot(gale.wind);
		double help = along >= 0 ? 1 : 1 + along * (1 - HEADWIND);
		return gale.wind.scale(PUSH * gale.strength * help);
	}
}
