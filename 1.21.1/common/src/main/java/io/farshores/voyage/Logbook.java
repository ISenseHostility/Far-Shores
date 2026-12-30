package io.farshores.voyage;

import io.farshores.island.IslandKind;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/** The book left on each island. Its last page gives a real bearing to the sunken cache. */
public final class Logbook {
	private static final int PAGES = 3;
	private static final String[] WINDS = {"east", "south_east", "south", "south_west", "west", "north_west", "north", "north_east"};

	private Logbook() {
	}

	public static ItemStack write(IslandKind kind, BlockPos from, BlockPos cache) {
		String key = "logbook.farshores." + kind.getSerializedName() + ".";
		int paces = (int) Math.round(Math.hypot(cache.getX() - from.getX(), cache.getZ() - from.getZ()));
		List<Filterable<Component>> pages = IntStream.rangeClosed(1, PAGES)
			.<Filterable<Component>>mapToObj(page -> Filterable.passThrough(
				page < PAGES ? Component.translatable(key + page) : Component.translatable(key + page, paces, bearing(from, cache))
			))
			.toList();
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Logbook"), "?", 3, pages, true));
		book.set(DataComponents.CUSTOM_NAME, Component.translatable("item.farshores.logbook").withStyle(style -> style.withItalic(false)));
		return book;
	}

	public static Component bearing(BlockPos from, BlockPos to) {
		double angle = Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX());
		return Component.translatable("bearing.farshores." + WINDS[Math.floorMod((int) Math.round(angle / (Math.PI / 4)), 8)]);
	}
}
