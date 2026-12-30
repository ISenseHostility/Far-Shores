package io.farshores.forge;

import io.farshores.client.ClientDeck;
import io.farshores.client.FarShoresClient;
import io.farshores.current.CurrentSeed;
import io.farshores.forge.mixin.ParticleResourcesAccess;
import io.farshores.storm.Gales;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.RegisterEvent;

/** The player's side. Never touched on a server. */
final class FarShoresForgeClient {
	private FarShoresForgeClient() {
	}

	static void start(BusGroup mod) {
		Messages.seed = CurrentSeed::receive;
		Messages.storms = report -> Gales.receive(report.storms());
		Messages.step = step -> ClientDeck.heard(Minecraft.getInstance(), step);

		RegisterEvent.getBus(mod).addListener(FarShoresForgeClient::register);
		EntityRenderersEvent.RegisterLayerDefinitions.BUS.addListener(event -> FarShoresClient.layers(event::registerLayerDefinition));
		ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> FarShoresClient.left());
		TickEvent.ClientTickEvent.Pre.BUS.addListener(event -> FarShoresClient.ticking(Minecraft.getInstance()));
		TickEvent.ClientTickEvent.Post.BUS.addListener(event -> FarShoresClient.ticked(Minecraft.getInstance()));
	}

	/** Renderers go by the names of what they draw. */
	private static void register(RegisterEvent event) {
		if (event.getRegistryKey().equals(ClientRegistries.PARTICLE_PROVIDER)) {
			WritableRegistry<ParticleProvider<?>> registry = (WritableRegistry<ParticleProvider<?>>) event.<ParticleProvider<?>>getVanillaRegistry();
			FarShoresClient.particles((type, provider) -> ParticleResourcesAccess.farshores$register(registry, type, provider::apply));
		} else if (event.getRegistryKey().equals(ClientRegistries.ENTITY_RENDERER) || event.getRegistryKey().equals(ClientRegistries.BLOCK_ENTITY_RENDERER)) {
			FarShoresClient.renderers(new FarShoresClient.Renderers() {
				@Override
				public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
					event.register(ClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), () -> renderer);
				}

				@Override
				public <T extends BlockEntity, S extends BlockEntityRenderState> void add(BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> renderer) {
					event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), () -> renderer);
				}
			});
		}
	}
}
