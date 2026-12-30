package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.farshores.FarShores;
import io.farshores.storm.Hushwhale;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

final class HushwhaleRenderer extends MobRenderer<Hushwhale, HushwhaleRenderState, HushwhaleModel> {
	private static final Identifier TEXTURE = FarShores.id("textures/entity/hushwhale.png");
	private static final float SCALE = 2.25F;

	HushwhaleRenderer(EntityRendererProvider.Context context) {
		super(context, new HushwhaleModel(context.bakeLayer(HushwhaleModel.LAYER)), 0);
		this.addLayer(new Speckles(this));
	}

	@Override
	public Identifier getTextureLocation(HushwhaleRenderState state) {
		return TEXTURE;
	}

	@Override
	public HushwhaleRenderState createRenderState() {
		return new HushwhaleRenderState();
	}

	@Override
	public void extractRenderState(Hushwhale whale, HushwhaleRenderState state, float partialTick) {
		super.extractRenderState(whale, state, partialTick);
		state.resting = whale.isResting();
	}

	@Override
	protected void scale(HushwhaleRenderState state, PoseStack poseStack) {
		poseStack.scale(SCALE, SCALE, SCALE);
	}

	@Override
	protected AABB getBoundingBoxForCulling(Hushwhale whale, float partialTicks) {
		return whale.getInterpolatedBoundingBox(partialTicks).inflate(6, 1, 6);
	}

	/** A scatter of faint lights along its back, so that it can be made out from above, in the dark, going round. */
	private static final class Speckles extends RenderLayer<HushwhaleRenderState, HushwhaleModel> {
		private static final RenderType LIGHTS = RenderTypes.eyes(FarShores.id("textures/entity/hushwhale_lights.png"));

		private Speckles(RenderLayerParent<HushwhaleRenderState, HushwhaleModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, HushwhaleRenderState state, float yRot, float xRot) {
			if (!state.isInvisible) {
				collector.order(1).submitModel(this.getParentModel(), state, poseStack, LIGHTS, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			}
		}
	}
}
