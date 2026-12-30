package io.farshores.storm;

import net.minecraft.world.level.Level;

/**
 * The time the waves go by. On a client the game's own clock is set right by the server about once a second, a
 * tick or more at a jump, and a wave that follows it jumps along, out from under the boats on it. This one
 * is brought round gently instead.
 */
public final class SeaClock {
	/** Farther out than this is a new world, or a stall, and not worth easing. */
	private static final double LOST = 30;
	/** Only ever used by the client's own thread. */
	private static double client = Double.NaN;

	private SeaClock() {
	}

	/** The tick that is being worked out, or was last. Whatever moves in it should end up where the water is at one more. */
	public static double now(Level level) {
		return level.isClientSide() && !Double.isNaN(client) ? client : level.getGameTime();
	}

	/** At the start of each of the client's ticks. */
	public static void tick(Level level) {
		// The level itself has yet to count this one.
		double right = level.getGameTime() + 1;
		double off = right - (client + 1);
		client = Double.isNaN(client) || Math.abs(off) > LOST ? right : client + 1 + Math.max(-0.2, Math.min(0.2, off * 0.08));
	}

	public static void reset() {
		client = Double.NaN;
	}
}
