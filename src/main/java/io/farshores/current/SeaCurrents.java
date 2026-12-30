package io.farshores.current;

/**
 * Where the ocean currents run. Nothing is stored: a current is a contour line of smooth noise,
 * so the server and every client work out the same map from one number (see {@link CurrentSeed}).
 *
 * <p>Water follows the contour, so lanes are long, unbroken curves. The lines at +LEVEL and -LEVEL
 * run side by side and flow in opposite directions, so every lane has a way back.
 */
public final class SeaCurrents {
	/** Half the width of a lane, in blocks. */
	public static final double HALF_WIDTH = 8.0;
	private static final double SCALE = 1.0 / 560.0;
	private static final double LEVEL = 0.055;
	/** Below this slope the noise is too flat for its contour to make a tidy lane. */
	private static final double MIN_SLOPE = 0.00035;
	private static final double STEP = 0.75;

	private SeaCurrents() {
	}

	/**
	 * @param x        unit flow direction
	 * @param z        unit flow direction
	 * @param inwardX  points from here to the middle of the lane; length 0 (middle) to 1 (edge)
	 * @param inwardZ  see inwardX
	 * @param strength 0 (no current) to 1 (middle of the lane)
	 */
	public record Flow(double x, double z, double inwardX, double inwardZ, double strength) {
		public static final Flow NONE = new Flow(0, 0, 0, 0, 0);

		public boolean isPresent() {
			return this.strength > 0;
		}
	}

	public static Flow at(long seed, double x, double z) {
		double value = noise(seed, x, z);
		// Steepest slope the noise can reach is about 0.006 per block, so this skips most of the sea.
		if (Math.abs(Math.abs(value) - LEVEL) > HALF_WIDTH * 0.007) {
			return Flow.NONE;
		}

		double slopeX = (noise(seed, x + STEP, z) - noise(seed, x - STEP, z)) / (2 * STEP);
		double slopeZ = (noise(seed, x, z + STEP) - noise(seed, x, z - STEP)) / (2 * STEP);
		double slope = Math.sqrt(slopeX * slopeX + slopeZ * slopeZ);
		if (slope < MIN_SLOPE) {
			return Flow.NONE;
		}

		double side = value >= 0 ? 1 : -1;
		double offset = (value - side * LEVEL) / slope;
		double across = Math.abs(offset) / HALF_WIDTH;
		if (across >= 1) {
			return Flow.NONE;
		}

		double normalX = slopeX / slope;
		double normalZ = slopeZ / slope;
		double inward = -offset / HALF_WIDTH;
		double edge = 1 - across * across;
		double fade = Math.min(1, (slope - MIN_SLOPE) / MIN_SLOPE);
		return new Flow(-normalZ * side, normalX * side, normalX * inward, normalZ * inward, edge * fade);
	}

	private static double noise(long seed, double x, double z) {
		return gradientNoise(seed, x * SCALE, z * SCALE) * 0.8 + gradientNoise(seed ^ 0x5DEECE66DL, x * SCALE * 2.3, z * SCALE * 2.3) * 0.2;
	}

	private static double gradientNoise(long seed, double x, double z) {
		long cellX = (long) Math.floor(x);
		long cellZ = (long) Math.floor(z);
		double fx = x - cellX;
		double fz = z - cellZ;
		double u = fade(fx);
		double v = fade(fz);
		double near = lerp(u, corner(seed, cellX, cellZ, fx, fz), corner(seed, cellX + 1, cellZ, fx - 1, fz));
		double far = lerp(u, corner(seed, cellX, cellZ + 1, fx, fz - 1), corner(seed, cellX + 1, cellZ + 1, fx - 1, fz - 1));
		return lerp(v, near, far) * 1.4;
	}

	private static double corner(long seed, long cellX, long cellZ, double dx, double dz) {
		long h = seed + cellX * 0x9E3779B97F4A7C15L + cellZ * 0xC2B2AE3D27D4EB4FL;
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		h ^= h >>> 31;
		double angle = (h >>> 11) * 0x1.0p-53 * Math.PI * 2;
		// StrictMath: Math.sin may differ in the last bit between machines.
		return StrictMath.cos(angle) * dx + StrictMath.sin(angle) * dz;
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	private static double lerp(double t, double a, double b) {
		return a + t * (b - a);
	}
}
