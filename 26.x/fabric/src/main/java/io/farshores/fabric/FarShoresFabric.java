package io.farshores.fabric;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.current.CurrentSeed;
import io.farshores.deep.Lanternjaw;
import io.farshores.platform.Registrar;
import io.farshores.ship.Deck;
import io.farshores.ship.DeckStep;
import io.farshores.storm.StormReport;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

public class FarShoresFabric implements ModInitializer, Registrar {
	@Override
	public void onInitialize() {
		ModContent.REGISTRIES.forEach(registry -> ModContent.register(registry, this));
		ModContent.attributes(FabricDefaultAttributeRegistry::register);
		SpawnPlacements.register(ModContent.LANTERNJAW, SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Lanternjaw::canSpawn);

		PayloadTypeRegistry.clientboundPlay().register(CurrentSeed.TYPE, CurrentSeed.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StormReport.TYPE, StormReport.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DeckStep.TYPE, DeckStep.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DeckStep.TYPE, DeckStep.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DeckStep.TYPE, (step, context) -> Deck.heard(context.player(), step));

		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> FarShores.joined(listener.getPlayer()));
		ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> FarShores.left(listener.getPlayer()));
		ServerTickEvents.END_LEVEL_TICK.register(FarShores::ticked);
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> FarShores.commands(dispatcher));
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (source.isBuiltin() && key.equals(BuiltInLootTables.FISHING_TREASURE)) {
				table.modifyPools(pool -> pool.add(FarShores.bottleCatch()));
			}
		});
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing) {
		Registry.register((Registry<T>) BuiltInRegistries.REGISTRY.getValueOrThrow((ResourceKey) registry), FarShores.id(name), thing);
	}
}
