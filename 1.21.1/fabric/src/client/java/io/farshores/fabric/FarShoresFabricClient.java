package io.farshores.fabric;

import io.farshores.client.ClientDeck;
import io.farshores.client.FarShoresClient;
import io.farshores.current.CurrentSeed;
import io.farshores.ship.DeckStep;
import io.farshores.storm.Gales;
import io.farshores.storm.StormReport;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class FarShoresFabricClient implements ClientModInitializer, FarShoresClient.Renderers {
	@Override
	public void onInitializeClient() {
		FarShoresClient.particles((type, provider) -> ParticleFactoryRegistry.getInstance().register(type, provider::apply));
		FarShoresClient.layers((layer, shape) -> EntityModelLayerRegistry.registerModelLayer(layer, shape::get));
		FarShoresClient.renderers(this);
		FarShoresClient.items();
		FarShoresClient.seeThrough(BlockRenderLayerMap.INSTANCE::putBlock);

		ClientPlayNetworking.registerGlobalReceiver(CurrentSeed.TYPE, (seed, context) -> CurrentSeed.receive(seed));
		ClientPlayNetworking.registerGlobalReceiver(StormReport.TYPE, (report, context) -> Gales.receive(report.storms()));
		ClientPlayNetworking.registerGlobalReceiver(DeckStep.TYPE, (step, context) -> ClientDeck.heard(context.client(), step));

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> FarShoresClient.left());
		ClientTickEvents.START_CLIENT_TICK.register(FarShoresClient::ticking);
		ClientTickEvents.END_CLIENT_TICK.register(client -> FarShoresClient.ticked(client));
	}

	@Override
	public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
		EntityRendererRegistry.register(type, renderer);
	}

	@Override
	public <T extends BlockEntity> void add(BlockEntityType<? extends T> type, BlockEntityRendererProvider<T> renderer) {
		BlockEntityRenderers.register(type, renderer);
	}
}
