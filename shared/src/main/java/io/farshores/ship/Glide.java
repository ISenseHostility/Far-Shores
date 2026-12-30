package io.farshores.ship;

/**
 * How long the ship on screen takes to get to where the server last said she is. Usually word comes every tick, with
 * two ticks of way left to go. When it comes late there is less way left, and when two come at once there is more, so
 * the time changes along with it. Starting on the same three ticks each time would make her stumble.
 */
public final class Glide {
	private static final int USUAL = 3;
	private static final int MOST = 5;

	private Glide() {
	}

	/** Ticks to take from now on, if there were this many left when the server's word came. */
	public static int ticks(int left) {
		return left == 0 ? USUAL : Math.min(left + 1, MOST);
	}
}
