package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.farshores.FarShores;
import io.farshores.harbor.Harbormaster;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

final class HarbormasterRenderer extends MobRenderer<Harbormaster, VillagerModel<Harbormaster>> {
	private static final ResourceLocation TEXTURE = FarShores.id("textures/entity/harbormaster.png");
	/** As the game draws its villagers. */
	private static final float SCALE = 0.9375F;

	HarbormasterRenderer(EntityRendererProvider.Context context) {
		super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.WANDERING_TRADER)), 0.5F);
	}

	@Override
	public ResourceLocation getTextureLocation(Harbormaster harbormaster) {
		return TEXTURE;
	}

	@Override
	protected void scale(Harbormaster harbormaster, PoseStack poseStack, float partialTick) {
		poseStack.scale(SCALE, SCALE, SCALE);
	}
}
