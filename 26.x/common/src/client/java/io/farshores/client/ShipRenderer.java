package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.farshores.FarShores;
import io.farshores.ship.Breeze;
import io.farshores.ship.Hull;
import io.farshores.ship.Seat;
import io.farshores.ship.Ship;
import io.farshores.ship.ShipPose;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.CommonColors;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class ShipRenderer extends EntityRenderer<Ship, ShipRenderer.State> {
	private static final RenderType SHEET = RenderTypes.entityCutoutCull(FarShores.id("textures/entity/ship.png"));
	private static final double NAME_WIDTH = 1.9;

	private final Font font;

	static final class State extends EntityRenderState {
		ShipPose pose;
		final ShipModel.Look look = new ShipModel.Look();
		@Nullable String name;
	}

	ShipRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.font = context.getFont();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Ship ship, State state, float partialTicks) {
		super.extractRenderState(ship, state, partialTicks);
		ShipPose pose = ship.pose(partialTicks);
		state.pose = pose;
		state.x = pose.x;
		state.y = pose.y;
		state.z = pose.z;
		state.look.seenFrom(Math.sqrt(state.distanceToCameraSq));
		state.look.planked = ship.planked();
		state.look.mast = ship.masted();
		state.look.wool = ship.canvassed();
		state.look.hullTone = ARGB.opaque(ship.hullTone());
		state.look.sparTone = ARGB.opaque(ship.sparTone());
		int dye = ARGB.opaque(CommonColors.TEXTURE_TINT_COLORS.pick(ship.sailColor()));
		// Dyed canvas, not paint.
		state.look.sailTone = ARGB.srgbLerp(0.18F, dye, 0xFFF4EAD2);
		state.look.pennantTone = switch (ship.sailColor()) {
			case WHITE, LIGHT_GRAY -> 0xFFB7443A;
			default -> dye;
		};
		state.look.hold = ship.hasHold();
		state.look.lamp = ship.hasLamp();
		state.look.hoisted = Mth.lerp(partialTicks, ship.hoistedBefore, ship.hoisted);
		state.look.swing = Mth.lerp(partialTicks, ship.swingBefore, ship.swing);
		state.look.wheel = Mth.lerp(partialTicks, ship.wheelBefore, ship.wheel);
		state.look.time = ship.tickCount + partialTicks;
		Vec3 wind = Breeze.at(ship.level(), pose.x, pose.z);
		Vec3 aboard = new ShipPose(0, 0, 0, pose.yaw, 0, 0).unturn(wind);
		state.look.wind = aboard.normalize();
		// How far abaft her bow the wind comes from decides whether the sail fills or shakes.
		float fills = (float) Math.clamp((state.look.wind.z + 0.95) / 0.6, 0, 1);
		state.look.belly = (0.25F + 0.75F * fills) * (float) Math.min(1.3, wind.length()) * (0.94F + 0.06F * Mth.sin(state.look.time * 0.07F));
		state.look.luff = 1 - fills;
		state.name = ship.isDecked() && ship.hasCustomName() ? ship.getCustomName().getString() : null;
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.mulPose(state.pose.matrix());
		collector.submitCustomGeometry(poseStack, SHEET, (pose, buffer) -> new ShipModel(state.look, new ShipMesh(pose, buffer, state.lightCoords, state.look.lamp)).draw());
		if (state.name != null) {
			this.name(state, poseStack, collector);
		}
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	/** Painted across her stern. */
	private void name(State state, PoseStack poseStack, SubmitNodeCollector collector) {
		int width = this.font.width(state.name);
		float scale = (float) Math.min(0.036, NAME_WIDTH / Math.max(1, width));
		poseStack.pushPose();
		poseStack.translate(0, (Hull.DECK + Hull.rail(Hull.STERN)) / 2 - 0.02, Hull.STERN - 0.012);
		poseStack.rotateDegrees(Axis.YP, 180);
		poseStack.scale(scale, -scale, scale);
		boolean dark = ARGB.red(state.look.hullTone) * 3 + ARGB.green(state.look.hullTone) * 6 + ARGB.blue(state.look.hullTone) > 1500;
		collector.submitText(
			poseStack, -width / 2F, -4, net.minecraft.network.chat.Component.literal(state.name).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, state.look.lamp ? ShipMesh.lit(state.lightCoords, new Vec3(0, 1.3, Hull.STERN)) : state.lightCoords, dark ? 0xFF2B2018 : 0xFFF0E2BC, 0, 0
		);
		poseStack.popPose();
	}

	public static int byLanternlight(int light, Entity entity) {
		Ship ship = Ship.under(entity);
		if (ship == null || !ship.hasLamp()) {
			return light;
		}
		Seat seat = Seat.of(entity);
		return ShipMesh.lit(light, (seat == null ? Hull.HELM : seat.at).add(0, entity.getBbHeight() * 0.6, 0));
	}

	@Override
	protected boolean shouldShowName(Ship ship, double distance) {
		return false;
	}

	@Override
	protected AABB getBoundingBoxForCulling(Ship ship, float partialTicks) {
		ShipPose pose = ship.pose(partialTicks);
		return new AABB(pose.x - 8, pose.y - 2, pose.z - 8, pose.x + 8, pose.y + 11, pose.z + 8);
	}
}
