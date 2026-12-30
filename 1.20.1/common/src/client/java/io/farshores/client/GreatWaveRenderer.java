package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.farshores.FarShores;
import io.farshores.storm.GreatWave;
import io.farshores.storm.SeaClock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A long ridge of water, drawn from the same shape the boats ride on. */
final class GreatWaveRenderer extends EntityRenderer<GreatWave> {
	private static final ResourceLocation TEXTURE = FarShores.id("textures/entity/great_wave.png");
	private static final RenderType WATER = RenderType.entityCutoutNoCull(TEXTURE);
	private static final RenderType FOAM = RenderType.entityCutoutNoCull(FarShores.id("textures/entity/great_wave_foam.png"));
	private static final int ALONG = 20;
	private static final int ACROSS = 24;
	/** Blocks of crest one width of the texture covers. */
	private static final double TILE = 8;

	private static final class State {
		private Vec3 way = Vec3.ZERO;
		private float standing;
		private int color;
		private int lightCoords;
	}

	GreatWaveRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ResourceLocation getTextureLocation(GreatWave wave) {
		return TEXTURE;
	}

	/** Where it is follows from the time, not from whatever the last packet said. */
	@Override
	public Vec3 getRenderOffset(GreatWave wave, float partialTicks) {
		return wave.crest(SeaClock.now(wave.level()) + partialTicks).subtract(wave.getPosition(partialTicks));
	}

	@Override
	public void render(GreatWave wave, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light) {
		double time = SeaClock.now(wave.level()) + partialTicks;
		State state = new State();
		state.way = wave.way();
		state.standing = (float) wave.standing(time);
		state.lightCoords = light;
		int water = wave.level().getBiome(BlockPos.containing(wave.crest(time))).value().getWaterColor();
		state.color = FastColor.ARGB32.color(255, Math.round(FastColor.ARGB32.red(water) * 0.92F), Math.round(FastColor.ARGB32.green(water) * 0.92F), Math.round(FastColor.ARGB32.blue(water) * 0.92F));
		if (state.standing > 0.02F) {
			mesh(state, poseStack.last(), buffers.getBuffer(WATER), state.color, 0);
			mesh(state, poseStack.last(), buffers.getBuffer(FOAM), 0xFFFFFFFF, 0.035);
		}
	}

	private static void mesh(State state, PoseStack.Pose pose, VertexConsumer buffer, int color, double lift) {
		double length = GreatWave.BACK + GreatWave.FACE;
		for (int i = 0; i < ALONG; i++) {
			double a0 = -GreatWave.BACK + length * i / ALONG;
			double a1 = -GreatWave.BACK + length * (i + 1) / ALONG;
			for (int j = 0; j < ACROSS; j++) {
				double c0 = GreatWave.REACH * (2.0 * j / ACROSS - 1);
				double c1 = GreatWave.REACH * (2.0 * (j + 1) / ACROSS - 1);
				if (GreatWave.profile((a0 + a1) / 2, (c0 + c1) / 2) * state.standing < 0.03) {
					continue;
				}

				float u0 = (float) ((c0 + GreatWave.REACH) % TILE / TILE);
				float u1 = u0 + (float) ((c1 - c0) / TILE);
				vertex(state, pose, buffer, color, lift, a0, c0, u0);
				vertex(state, pose, buffer, color, lift, a0, c1, u1);
				vertex(state, pose, buffer, color, lift, a1, c1, u1);
				vertex(state, pose, buffer, color, lift, a1, c0, u0);
			}
		}
	}

	private static void vertex(State state, PoseStack.Pose pose, VertexConsumer buffer, int color, double lift, double along, double across, float u) {
		double height = GreatWave.profile(along, across) * state.standing;
		double slope = (GreatWave.profile(along + 0.2, across) - GreatWave.profile(along - 0.2, across)) * state.standing / 0.4;
		double lean = along + GreatWave.lean(height);
		Vec3 way = state.way;
		double x = way.x * lean - way.z * across;
		double z = way.z * lean + way.x * across;
		Vec3 normal = new Vec3(-way.x * slope, 1, -way.z * slope).normalize();
		float v = (float) ((along + GreatWave.BACK) / (GreatWave.BACK + GreatWave.FACE));
		buffer.vertex(pose.pose(), (float) (x + normal.x * lift), (float) (height - 0.02 + normal.y * lift), (float) (z + normal.z * lift))
			.color(color)
			.uv(u, 1 - v)
			.overlayCoords(OverlayTexture.NO_OVERLAY)
			.uv2(state.lightCoords)
			.normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
	}

	@Override
	public boolean shouldRender(GreatWave wave, Frustum frustum, double x, double y, double z) {
		return wave.shouldRender(x, y, z) && frustum.isVisible(new AABB(wave.position(), wave.position()).inflate(GreatWave.REACH + 4, 6, GreatWave.REACH + 4));
	}
}
