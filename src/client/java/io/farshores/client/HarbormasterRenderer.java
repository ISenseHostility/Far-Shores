package io.farshores.client;

import io.farshores.FarShores;
import io.farshores.harbor.Harbormaster;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;

final class HarbormasterRenderer extends MobRenderer<Harbormaster, VillagerRenderState, VillagerModel> {
	private static final Identifier TEXTURE = FarShores.id("textures/entity/harbormaster.png");

	HarbormasterRenderer(EntityRendererProvider.Context context) {
		super(context, new VillagerModel(context.bakeLayer(ModelLayers.WANDERING_TRADER)), 0.5F);
	}

	@Override
	public Identifier getTextureLocation(VillagerRenderState state) {
		return TEXTURE;
	}

	@Override
	public VillagerRenderState createRenderState() {
		return new VillagerRenderState();
	}
}
