package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.farshores.FarShores;
import io.farshores.storm.GreatWave;
import io.farshores.storm.SeaClock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A long ridge of water, drawn from the same shape the boats ride on. */
final class GreatWaveRenderer extends EntityRenderer<GreatWave, GreatWaveRenderer.State> {
	private static final RenderType WATER = RenderTypes.entityCutout(FarShores.id("textures/entity/great_wave.png"));
	private static final RenderType FOAM = RenderTypes.entityCutout(FarShores.id("textures/entity/great_wave_foam.png"));
	private static final int ALONG = 20;
	private static final int ACROSS = 24;
	/** Blocks of crest one width of the texture covers. */
	private static final double TILE = 8;

	static final class State extends EntityRenderState {
		private Vec3 way = Vec3.ZERO;
		private float standing;
		private int color;
	}

	GreatWaveRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(GreatWave wave, State state, float partialTicks) {
		super.extractRenderState(wave, state, partialTicks);
		double time = SeaClock.now(wave.level()) + partialTicks;
		// Where it is follows from the time, not from whatever the last packet said.
		Vec3 crest = wave.crest(time);
		state.x = crest.x;
		state.y = crest.y;
		state.z = crest.z;
		state.way = wave.way();
		state.standing = (float) wave.standing(time);
		int water = wave.level().getBiome(BlockPos.containing(crest)).value().getWaterColor();
		state.color = ARGB.opaque(ARGB.scaleRGB(water, 0.92F));
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.standing > 0.02F) {
			collector.submitCustomGeometry(poseStack, WATER, (pose, buffer) -> mesh(state, pose, buffer, state.color, 0));
			collector.submitCustomGeometry(poseStack, FOAM, (pose, buffer) -> mesh(state, pose, buffer, 0xFFFFFFFF, 0.035));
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
		buffer.addVertex(pose, (float) (x + normal.x * lift), (float) (height - 0.02 + normal.y * lift), (float) (z + normal.z * lift))
			.setColor(color)
			.setUv(u, 1 - v)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(state.lightCoords)
			.setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
	}

	@Override
	protected AABB getBoundingBoxForCulling(GreatWave wave, float partialTicks) {
		return new AABB(wave.position(), wave.position()).inflate(GreatWave.REACH + 4, 6, GreatWave.REACH + 4);
	}
}
