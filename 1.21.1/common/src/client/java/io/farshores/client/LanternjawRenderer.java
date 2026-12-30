package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.farshores.FarShores;
import io.farshores.deep.Lanternjaw;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class LanternjawRenderer extends MobRenderer<Lanternjaw, LanternjawModel> {
	private static final ResourceLocation TEXTURE = FarShores.id("textures/entity/lanternjaw.png");
	private static final float MIDDLE = 0.62F;

	LanternjawRenderer(EntityRendererProvider.Context context) {
		super(context, new LanternjawModel(context.bakeLayer(LanternjawModel.LAYER)), 0);
		this.addLayer(new Glow(this));
	}

	@Override
	public ResourceLocation getTextureLocation(Lanternjaw jaw) {
		return TEXTURE;
	}

	@Override
	protected void setupRotations(Lanternjaw jaw, PoseStack poseStack, float age, float bodyRot, float partialTick, float scale) {
		super.setupRotations(jaw, poseStack, age, bodyRot, partialTick, scale);
		poseStack.translate(0, MIDDLE, 0);
		poseStack.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, jaw.xRotO, jaw.getXRot())));
		poseStack.translate(0, -MIDDLE, 0);
	}

	/** The lure while it is lit; a pair of eyes, just visible, while it is not. */
	private static final class Glow extends RenderLayer<Lanternjaw, LanternjawModel> {
		private static final RenderType LURE = RenderType.eyes(FarShores.id("textures/entity/lanternjaw_lure.png"));
		private static final RenderType EYES = RenderType.eyes(FarShores.id("textures/entity/lanternjaw_eyes.png"));

		private Glow(RenderLayerParent<Lanternjaw, LanternjawModel> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack poseStack, MultiBufferSource buffers, int light, Lanternjaw jaw, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
			if (!jaw.isInvisible()) {
				this.getParentModel().renderToBuffer(poseStack, buffers.getBuffer(jaw.isLit() && jaw.isAlive() ? LURE : EYES), light, OverlayTexture.NO_OVERLAY);
			}
		}
	}
}
