package io.farshores.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** Ocean water loses its blue with depth, which the game does not do on its own. */
public final class DeepWater {
	private static final double BEGINS = 34;
	private static final double FULL = 78;

	private DeepWater() {
	}

	/** 0 near the surface, 1 at the bottom of a trench. */
	public static float gloom(ClientLevel level, Camera camera) {
		double depth = level.getSeaLevel() - camera.getPosition().y;
		// Asked of the surface, since down here the biome is as likely to be some cave's.
		BlockPos above = BlockPos.containing(camera.getPosition().x, level.getSeaLevel(), camera.getPosition().z);
		if (depth < BEGINS || level.dimension() != Level.OVERWORLD || !level.getBiome(above).is(BiomeTags.IS_OCEAN)) {
			return 0;
		}

		float gloom = (float) Math.min(1, (depth - BEGINS) / (FULL - BEGINS));
		boolean clear = camera.getEntity() instanceof LivingEntity viewer && (viewer.hasEffect(MobEffects.NIGHT_VISION) || viewer.hasEffect(MobEffects.CONDUIT_POWER));
		return clear ? gloom * 0.4F : gloom;
	}

	/** How dark the sky is, from 0 to 11, as the server has it. The game does not keep this up to date on the player's side. */
	static float skyDarken(ClientLevel level) {
		double rain = 1 - level.getRainLevel(1) * 5 / 16.0;
		double thunder = 1 - level.getThunderLevel(1) * 5 / 16.0;
		double day = 0.5 + 2 * Mth.clamp(Mth.cos(level.getTimeOfDay(1) * Mth.TWO_PI), -0.25, 0.25);
		return (float) ((1 - day * rain * thunder) * 11);
	}
}
