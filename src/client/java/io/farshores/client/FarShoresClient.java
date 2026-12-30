package io.farshores.client;

import io.farshores.ModContent;
import io.farshores.current.CurrentSeed;
import io.farshores.ship.DeckStep;
import io.farshores.storm.Gales;
import io.farshores.storm.StormReport;
import io.farshores.storm.SeaClock;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.core.WritableRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class FarShoresClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ParticleProviderRegistry.getInstance().register(ModContent.CURRENT, CurrentParticle.Provider::new);
		ParticleProviderRegistry.getInstance().register(ModContent.GULL, GullParticle.Provider::new);
		ParticleProviderRegistry.getInstance().register(ModContent.SPRAY, SprayParticle.Provider::new);
		ModelLayerRegistry.registerModelLayer(LanternjawModel.LAYER, LanternjawModel::create);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModContent.LANTERNJAW, LanternjawRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModContent.HARBORMASTER, HarbormasterRenderer::new);
		ModelLayerRegistry.registerModelLayer(HushwhaleModel.LAYER, HushwhaleModel::create);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModContent.HUSHWHALE, HushwhaleRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModContent.GREAT_WAVE, GreatWaveRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModContent.SHIP, ShipRenderer::new);
		BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, ModContent.LIGHTHOUSE_LAMP_ENTITY, context -> new LighthouseBeamRenderer());
		ClientPlayNetworking.registerGlobalReceiver(CurrentSeed.TYPE, (payload, context) -> CurrentSeed.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(StormReport.TYPE, (payload, context) -> Gales.receive(payload.storms()));
		ClientPlayNetworking.registerGlobalReceiver(DeckStep.TYPE, (payload, context) -> ClientDeck.heard(context.client(), payload));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
			CurrentSeed.receive(null);
			Gales.receive(null);
			ClientDeck.reset();
		});
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.level == null) {
				SeaClock.reset();
			} else if (!client.isPaused() && client.level.tickRateManager().runsNormally()) {
				SeaClock.tick(client.level);
			}
		});
		ClientTickEvents.END_LEVEL_TICK.register(ClientDeck::tick);
		ClientTickEvents.END_CLIENT_TICK.register(CurrentView::tick);
		ClientTickEvents.END_CLIENT_TICK.register(StormSky::tick);
		ClientTickEvents.END_CLIENT_TICK.register(StormSounds::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(StormView::draw);
	}
}
