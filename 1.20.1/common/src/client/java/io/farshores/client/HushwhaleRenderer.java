package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.farshores.FarShores;
import io.farshores.storm.Hushwhale;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class HushwhaleRenderer extends MobRenderer<Hushwhale, HushwhaleModel> {
	private static final ResourceLocation TEXTURE = FarShores.id("textures/entity/hushwhale.png");
	private static final float SCALE = 2.25F;

	HushwhaleRenderer(EntityRendererProvider.Context context) {
		super(context, new HushwhaleModel(context.bakeLayer(HushwhaleModel.LAYER)), 0);
		this.addLayer(new Speckles(this));
	}

	@Override
	public ResourceLocation getTextureLocation(Hushwhale whale) {
		return TEXTURE;
	}

	@Override
	protected void scale(Hushwhale whale, PoseStack poseStack, float partialTick) {
		poseStack.scale(SCALE, SCALE, SCALE);
	}

	@Override
	public boolean shouldRender(Hushwhale whale, Frustum frustum, double x, double y, double z) {
		return whale.shouldRender(x, y, z) && frustum.isVisible(whale.getBoundingBox().inflate(6, 1, 6));
	}

	/** A scatter of faint lights along its back, so that it can be made out from above, in the dark, going round. */
	private static final class Speckles extends RenderLayer<Hushwhale, HushwhaleModel> {
		private static final RenderType LIGHTS = RenderType.eyes(FarShores.id("textures/entity/hushwhale_lights.png"));

		private Speckles(RenderLayerParent<Hushwhale, HushwhaleModel> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack poseStack, MultiBufferSource buffers, int light, Hushwhale whale, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
			if (!whale.isInvisible()) {
				this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(LIGHTS), light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
			}
		}
	}
}
