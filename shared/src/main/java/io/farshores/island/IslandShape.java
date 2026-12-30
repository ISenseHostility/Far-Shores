package io.farshores.island;

/** The outline and height of one island, as pure functions of position so every chunk agrees on them. */
public final class IslandShape {
	/** How far the underwater slope reaches past the shoreline. */
	public static final int SKIRT = 30;
	private final int centerX;
	private final int centerZ;
	private final int radius;
	private final IslandKind kind;
	private final double[] phase = new double[4];

	public IslandShape(int centerX, int centerZ, int radius, IslandKind kind, long seed) {
		this.centerX = centerX;
		this.centerZ = centerZ;
		this.radius = radius;
		this.kind = kind;
		java.util.Random random = new java.util.Random(seed);
		for (int i = 0; i < this.phase.length; i++) {
			this.phase[i] = random.nextDouble() * Math.PI * 2;
		}
	}

	/** 0 in the middle, 1 on the shoreline, more under water. Bays and points come from the angle terms. */
	public double fromCenter(int x, int z) {
		double dx = x - this.centerX;
		double dz = z - this.centerZ;
		double angle = Math.atan2(dz, dx);
		double shore = this.radius * (1 + 0.14 * Math.sin(2 * angle + this.phase[0]) + 0.08 * Math.sin(3 * angle + this.phase[1]) + 0.05 * Math.sin(5 * angle + this.phase[2]));
		return Math.sqrt(dx * dx + dz * dz) / shore;
	}

	/** Height of the ground relative to sea level. Negative is under water. */
	public double height(int x, int z) {
		double t = this.fromCenter(x, z);
		double bumps = 0.35 * Math.sin(x * 0.45 + this.phase[2]) * Math.cos(z * 0.4 + this.phase[3]);
		if (t < 1) {
			// The middle is level, so there is somewhere to put a camp, a shrine or a ring of stones.
			double level = Math.max(t, this.kind.plateau);
			double rise = 1 - level * level;
			return rise * this.kind.peak * (0.75 + 0.25 * rise) + (t < this.kind.plateau ? 0 : bumps * rise + ragged(x, z) * 0.35);
		}

		double out = (t - 1) * this.radius;
		// Shoals and gullies, growing with depth, so the slope does not look like a flight of steps.
		double shoals = Math.sin(x * 0.19 + this.phase[3]) * Math.cos(z * 0.17 + this.phase[2]) + 0.6 * Math.sin((x - z) * 0.31 + this.phase[2]);
		double rough = Math.min(1, out / 8);
		return -0.45 * out - 0.016 * out * out + bumps * 0.5 - 0.6 + rough * (shoals * 1.6 + ragged(x, z) * 0.9);
	}

	/** Between -0.5 and 0.5, unrelated from one column to the next. */
	private static double ragged(int x, int z) {
		int h = x * 73428767 ^ z * 912931;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 255) / 255.0 - 0.5;
	}

	/** Y of the highest solid block, given the Y of the highest layer of sea water. */
	public int top(int x, int z, int seaTop) {
		return seaTop + (int) Math.floor(this.height(x, z) + 0.5);
	}
}
