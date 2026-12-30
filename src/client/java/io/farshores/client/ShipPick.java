package io.farshores.client;

import io.farshores.ship.Hull;
import io.farshores.ship.Ship;
import io.farshores.ship.ShipPose;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Finds what of a ship someone is looking at. She is far too long and too crooked for the game's own boxes. */
public final class ShipPick {
	private static final double REACH = 4.5;
	private static final double STEP = 0.06;

	private ShipPick() {
	}

	/** Whatever they were looking at, or the ship if she is in the way. */
	public static HitResult pick(HitResult other, Entity viewer, float partialTicks) {
		Vec3 eye = viewer.getEyePosition(partialTicks);
		double nearest = other.getType() == HitResult.Type.MISS ? REACH : Math.min(REACH, other.getLocation().distanceTo(eye));
		HitResult found = other;
		for (Ship ship : Ship.about(viewer.level())) {
			if (ship.distanceToSqr(viewer) > 14 * 14 || viewer.getVehicle() == ship) {
				continue;
			}

			ShipPose pose = ship.pose(partialTicks);
			Vec3 from = pose.toLocal(eye);
			double hit = cast(from, pose.unturn(viewer.getViewVector(partialTicks)), nearest, ship.isDecked());
			if (hit < nearest) {
				nearest = hit;
				// The game sends the place as an offset from where the ship is, so say it for where she lies now.
				Vec3 at = from.add(pose.unturn(viewer.getViewVector(partialTicks)).scale(hit));
				found = new EntityHitResult(ship, ship.pose().toWorld(at));
			}
		}
		return found;
	}

	private static double cast(Vec3 from, Vec3 way, double reach, boolean decked) {
		for (double off = 0; off < reach; off += STEP) {
			Hull.@Nullable Part part = Hull.at(from.add(way.scale(off)), decked);
			if (part != null) {
				return off;
			}
		}
		return Double.MAX_VALUE;
	}
}
