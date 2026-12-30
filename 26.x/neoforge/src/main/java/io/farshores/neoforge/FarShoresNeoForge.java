package io.farshores.neoforge;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.current.CurrentSeed;
import io.farshores.deep.Lanternjaw;
import io.farshores.platform.Registrar;
import io.farshores.ship.Deck;
import io.farshores.ship.DeckStep;
import io.farshores.storm.StormReport;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(FarShores.MOD_ID)
public class FarShoresNeoForge {
	public FarShoresNeoForge(IEventBus mod) {
		mod.addListener(FarShoresNeoForge::register);
		mod.addListener((EntityAttributeCreationEvent event) -> ModContent.attributes((type, attributes) -> event.put(type, attributes.build())));
		mod.addListener((RegisterSpawnPlacementsEvent event) -> event.register(
			ModContent.LANTERNJAW, SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Lanternjaw::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE
		));
		mod.addListener(FarShoresNeoForge::messages);

		NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> FarShores.joined((ServerPlayer) event.getEntity()));
		NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> FarShores.left((ServerPlayer) event.getEntity()));
		NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
			if (event.getLevel() instanceof ServerLevel level) {
				FarShores.ticked(level);
			}
		});
		NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> FarShores.commands(event.getDispatcher()));
		NeoForge.EVENT_BUS.addListener((LootTableLoadEvent event) -> {
			if (event.getName().equals(BuiltInLootTables.FISHING_TREASURE.identifier())) {
				FarShores.addBottleCatch(event.getTable());
			}
		});
	}

	private static void register(RegisterEvent event) {
		ModContent.register(event.getRegistryKey(), new Registrar() {
			@Override
			public <T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing) {
				event.register(registry, FarShores.id(name), () -> thing);
			}
		});
	}

	private static void messages(RegisterPayloadHandlersEvent event) {
		// The other half of these is on the player's side.
		event.registrar("1")
			.playToClient(CurrentSeed.TYPE, CurrentSeed.CODEC)
			.playToClient(StormReport.TYPE, StormReport.CODEC)
			.playBidirectional(DeckStep.TYPE, DeckStep.CODEC, (step, context) -> Deck.heard((ServerPlayer) context.player(), step));
	}
}
