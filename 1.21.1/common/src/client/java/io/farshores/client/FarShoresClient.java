package io.farshores.client;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.current.CurrentSeed;
import io.farshores.storm.Gales;
import io.farshores.storm.SeaClock;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** What each mod loader calls on the player's side. */
public final class FarShoresClient {
	private FarShoresClient() {
	}

	public interface Particles {
		void add(SimpleParticleType type, Function<SpriteSet, ParticleProvider<SimpleParticleType>> provider);
	}

	public interface Layers {
		void add(ModelLayerLocation layer, Supplier<LayerDefinition> shape);
	}

	public interface Renderers {
		<T extends Entity> void add(EntityType<? extends T> type, EntityRendererProvider<T> renderer);

		<T extends BlockEntity> void add(BlockEntityType<? extends T> type, BlockEntityRendererProvider<T> renderer);
	}

	public static void particles(Particles to) {
		to.add(ModContent.CURRENT, CurrentParticle.Provider::new);
		to.add(ModContent.GULL, GullParticle.Provider::new);
		to.add(ModContent.SPRAY, SprayParticle.Provider::new);
	}

	public static void layers(Layers to) {
		to.add(LanternjawModel.LAYER, LanternjawModel::create);
		to.add(HushwhaleModel.LAYER, HushwhaleModel::create);
	}

	public static void renderers(Renderers to) {
		to.add(ModContent.LANTERNJAW, LanternjawRenderer::new);
		to.add(ModContent.HARBORMASTER, HarbormasterRenderer::new);
		to.add(ModContent.HUSHWHALE, HushwhaleRenderer::new);
		to.add(ModContent.GREAT_WAVE, GreatWaveRenderer::new);
		to.add(ModContent.SHIP, ShipRenderer::new);
		to.add(ModContent.LIGHTHOUSE_LAMP_ENTITY, context -> new LighthouseBeamRenderer());
	}

	/** Blocks that can be seen through, wholly or in places. */
	public static void seeThrough(BiConsumer<Block, RenderType> to) {
		to.accept(ModContent.SEA_GLASS, RenderType.translucent());
		to.accept(ModContent.MOONBELL, RenderType.cutout());
		to.accept(ModContent.COLD_LANTERN, RenderType.cutout());
		to.accept(ModContent.LIGHTHOUSE_LAMP, RenderType.cutout());
		to.accept(ModContent.DIVING_BELL, RenderType.cutout());
	}

	/** The needle of the heart compass. The storm glass goes by the number the server writes on it. */
	public static void items() {
		ItemProperties.register(ModContent.HEART_COMPASS, FarShores.id("bound"), (stack, level, holder, seed) -> stack.has(DataComponents.LODESTONE_TRACKER) ? 1 : 0);
		ItemProperties.register(ModContent.HEART_COMPASS, ResourceLocation.withDefaultNamespace("angle"), new CompassItemPropertyFunction((level, stack, holder) -> {
			LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
			return tracker == null ? null : tracker.target().orElse(null);
		}));
	}

	public static void left() {
		CurrentSeed.receive(null);
		Gales.receive(null);
		ClientDeck.reset();
	}

	/** Before each tick of the game. */
	public static void ticking(Minecraft client) {
		if (client.level == null) {
			SeaClock.reset();
		} else if (!client.isPaused() && client.level.tickRateManager().runsNormally()) {
			SeaClock.tick(client.level);
		}
	}

	/** After the world has had its tick, but before the game is done with it. */
	public static void ticked(ClientLevel level) {
		ClientDeck.tick(level);
	}

	/** After each tick of the game. */
	public static void ticked(Minecraft client) {
		CurrentView.tick(client);
		StormSky.tick(client);
		StormSounds.tick(client);
	}
}
