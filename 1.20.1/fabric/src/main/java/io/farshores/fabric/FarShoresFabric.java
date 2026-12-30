package io.farshores.fabric;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.deep.Lanternjaw;
import io.farshores.platform.Registrar;
import io.farshores.ship.Deck;
import io.farshores.ship.DeckStep;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

public class FarShoresFabric implements ModInitializer, Registrar {
	@Override
	public void onInitialize() {
		FarShores.begin();
		ModContent.REGISTRIES.forEach(registry -> ModContent.register(registry, this));
		ModContent.attributes(FabricDefaultAttributeRegistry::register);
		SpawnPlacements.register(ModContent.LANTERNJAW, SpawnPlacements.Type.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Lanternjaw::canSpawn);

		ServerPlayNetworking.registerGlobalReceiver(DeckStep.ID, (server, player, listener, message, answer) -> {
			DeckStep step = DeckStep.read(message);
			server.execute(() -> Deck.heard(player, step));
		});

		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> FarShores.joined(listener.getPlayer()));
		ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> FarShores.left(listener.getPlayer()));
		ServerTickEvents.END_WORLD_TICK.register(FarShores::ticked);
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> FarShores.commands(dispatcher));
		LootTableEvents.MODIFY.register((resources, tables, name, table, source) -> {
			if (source.isBuiltin() && name.equals(BuiltInLootTables.FISHING_TREASURE)) {
				table.modifyPools(pool -> pool.add(FarShores.bottleCatch()));
			}
		});
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing) {
		Registry.register((Registry<T>) BuiltInRegistries.REGISTRY.getOrThrow((ResourceKey) registry), FarShores.id(name), thing);
	}
}
