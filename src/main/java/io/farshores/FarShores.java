package io.farshores;

import io.farshores.current.CurrentSeed;
import io.farshores.deep.Trenches;
import io.farshores.harbor.Harbors;
import io.farshores.island.Islands;
import io.farshores.ship.Deck;
import io.farshores.storm.StormCommand;
import io.farshores.storm.StormTicker;
import io.farshores.voyage.VoyageTicker;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.entries.LootItem;

public class FarShores implements ModInitializer {
	public static final String MOD_ID = "farshores";

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModContent.init();
		Islands.init();
		Trenches.init();
		Harbors.init();
		CurrentSeed.init();
		StormTicker.init();
		Deck.init();
		ServerTickEvents.END_LEVEL_TICK.register(VoyageTicker::tick);
		ServerTickEvents.END_LEVEL_TICK.register(StormTicker::tick);
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> StormCommand.register(dispatcher));

		// Treasure is about one catch in twenty in open water; half of those become bottles.
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (source.isBuiltin() && key.equals(BuiltInLootTables.FISHING_TREASURE)) {
				table.modifyPools(pool -> pool.add(LootItem.lootTableItem(ModContent.MESSAGE_BOTTLE).setWeight(6)));
			}
		});
	}
}
