package io.farshores.forge;

import io.farshores.client.ClientDeck;
import io.farshores.client.FarShoresClient;
import io.farshores.current.CurrentSeed;
import io.farshores.storm.Gales;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** The player's side. Never touched on a server. */
final class FarShoresForgeClient {
	private FarShoresForgeClient() {
	}

	static void start(IEventBus mod) {
		Messages.seed = CurrentSeed::receive;
		Messages.storms = report -> Gales.receive(report.storms());
		Messages.step = step -> ClientDeck.heard(Minecraft.getInstance(), step);

		mod.addListener((RegisterParticleProvidersEvent event) -> FarShoresClient.particles((type, provider) -> event.registerSpriteSet(type, provider::apply)));
		mod.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> FarShoresClient.layers(event::registerLayerDefinition));
		mod.addListener(FarShoresForgeClient::renderers);
		mod.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
			FarShoresClient.items();
			FarShoresClient.seeThrough(ItemBlockRenderTypes::setRenderLayer);
		}));

		MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> FarShoresClient.left());
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Pre event) -> FarShoresClient.ticking(Minecraft.getInstance()));
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post event) -> FarShoresClient.ticked(Minecraft.getInstance()));
	}

	private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		FarShoresClient.renderers(new FarShoresClient.Renderers() {
			@Override
			public <T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer) {
				event.registerEntityRenderer(type, renderer);
			}

			@Override
			public <T extends BlockEntity> void add(BlockEntityType<? extends T> type, BlockEntityRendererProvider<T> renderer) {
				event.registerBlockEntityRenderer(type, renderer);
			}
		});
	}
}
