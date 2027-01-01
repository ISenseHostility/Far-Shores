package io.farshores.ship;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where someone stands on a ship. While they have one, the ship moves them. */
public final class Seat {
	public final Ship ship;
	/** On board, not in the world. */
	public Vec3 at;
	/** The place last passed on to everyone else, and how long ago. */
	Vec3 told = Vec3.ZERO;
	int sinceTold = 1000;
	/** For a player on the server: how long since they last said where they are. */
	int silent;
	/** And whether they have said so at all since they were put here. */
	boolean answered;
	/** Has just let go of the wheel, and is about to be put on deck beside it. */
	boolean relieved;
	/** On other people's screens: gliding to the place last heard of. */
	Vec3 bound = Vec3.ZERO;
	int steps;
	/** How far they walked over the deck this tick. */
	public float walked;

	public Seat(Ship ship, Vec3 at) {
		this.ship = ship;
		this.at = at;
	}

	/** Every entity can hold one. */
	public interface Holder {
		@Nullable Seat farshores$seat();

		void farshores$seat(@Nullable Seat seat);
	}

	public static @Nullable Seat of(Entity entity) {
		Seat seat = ((Holder) entity).farshores$seat();
		if (seat != null && seat.ship.isRemoved()) {
			((Holder) entity).farshores$seat(null);
			return null;
		}
		return seat;
	}

	static void set(Entity entity, @Nullable Seat seat) {
		((Holder) entity).farshores$seat(seat);
	}
}
