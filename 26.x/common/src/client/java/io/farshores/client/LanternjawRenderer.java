package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.farshores.FarShores;
import io.farshores.deep.Lanternjaw;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

final class LanternjawRenderer extends MobRenderer<Lanternjaw, LanternjawRenderState, LanternjawModel> {
	private static final Identifier TEXTURE = FarShores.id("textures/entity/lanternjaw.png");
	private static final float MIDDLE = 0.62F;

	LanternjawRenderer(EntityRendererProvider.Context context) {
		super(context, new LanternjawModel(context.bakeLayer(LanternjawModel.LAYER)), 0);
		this.addLayer(new Glow(this));
	}

	@Override
	public Identifier getTextureLocation(LanternjawRenderState state) {
		return TEXTURE;
	}

	@Override
	public LanternjawRenderState createRenderState() {
		return new LanternjawRenderState();
	}

	@Override
	public void extractRenderState(Lanternjaw jaw, LanternjawRenderState state, float partialTick) {
		super.extractRenderState(jaw, state, partialTick);
		state.gape = jaw.gape(partialTick);
		state.lit = jaw.isLit() && jaw.isAlive();
		state.striking = jaw.mood() == Lanternjaw.Mood.STRIKING || jaw.mood() == Lanternjaw.Mood.SLIPPING_AWAY;
	}

	@Override
	protected void setupRotations(LanternjawRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		poseStack.translate(0, MIDDLE, 0);
		poseStack.rotateDegrees(Axis.XP, -state.xRot);
		poseStack.translate(0, -MIDDLE, 0);
	}

	/** The lure while it is lit; a pair of eyes, just visible, while it is not. */
	private static final class Glow extends RenderLayer<LanternjawRenderState, LanternjawModel> {
		private static final RenderType LURE = RenderTypes.eyes(FarShores.id("textures/entity/lanternjaw_lure.png"));
		private static final RenderType EYES = RenderTypes.eyes(FarShores.id("textures/entity/lanternjaw_eyes.png"));

		private Glow(RenderLayerParent<LanternjawRenderState, LanternjawModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, LanternjawRenderState state, float yRot, float xRot) {
			if (!state.isInvisible) {
				collector.order(1).submitModel(this.getParentModel(), state, poseStack, state.lit ? LURE : EYES, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
			}
		}
	}
}
