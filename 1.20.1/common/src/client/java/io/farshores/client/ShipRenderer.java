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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.jspecify.annotations.Nullable;

public final class ShipRenderer extends EntityRenderer<Ship> {
	private static final ResourceLocation TEXTURE = FarShores.id("textures/entity/ship.png");
	private static final RenderType SHEET = RenderType.entityCutout(TEXTURE);
	private static final double NAME_WIDTH = 1.9;

	private final Font font;

	static final class State {
		int lightCoords;
		ShipPose pose;
		final ShipModel.Look look = new ShipModel.Look();
		@Nullable String name;
	}

	ShipRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.font = context.getFont();
	}

	@Override
	public ResourceLocation getTextureLocation(Ship ship) {
		return TEXTURE;
	}

	@Override
	public Vec3 getRenderOffset(Ship ship, float partialTicks) {
		ShipPose pose = ship.pose(partialTicks);
		return new Vec3(pose.x, pose.y, pose.z).subtract(ship.getPosition(partialTicks));
	}

	private static State look(Ship ship, float partialTicks, int light) {
		State state = new State();
		state.lightCoords = light;
		ShipPose pose = ship.pose(partialTicks);
		state.pose = pose;
		state.look.planked = ship.planked();
		state.look.mast = ship.masted();
		state.look.wool = ship.canvassed();
		state.look.hullTone = 0xFF000000 | ship.hullTone();
		state.look.sparTone = 0xFF000000 | ship.sparTone();
		int dye = dye(ship.sailColor().getTextureDiffuseColors());
		// Dyed canvas, not paint.
		state.look.sailTone = FastColor.ARGB32.lerp(0.18F, dye, 0xFFF4EAD2);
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
		float fills = (float) Mth.clamp((state.look.wind.z + 0.95) / 0.6, 0, 1);
		state.look.belly = (0.25F + 0.75F * fills) * (float) Math.min(1.3, wind.length()) * (0.94F + 0.06F * Mth.sin(state.look.time * 0.07F));
		state.look.luff = 1 - fills;
		state.name = ship.isDecked() && ship.hasCustomName() ? ship.getCustomName().getString() : null;
		return state;
	}

	@Override
	public void render(Ship ship, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light) {
		State state = look(ship, partialTicks, light);
		state.look.seenFrom(Math.sqrt(this.entityRenderDispatcher.distanceToSqr(ship)));
		poseStack.pushPose();
		poseStack.last().pose().mul(state.pose.matrix());
		poseStack.last().normal().mul(new Matrix3f(state.pose.matrix()));
		new ShipModel(state.look, new ShipMesh(poseStack.last(), buffers.getBuffer(SHEET), light, state.look.lamp)).draw();
		if (state.name != null) {
			this.name(state, poseStack, buffers);
		}
		poseStack.popPose();
		super.render(ship, yaw, partialTicks, poseStack, buffers, light);
	}

	private static int dye(float[] color) {
		return FastColor.ARGB32.color(255, (int) (color[0] * 255), (int) (color[1] * 255), (int) (color[2] * 255));
	}

	/** Painted across her stern. */
	private void name(State state, PoseStack poseStack, MultiBufferSource buffers) {
		int width = this.font.width(state.name);
		float scale = (float) Math.min(0.036, NAME_WIDTH / Math.max(1, width));
		poseStack.pushPose();
		poseStack.translate(0, (Hull.DECK + Hull.rail(Hull.STERN)) / 2 - 0.02, Hull.STERN - 0.012);
		poseStack.mulPose(Axis.YP.rotationDegrees(180));
		poseStack.scale(scale, -scale, scale);
		boolean dark = FastColor.ARGB32.red(state.look.hullTone) * 3 + FastColor.ARGB32.green(state.look.hullTone) * 6 + FastColor.ARGB32.blue(state.look.hullTone) > 1500;
		int light = state.look.lamp ? ShipMesh.lit(state.lightCoords, new Vec3(0, 1.3, Hull.STERN)) : state.lightCoords;
		this.font.drawInBatch(state.name, -width / 2F, -4, dark ? 0xFF2B2018 : 0xFFF0E2BC, false, poseStack.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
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
	protected boolean shouldShowName(Ship ship) {
		return false;
	}

	@Override
	public boolean shouldRender(Ship ship, Frustum frustum, double x, double y, double z) {
		ShipPose pose = ship.pose();
		return ship.shouldRender(x, y, z) && frustum.isVisible(new AABB(pose.x - 8, pose.y - 2, pose.z - 8, pose.x + 8, pose.y + 11, pose.z + 8));
	}
}
