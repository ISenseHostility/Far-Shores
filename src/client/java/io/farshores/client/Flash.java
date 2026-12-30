package io.farshores.client;

import io.farshores.storm.Storm;
import net.minecraft.util.RandomSource;

/**
 * Lightning inside a distant storm, worked out from the storm and the time so that nothing has to be sent.
 *
 * @param begins the tick it starts, or never
 * @param bolt whether it reaches down to the sea or stays in the cloud
 */
record Flash(long begins, double angle, double radius, boolean bolt, long shape) {
	private static final int EVERY = 46;
	private static final int LASTS = 9;

	static Flash of(Storm storm, long time) {
		long slot = Math.floorDiv(time, (long) EVERY);
		RandomSource random = RandomSource.create(storm.id() ^ slot * 0x9E3779B97F4A7C15L);
		random.nextLong();
		long begins = random.nextFloat() < 0.6F ? slot * EVERY + random.nextInt(EVERY - LASTS) : Long.MIN_VALUE;
		return new Flash(begins, random.nextDouble() * Math.PI * 2, 55 + random.nextDouble() * 100, random.nextFloat() < 0.45F, random.nextLong());
	}

	boolean startsAt(long time) {
		return this.begins == time;
	}

	/** 0 to 1, with the stutter lightning has. */
	float brightness(double time) {
		double age = time - this.begins;
		if (this.begins == Long.MIN_VALUE || age < 0 || age >= LASTS) {
			return 0;
		}

		return (float) (age < 1.5 ? 1 : age < 3 ? 0.25 : age < 4.5 ? 0.85 : 0.5 * (1 - (age - 4.5) / (LASTS - 4.5)));
	}
}
