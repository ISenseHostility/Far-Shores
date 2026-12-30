package io.farshores.client;

import io.farshores.ModContent;
import io.farshores.storm.Gales;
import io.farshores.storm.Storm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** How much of a storm is over the camera, eased so that weather comes on rather than switching on. */
public final class StormSky {
	private static final float PACE = 0.02F;
	private static final int SPRAYS = 22;
	private static final int STREAKS = 11;
	private static float strength;
	private static float oldStrength;
	/** How much of the horizon is storm, eased: all of it in the eye, none of it from outside. */
	private static float enclosed;
	/** How dark the sky is, eased; 0 at noon and 1 at midnight. */
	private static float night;

	private StormSky() {
	}

	/** Read by the sky, the rain and the fog, for the client's own level only. */
	public static float strength(float partialTick) {
		return Mth.lerp(partialTick, oldStrength, strength);
	}

	static float night() {
		return night;
	}

	/** The colour of a horizon made of rain. */
	public static void tintFog(Vector3f fog) {
		if (enclosed > 0) {
			float light = 1 - 0.86F * night;
			fog.x = Mth.lerp(enclosed * 0.85F, fog.x, 0.27F * light);
			fog.y = Mth.lerp(enclosed * 0.85F, fog.y, 0.31F * light);
			fog.z = Mth.lerp(enclosed * 0.85F, fog.z, 0.36F * light);
		}
	}

	static void reset() {
		enclosed = 0;
		strength = 0;
		oldStrength = 0;
	}

	static void tick(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null || client.player == null) {
			reset();
			return;
		}
		if (client.isPaused()) {
			return;
		}

		Entity viewer = client.getCameraEntity() == null ? client.player : client.getCameraEntity();
		Gales.Gale gale = client.player.hasEffect(ModContent.STILLNESS) ? Gales.Gale.NONE : Gales.at(level, viewer.getX(), viewer.getZ());
		oldStrength = strength;
		strength = Mth.approach(strength, (float) gale.strength(), PACE);
		Storm nearest = Gales.nearest(level, viewer.getX(), viewer.getZ());
		long time = level.getGameTime();
		double around = nearest == null ? 0 : nearest.vigor(time) * Math.clamp((Storm.EDGE - nearest.distance(time, viewer.getX(), viewer.getZ())) / 80, 0, 1);
		enclosed = Mth.approach(enclosed, (float) around, PACE);
		night = Mth.approach(night, DeepWater.skyDarken(level) / 11F, 0.01F);
		if (gale.strength() > 0.1) {
			blow(client, level, viewer.getEyePosition(), gale);
		}
	}

	/** Water flying past, and the sea itself drawn out into streaks. */
	private static void blow(Minecraft client, ClientLevel level, Vec3 eye, Gales.Gale gale) {
		int surface = level.getSeaLevel() - 1;
		if (Math.abs(eye.y - surface) > 32) {
			return;
		}

		double amount = gale.strength() * switch (client.options.particles().get()) {
			case ALL -> 1;
			case DECREASED -> 0.5;
			case MINIMAL -> 0.15;
		};
		RandomSource random = level.getRandom();
		Vec3 wind = gale.wind();
		for (int i = 0; i < SPRAYS * amount; i++) {
			// Started upwind, so that it blows past instead of away.
			double x = eye.x + (random.nextDouble() * 2 - 1) * 16 - wind.x * 7;
			double z = eye.z + (random.nextDouble() * 2 - 1) * 16 - wind.z * 7;
			double y = surface + 1 + random.nextDouble() * random.nextDouble() * 9;
			if (level.isEmptyBlock(BlockPos.containing(x, y, z)) && level.canSeeSky(BlockPos.containing(x, y, z))) {
				double speed = 0.75 + random.nextDouble() * 0.5;
				level.addParticle(ModContent.SPRAY, x, y, z, wind.x * speed, -0.02, wind.z * speed);
			}
		}
		for (int i = 0; i < STREAKS * amount; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double far = 4 + random.nextDouble() * 34;
			double x = eye.x + Math.cos(angle) * far;
			double z = eye.z + Math.sin(angle) * far;
			BlockPos pos = BlockPos.containing(x, surface, z);
			if (level.getFluidState(pos).is(FluidTags.WATER) && level.isEmptyBlock(pos.above())) {
				double speed = 0.2 + random.nextDouble() * 0.15;
				level.addParticle(ModContent.CURRENT, x, surface + 0.91, z, wind.x * speed, 0, wind.z * speed);
			}
		}
	}
}
