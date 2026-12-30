package io.farshores.voyage;

import io.farshores.island.IslandKind;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The book left on each island. Its last page gives a real bearing to the sunken cache. */
public final class Logbook {
	private static final int PAGES = 3;
	private static final String[] WINDS = {"east", "south_east", "south", "south_west", "west", "north_west", "north", "north_east"};

	private Logbook() {
	}

	public static ItemStack write(IslandKind kind, BlockPos from, BlockPos cache) {
		String key = "logbook.farshores." + kind.getSerializedName() + ".";
		int paces = (int) Math.round(Math.hypot(cache.getX() - from.getX(), cache.getZ() - from.getZ()));
		ListTag pages = new ListTag();
		for (int page = 1; page <= PAGES; page++) {
			Component text = page < PAGES ? Component.translatable(key + page) : Component.translatable(key + page, paces, bearing(from, cache));
			pages.add(StringTag.valueOf(Component.Serializer.toJson(text)));
		}
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		CompoundTag written = book.getOrCreateTag();
		written.putString("title", "Logbook");
		written.putString("author", "?");
		written.putInt("generation", 3);
		written.put("pages", pages);
		written.putBoolean("resolved", true);
		book.setHoverName(Component.translatable("item.farshores.logbook").withStyle(style -> style.withItalic(false)));
		return book;
	}

	public static Component bearing(BlockPos from, BlockPos to) {
		double angle = Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX());
		return Component.translatable("bearing.farshores." + WINDS[Math.floorMod((int) Math.round(angle / (Math.PI / 4)), 8)]);
	}
}
