package io.farshores;

import com.mojang.brigadier.CommandDispatcher;
import io.farshores.current.CurrentSeed;
import io.farshores.mixin.LootPoolAccess;
import io.farshores.mixin.LootTableAccess;
import io.farshores.platform.Platform;
import io.farshores.ship.Deck;
import io.farshores.storm.StormCommand;
import io.farshores.storm.StormTicker;
import io.farshores.storm.Storms;
import io.farshores.voyage.VoyageTicker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;

/** What each mod loader calls as things happen in the game. */
public final class FarShores {
	public static final String MOD_ID = "farshores";

	private FarShores() {
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	/** Before any world is opened. */
	public static void begin() {
		Storms.RULE = Platform.HERE.gameRule("farshores:storms", true);
	}

	public static void joined(ServerPlayer player) {
		CurrentSeed.tell(player);
		StormTicker.forget(player);
	}

	public static void left(ServerPlayer player) {
		Deck.left(player);
		StormTicker.forget(player);
	}

	/** After each tick of each world. */
	public static void ticked(ServerLevel level) {
		VoyageTicker.tick(level);
		StormTicker.tick(level);
	}

	public static void commands(CommandDispatcher<CommandSourceStack> dispatcher) {
		StormCommand.register(dispatcher);
	}

	/** Goes in with the treasure one can fish up: about one catch in twenty in open water, and half of those become bottles. */
	public static LootPoolEntryContainer.Builder<?> bottleCatch() {
		return LootItem.lootTableItem(ModContent.MESSAGE_BOTTLE).setWeight(6);
	}

	/** Does the same to a finished loot table, for loaders that only hand out those. */
	public static void addBottleCatch(LootTable treasure) {
		LootPoolAccess pool = (LootPoolAccess) ((LootTableAccess) treasure).farshores$pools().getFirst();
		List<LootPoolEntryContainer> entries = new ArrayList<>(pool.farshores$entries());
		entries.add(bottleCatch().build());
		pool.farshores$entries(List.copyOf(entries));
	}
}
