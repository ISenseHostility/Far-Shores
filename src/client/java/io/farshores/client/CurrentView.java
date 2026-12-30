package io.farshores.client;

import io.farshores.ModContent;
import io.farshores.current.CurrentRider;
import io.farshores.current.SeaCurrents;
import io.farshores.ship.Ship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;

/** Draws the currents near the camera as streaks sliding along the surface. */
final class CurrentView {
	private static final int RANGE = 56;
	private static final int TRIES = 70;

	private CurrentView() {
	}

	/** What a conch raises: streaks running up from astern and past the bow. */
	private static void followingSea(Minecraft client, ClientLevel level) {
		Entity boat = client.player.getVehicle();
		if (!(boat instanceof AbstractBoat && boat.isInWater() || boat instanceof Ship) || !client.player.hasEffect(ModContent.FOLLOWING_SEA)) {
			return;
		}

		Vec3 ahead = boat.getForward().multiply(1, 0, 1).normalize();
		RandomSource random = level.getRandom();
		for (int i = 0; i < 3; i++) {
			double along = random.nextDouble() * 18 - 8;
			double across = (random.nextBoolean() ? 1 : -1) * ((boat instanceof Ship ? 2.6 : 1.2) + random.nextDouble() * 3.5);
			double x = boat.getX() + ahead.x * along - ahead.z * across;
			double z = boat.getZ() + ahead.z * along + ahead.x * across;
			BlockPos pos = BlockPos.containing(x, boat.getY() + 0.1, z);
			if (level.getFluidState(pos).is(FluidTags.WATER) && level.isEmptyBlock(pos.above())) {
				level.addParticle(ModContent.CURRENT, x, pos.getY() + 0.91, z, ahead.x * 0.85, 0, ahead.z * 0.85);
			}
		}
	}

	static void tick(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null || client.player == null || client.isPaused()) {
			return;
		}

		followingSea(client, level);
		int surface = level.getSeaLevel() - 1;
		Vec3 eye = client.player.getEyePosition();
		if (Math.abs(eye.y - surface) > 48) {
			return;
		}

		int tries = switch (client.options.particles().get()) {
			case ALL -> TRIES;
			case DECREASED -> TRIES / 2;
			case MINIMAL -> TRIES / 6;
		};
		RandomSource random = level.getRandom();
		for (int i = 0; i < tries; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			// Not square-rooted: streaks are denser close by, where they matter.
			double distance = random.nextDouble() * RANGE;
			double x = eye.x + Math.cos(angle) * distance;
			double z = eye.z + Math.sin(angle) * distance;
			SeaCurrents.Flow flow = CurrentRider.flowAt(level, x, surface, z);
			if (flow.strength() < random.nextDouble() * 0.6) {
				continue;
			}

			BlockPos pos = BlockPos.containing(x, surface, z);
			if (level.getFluidState(pos).is(FluidTags.WATER) && level.isEmptyBlock(pos.above())) {
				double speed = 0.12 + 0.22 * flow.strength();
				level.addParticle(ModContent.CURRENT, x, surface + 0.91, z, flow.x() * speed, 0, flow.z() * speed);
			}
		}
	}
}
