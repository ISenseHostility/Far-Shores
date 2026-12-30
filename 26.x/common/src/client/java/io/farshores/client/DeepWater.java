package io.farshores.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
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
		double depth = level.getSeaLevel() - camera.position().y;
		// Asked of the surface, since down here the biome is as likely to be some cave's.
		BlockPos above = BlockPos.containing(camera.position().x, level.getSeaLevel(), camera.position().z);
		if (depth < BEGINS || level.dimension() != Level.OVERWORLD || !level.getBiome(above).is(BiomeTags.IS_OCEAN)) {
			return 0;
		}

		float gloom = (float) Math.min(1, (depth - BEGINS) / (FULL - BEGINS));
		boolean clear = camera.entity() instanceof LivingEntity viewer && (viewer.hasEffect(MobEffects.NIGHT_VISION) || viewer.hasEffect(MobEffects.CONDUIT_POWER));
		return clear ? gloom * 0.4F : gloom;
	}
}
