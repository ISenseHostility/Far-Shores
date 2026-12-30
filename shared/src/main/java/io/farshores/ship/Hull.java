package io.farshores.ship;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The shape of the ship, in blocks from the middle of her waterline: x to port, y up, z to the bow.
 * What you see, what you stand on and what runs aground are all taken from here.
 */
public final class Hull {
	/** Half her width at the rail, from stern to stem. */
	public static final double[] STATIONS = {-5.2, -3.45, 1.2, 3.8, 5.4};
	private static final double[] BEAM = {1.35, 1.75, 1.85, 1.25, 0.12};
	/** How high her rail stands above the deck there. */
	private static final double[] BULWARK = {0.92, 0.72, 0.72, 0.86, 1.14};
	public static final double STERN = STATIONS[0];
	public static final double STEM = STATIONS[STATIONS.length - 1];
	public static final double DECK = 0.9;
	public static final double DRAUGHT = 0.65;
	public static final double RAIL = 0.25;
	public static final double HATCH_WIDTH = 0.7;
	public static final double HATCH_AFT = -1.7;
	public static final double HATCH_FORE = -0.4;
	public static final double HATCH_TOP = DECK + 0.3;
	public static final double MAST = 0.9;
	public static final double WHEEL = -3.45;
	/** Where the helmsman stands. */
	public static final Vec3 HELM = new Vec3(0, DECK, -4.2);
	private static final double REACH_ABOVE = 2.4;

	public enum Part {
		HULL, HELM, HATCH, MAST
	}

	private Hull() {
	}

	/** Half her width there, or less than nothing past either end. */
	public static double beam(double z) {
		return z < STERN || z > STEM ? -1 : between(BEAM, z);
	}

	private static double between(double[] values, double z) {
		int i = 1;
		while (z > STATIONS[i]) {
			i++;
		}
		return Mth.lerp((z - STATIONS[i - 1]) / (STATIONS[i] - STATIONS[i - 1]), values[i - 1], values[i]);
	}

	/** The top of the rail, which sweeps up to the bow and a little to the stern. */
	public static double rail(double z) {
		return DECK + between(BULWARK, Math.max(STERN, Math.min(STEM, z)));
	}

	private static boolean onHatch(double x, double z) {
		return Math.abs(x) <= HATCH_WIDTH && z >= HATCH_AFT && z <= HATCH_FORE;
	}

	/** The height of whatever there is to stand on there, or NaN. */
	public static double floor(double x, double z) {
		double beam = beam(z);
		if (Math.abs(x) > beam) {
			return Double.NaN;
		}
		if (onHatch(x, z)) {
			return HATCH_TOP;
		}
		return Math.abs(x) > beam - RAIL || z < STERN + RAIL ? rail(z) : DECK;
	}

	/** Whether someone there is over the deck and near enough to it to go where it goes. */
	public static boolean isOver(Vec3 at) {
		double floor = floor(at.x, at.z);
		return at.y > floor - 0.9 && at.y < floor + REACH_ABOVE;
	}

	/** Whether someone there has just come down on it. */
	public static boolean isOn(Vec3 at) {
		double floor = floor(at.x, at.z);
		return at.y > floor - 0.6 && at.y < floor + 0.08;
	}

	/** Holds someone on board inside the rails, and out of the mast and the wheel. */
	public static Vec3 keepIn(Vec3 at, double radius) {
		double x = at.x;
		double z = at.z;
		if (at.y < rail(z) - 0.06) {
			double inside = RAIL + Math.min(radius, 0.45);
			double foremost = STEM;
			while (beam(foremost) < inside + 0.05) {
				foremost -= 0.05;
			}
			z = Math.max(STERN + inside, Math.min(foremost, z));
			double room = beam(z) - inside;
			x = Math.max(-room, Math.min(room, x));
		}
		Vec3 kept = clear(new Vec3(x, at.y, z), 0, MAST, 0.2 + radius);
		return at.y < DECK + 1.5 ? clear(kept, 0, WHEEL, 0.2 + radius) : kept;
	}

	private static Vec3 clear(Vec3 at, double x, double z, double radius) {
		double dx = at.x - x;
		double dz = at.z - z;
		double off = Math.sqrt(dx * dx + dz * dz);
		if (off >= radius) {
			return at;
		}
		return off < 1.0E-4 ? new Vec3(at.x, at.y, z - radius) : new Vec3(x + dx / off * radius, at.y, z + dz / off * radius);
	}

	/** Moves something in the water out from under her sides. Whoever is nearly as high as the rail may step up on it. */
	public static Vec3 keepOut(Vec3 at, double radius, double height) {
		double beam = beam(Math.max(STERN, Math.min(STEM, at.z)));
		double side = beam + radius - Math.abs(at.x);
		double fore = STEM + radius - at.z;
		double aft = at.z - STERN + radius;
		if (side <= 0 || fore <= 0 || aft <= 0 || at.y + height < -DRAUGHT + 0.1 || at.y > rail(at.z) - 0.58) {
			return at;
		}
		if (floor(at.x, at.z) < rail(at.z) - 0.1 && at.y > DECK - 0.6) {
			// Inside the rails and on the way down to the deck.
			return at;
		}
		if (aft < side && aft < fore) {
			return new Vec3(at.x, at.y, STERN - radius);
		}
		return new Vec3(Math.copySign(beam + radius, at.x), at.y, at.z);
	}

	/** A place on deck near there, clear of everything. */
	public static Vec3 inside(Vec3 at) {
		return keepIn(new Vec3(at.x, DECK, at.z), 0.35);
	}

	/** What of her is at that point, if anything. */
	public static @Nullable Part at(Vec3 at, boolean decked) {
		double side = Math.abs(at.x);
		if (!decked) {
			return at.y > -DRAUGHT && at.y < DECK && side < beam(at.z) ? Part.HULL : null;
		}
		if (side < 0.2 && Math.abs(at.z - MAST) < 0.2 && at.y > DECK && at.y < 8) {
			return Part.MAST;
		}
		if (side < 0.55 && Math.abs(at.z - WHEEL) < 0.2 && at.y > DECK && at.y < DECK + 1.55) {
			return Part.HELM;
		}
		if (onHatch(at.x, at.z) && at.y > DECK - 0.1 && at.y < HATCH_TOP) {
			return Part.HATCH;
		}

		double beam = beam(at.z);
		if (at.y < -DRAUGHT || side > beam) {
			return null;
		}
		return at.y < DECK || at.y < rail(at.z) && (side > beam - RAIL || at.z < STERN + RAIL) ? Part.HULL : null;
	}
}
