package io.farshores.client;

import io.farshores.storm.Gales;
import io.farshores.storm.GreatWave;
import io.farshores.storm.SeaClock;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;

/** How a boat sits on the water: its tilt in degrees, and how far it is held up where the water curves under it. */
public record BoatRock(float pitch, float roll, float rise) {
	public static final RenderStateDataKey<BoatRock> KEY = RenderStateDataKey.create(() -> "farshores:boat_rock");
	public static final BoatRock STILL = new BoatRock(0, 0, 0);
	/** Half a boat's length: how far fore and aft the slope of the water is taken. */
	private static final double REACH = 0.9;

	public static BoatRock of(AbstractBoat boat, float partialTick) {
		if (Gales.known(boat.level()).isEmpty()) {
			return STILL;
		}

		double time = SeaClock.now(boat.level()) + partialTick;
		double strength = Gales.at(boat.level(), boat.getX(), boat.getZ()).strength();
		// Every boat keeps its own time.
		double swell = time * 0.09 + boat.getId();
		double pitch = strength * (5.5 * Math.sin(swell) + 2.5 * Math.sin(swell * 1.9 + 1));
		double roll = strength * (6.5 * Math.sin(swell * 0.77 + 2) + 2 * Math.sin(swell * 2.3));

		double rise = 0;
		Vec3 at = boat.getPosition(partialTick);
		double height = GreatWave.heightAt(boat.level(), time, at.x, at.z);
		if (height > 0.05) {
			Vec3 ahead = boat.getForward().multiply(1, 0, 1).normalize().scale(REACH);
			double bow = GreatWave.heightAt(boat.level(), time, at.x + ahead.x, at.z + ahead.z);
			double stern = GreatWave.heightAt(boat.level(), time, at.x - ahead.x, at.z - ahead.z);
			double fore = bow - stern;
			// At the foot of a wave both ends would dig in.
			rise = Math.clamp(((bow + stern) / 2 - height) * 1.7, 0, 0.3);
			double side = GreatWave.heightAt(boat.level(), time, at.x - ahead.z, at.z + ahead.x) - GreatWave.heightAt(boat.level(), time, at.x + ahead.z, at.z - ahead.x);
			pitch = pitch * 0.3 + Math.toDegrees(Math.atan2(fore, REACH * 2));
			roll = roll * 0.3 + Math.toDegrees(Math.atan2(side, REACH * 2));
		}

		return new BoatRock((float) pitch, (float) roll, (float) rise);
	}
}
