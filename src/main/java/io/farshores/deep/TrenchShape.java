package io.farshores.deep;

import java.util.Random;

/**
 * The outline of a trench: a winding rift about 200 blocks long with a wide chamber in the middle. Works
 * from its own numbers alone, never from the blocks already there, so every chunk digs the same trench.
 */
public final class TrenchShape {
	/** From the middle to either end. */
	static final int HALF_LENGTH = 100;
	/** Blocks farther than this from the centre are never touched. */
	static final int REACH = HALF_LENGTH + 14;
	private static final double HALF_WIDTH = 11.5;
	private static final double CHAMBER = 7;

	private final int centerX;
	private final int centerZ;
	private final double cos;
	private final double sin;
	private final int rim;
	private final int bottom;
	private final double[] phase = new double[5];

	/**
	 * @param rim Y of the sea floor at the centre
	 * @param bottom Y of the trench floor at the centre
	 */
	public TrenchShape(int centerX, int centerZ, double angle, int rim, int bottom, long seed) {
		this.centerX = centerX;
		this.centerZ = centerZ;
		this.cos = Math.cos(angle);
		this.sin = Math.sin(angle);
		this.rim = rim;
		this.bottom = bottom;
		Random random = new Random(seed);
		for (int i = 0; i < this.phase.length; i++) {
			this.phase[i] = random.nextDouble() * Math.PI * 2;
		}
	}

	/** How far the middle of the rift wanders sideways, this far along it. Straight through the chamber. */
	private double wander(double along) {
		double steady = Math.min(1, Math.abs(along) / 40);
		return steady * (10 * Math.sin(along / 26 + this.phase[0]) + 4 * Math.sin(along / 11 + this.phase[1]));
	}

	/** A point on the middle line. */
	public int[] onMiddle(double along) {
		double across = this.wander(along);
		return new int[] {
			this.centerX + (int) Math.round(along * this.cos - across * this.sin),
			this.centerZ + (int) Math.round(along * this.sin + across * this.cos)
		};
	}

	/** 0 on the middle line, 1 at the lip, more outside. */
	private double fromMiddle(double along, double across) {
		double ends = 1 - along * along / (HALF_LENGTH * HALF_LENGTH);
		if (ends <= 0) {
			return 9;
		}

		double chamber = CHAMBER * Math.exp(-along * along / 420);
		double width = (HALF_WIDTH + 2.5 * Math.sin(along / 17 + this.phase[2]) + chamber) * Math.sqrt(ends);
		return Math.abs(across - this.wander(along)) / Math.max(width, 0.5);
	}

	/** Y of the highest solid block the trench would leave in this column, or a very high number if it does not reach it. */
	public int floor(int x, int z) {
		double dx = x - this.centerX;
		double dz = z - this.centerZ;
		double along = dx * this.cos + dz * this.sin;
		double across = -dx * this.sin + dz * this.cos;
		double d = this.fromMiddle(along, across);
		if (d >= 1) {
			return Integer.MAX_VALUE;
		}

		// Steep walls with a broad level floor, rising to nothing at either end.
		double wall = Math.min(1, (1 - Math.pow(d, 2.5)) * 1.3);
		double ends = Math.min(1, (1 - Math.abs(along) / HALF_LENGTH) * 3);
		double depth = wall * ends;
		// Ledges part of the way down, and rubble on the floor outside the chamber.
		double ledge = depth < 0.96 ? 0.035 * Math.sin(depth * 34 + this.phase[3] + along / 13) : 0;
		double rubble = Math.abs(along) > 24 ? 1.6 * Math.sin(x * 0.37 + this.phase[4]) * Math.cos(z * 0.33 + this.phase[2]) : 0;
		return (int) Math.round(this.rim - (depth + ledge) * (this.rim - this.bottom) + rubble);
	}
}
