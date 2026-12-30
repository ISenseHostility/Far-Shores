package io.farshores.neoforge;

import io.farshores.FarShores;
import io.farshores.client.ClientDeck;
import io.farshores.client.FarShoresClient;
import io.farshores.current.CurrentSeed;
import io.farshores.ship.DeckStep;
import io.farshores.storm.Gales;
import io.farshores.storm.StormReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(value = FarShores.MOD_ID, dist = Dist.CLIENT)
public class FarShoresNeoForgeClient {
	public FarShoresNeoForgeClient(IEventBus mod) {
		mod.addListener(FarShoresNeoForgeClient::register);
		mod.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> FarShoresClient.layers(event::registerLayerDefinition));
		mod.addListener((RegisterClientPayloadHandlersEvent event) -> {
			event.register(CurrentSeed.TYPE, (seed, context) -> CurrentSeed.receive(seed));
			event.register(StormReport.TYPE, (report, context) -> Gales.receive(report.storms()));
			event.register(DeckStep.TYPE, (step, context) -> ClientDeck.heard(Minecraft.getInstance(), step));
		});

		NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> FarShoresClient.left());
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> FarShoresClient.ticking(Minecraft.getInstance()));
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> FarShoresClient.ticked(Minecraft.getInstance()));
	}

	/** Renderers go by the names of what they draw. */
	private static void register(RegisterEvent event) {
		if (event.getRegistryKey().equals(ClientRegistries.PARTICLE_PROVIDER)) {
			FarShoresClient.particles((type, provider) -> event.register(
				ClientRegistries.PARTICLE_PROVIDER, BuiltInRegistries.PARTICLE_TYPE.getKey(type), () -> ParticleResources.instantiateSpriteParticleRegistration(type, provider::apply)
			));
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
