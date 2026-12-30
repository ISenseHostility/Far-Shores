package io.farshores.fabric;

import io.farshores.client.ClientDeck;
import io.farshores.client.FarShoresClient;
import io.farshores.current.CurrentSeed;
import io.farshores.ship.DeckStep;
import io.farshores.storm.Gales;
import io.farshores.storm.StormReport;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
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

		hear(CurrentSeed.ID, CurrentSeed::read, (client, seed) -> CurrentSeed.receive(seed));
		hear(StormReport.ID, StormReport::read, (client, report) -> Gales.receive(report.storms()));
		hear(DeckStep.ID, DeckStep::read, ClientDeck::heard);

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> FarShoresClient.left());
		ClientTickEvents.START_CLIENT_TICK.register(FarShoresClient::ticking);
		ClientTickEvents.END_CLIENT_TICK.register(client -> FarShoresClient.ticked(client));
	}

	private static <M> void hear(ResourceLocation id, Function<FriendlyByteBuf, M> reader, BiConsumer<Minecraft, M> listener) {
		ClientPlayNetworking.registerGlobalReceiver(id, (client, connection, from, answer) -> {
			M message = reader.apply(from);
			client.execute(() -> listener.accept(client, message));
		});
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
