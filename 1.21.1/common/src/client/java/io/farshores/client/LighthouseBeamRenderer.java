package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.farshores.FarShores;
import io.farshores.harbor.LighthouseLampBlockEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Two long soft beams, back to back, going slowly round, and a glow that flares as one of them passes over you. */
public class LighthouseBeamRenderer implements BlockEntityRenderer<LighthouseLampBlockEntity> {
	private static final RenderType BEAM = RenderType.beaconBeam(FarShores.id("textures/entity/lighthouse_beam.png"), true);
	private static final RenderType GLOW = RenderType.beaconBeam(FarShores.id("textures/entity/lighthouse_glow.png"), true);
	private static final int TURN = 20 * 14;
	private static final float LENGTH = 110;
	private static final float NARROW = 0.45F;
	private static final float WIDE = 8;
	/** Drawn in lengths, so that it thins out evenly instead of all at the end. */
	private static final int PARTS = 5;
	private static final int COLOR = 0xFFF2CC;
	private static final int FULL_BRIGHT = 0xF000F0;

	private static final class State {
		private float angle;
		private float strength;
		/** From the lamp to whoever is watching. */
		private Vec3 watcher = Vec3.ZERO;
	}

	@Override
	public void render(LighthouseLampBlockEntity lamp, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
		if (!(lamp.getLevel() instanceof ClientLevel level)) {
			return;
		}

		State state = new State();
		Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
		state.watcher = camera.getPosition().subtract(Vec3.atCenterOf(lamp.getBlockPos()));
		// Each lamp keeps its own time, so two in sight of each other do not march in step.
		int offset = Math.floorMod(lamp.getBlockPos().hashCode(), TURN);
		state.angle = (Math.floorMod(level.getGameTime() + offset, TURN) + partialTicks) * 360 / TURN;
		// Comes up through dusk. Rain and storms darken the sky enough to bring it on by day.
		state.strength = Math.clamp((DeepWater.skyDarken(level) - 2) / 5, 0, 1);
		if (state.strength <= 0) {
			return;
		}

		poseStack.pushPose();
		poseStack.translate(0.5, 0.5, 0.5);
		poseStack.mulPose(Axis.YP.rotationDegrees(state.angle));
		PoseStack.Pose pose = poseStack.last();
		VertexConsumer buffer = buffers.getBuffer(BEAM);
		for (int way = -1; way <= 1; way += 2) {
			for (int part = 0; part < PARTS; part++) {
				float near = part / (float) PARTS;
				float far = (part + 1) / (float) PARTS;
				sheet(pose, buffer, way, near, far, state.strength, true);
				sheet(pose, buffer, way, near, far, state.strength, false);
			}
		}
		poseStack.popPose();
		this.glow(state, poseStack, buffers, camera);
	}

	private void glow(State state, PoseStack poseStack, MultiBufferSource buffers, Camera camera) {
		double across = state.watcher.horizontalDistance();
		if (across < 6) {
			return;
		}

		double turn = Math.toRadians(state.angle);
		double facing = Math.abs(state.watcher.x * Math.cos(turn) - state.watcher.z * Math.sin(turn)) / across;
		float flare = (float) Math.pow(facing, 90) * state.strength;
		float size = 1.5F + 5 * flare;
		int color = FastColor.ARGB32.color((int) (state.strength * 90 + 150 * flare), COLOR);
		Vec3 nearer = state.watcher.normalize().scale(1.6);
		poseStack.pushPose();
		poseStack.translate(0.5 + nearer.x, 0.5 + nearer.y, 0.5 + nearer.z);
		poseStack.mulPose(camera.rotation());
		PoseStack.Pose pose = poseStack.last();
		VertexConsumer buffer = buffers.getBuffer(GLOW);
		for (int i = 0; i < 8; i++) {
			// Both faces, like the beams.
			int corner = i < 4 ? i : 7 - i;
			float u = corner == 1 || corner == 2 ? 1 : 0;
			float v = corner >= 2 ? 1 : 0;
			buffer.addVertex(pose, (u * 2 - 1) * size, (v * 2 - 1) * size, 0)
				.setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
		}
		poseStack.popPose();
	}

	/** One flat length of the beam, lying level or standing on edge, seen from either side. */
	private static void sheet(PoseStack.Pose pose, VertexConsumer buffer, int way, float near, float far, float strength, boolean level) {
		float a = NARROW + (WIDE - NARROW) * near;
		float b = NARROW + (WIDE - NARROW) * far;
		float[][] corners = {{near, -a, 0}, {far, -b, 0}, {far, b, 1}, {near, a, 1}};
		for (int side = 0; side < 2; side++) {
			for (int i = 0; i < 4; i++) {
				float[] corner = corners[side == 0 ? i : 3 - i];
				float fade = (1 - corner[0]) * (1 - corner[0]);
				float x = way * (0.4F + corner[0] * LENGTH);
				buffer.addVertex(pose, x, level ? 0 : corner[1], level ? corner[1] : 0)
					.setColor(FastColor.ARGB32.color((int) (135 * fade * strength), COLOR))
					.setUv(corner[2], corner[0])
					.setOverlay(OverlayTexture.NO_OVERLAY)
					.setLight(FULL_BRIGHT)
					.setNormal(pose, 0, 1, 0);
			}
		}
	}

	@Override
	public boolean shouldRenderOffScreen(LighthouseLampBlockEntity lamp) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16;
	}

	/** The same for NeoForge, which asks the renderer. */
	public AABB getRenderBoundingBox(LighthouseLampBlockEntity lamp) {
		return lamp.getRenderBoundingBox();
	}
}
