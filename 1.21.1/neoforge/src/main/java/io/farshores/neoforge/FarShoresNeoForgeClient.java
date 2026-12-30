package io.farshores.neoforge;

import io.farshores.FarShores;
import io.farshores.client.ClientDeck;
import io.farshores.client.FarShoresClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = FarShores.MOD_ID, dist = Dist.CLIENT)
public class FarShoresNeoForgeClient {
	public FarShoresNeoForgeClient(IEventBus mod) {
		FarShoresNeoForge.onDeck = step -> ClientDeck.heard(Minecraft.getInstance(), step);

		mod.addListener((RegisterParticleProvidersEvent event) -> FarShoresClient.particles((type, provider) -> event.registerSpriteSet(type, provider::apply)));
		mod.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> FarShoresClient.layers(event::registerLayerDefinition));
		mod.addListener(FarShoresNeoForgeClient::renderers);
		mod.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
			FarShoresClient.items();
			FarShoresClient.seeThrough(ItemBlockRenderTypes::setRenderLayer);
		}));

		NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> FarShoresClient.left());
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> FarShoresClient.ticking(Minecraft.getInstance()));
		NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> FarShoresClient.ticked(Minecraft.getInstance()));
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
