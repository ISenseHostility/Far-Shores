package io.farshores.fabric;

import io.farshores.client.ClientDeck;
import io.farshores.client.FarShoresClient;
import io.farshores.current.CurrentSeed;
import io.farshores.ship.DeckStep;
import io.farshores.storm.Gales;
import io.farshores.storm.StormReport;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.WritableRegistry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class FarShoresFabricClient implements ClientModInitializer, FarShoresClient.Renderers {
	@Override
	public void onInitializeClient() {
		FarShoresClient.particles((type, provider) -> ParticleProviderRegistry.getInstance().register(type, provider::apply));
		FarShoresClient.layers((layer, shape) -> ModelLayerRegistry.registerModelLayer(layer, shape::get));
		FarShoresClient.renderers(this);

		ClientPlayNetworking.registerGlobalReceiver(CurrentSeed.TYPE, (seed, context) -> CurrentSeed.receive(seed));
		ClientPlayNetworking.registerGlobalReceiver(StormReport.TYPE, (report, context) -> Gales.receive(report.storms()));
		ClientPlayNetworking.registerGlobalReceiver(DeckStep.TYPE, (step, context) -> ClientDeck.heard(context.client(), step));

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> FarShoresClient.left());
		ClientTickEvents.START_CLIENT_TICK.register(FarShoresClient::ticking);
		ClientTickEvents.END_CLIENT_TICK.register(client -> FarShoresClient.ticked(client));
	}

	@Override
	public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
		EntityRenderers.register((WritableRegistry<EntityRendererProvider<?>>) BuiltInClientRegistries.ENTITY_RENDERER, type, renderer);
	}

	@Override
	public <T extends BlockEntity, S extends BlockEntityRenderState> void add(BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> renderer) {
		BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, type, renderer);
	}
}
