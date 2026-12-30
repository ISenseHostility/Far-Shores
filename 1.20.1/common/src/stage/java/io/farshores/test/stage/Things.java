package io.farshores.test.stage;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapDecoration;

/** What is written on items, as this version of the game writes it. */
public final class Things {
	public record Mark(MapDecoration.Type type, double x, double z) {
	}

	private Things() {
	}

	public static <T> T last(List<T> all) {
		return all.get(all.size() - 1);
	}

	public static List<String> lore(ItemStack stack) {
		CompoundTag display = stack.getTagElement("display");
		return display == null ? List.of() : display.getList("Lore", Tag.TAG_STRING).stream().map(line -> Component.Serializer.fromJson(line.getAsString()).getString()).toList();
	}

	public static List<Mark> marks(ItemStack map) {
		ListTag marks = map.hasTag() ? map.getTag().getList("Decorations", Tag.TAG_COMPOUND) : new ListTag();
		return marks.stream().map(CompoundTag.class::cast).map(mark -> new Mark(MapDecoration.Type.byIcon(mark.getByte("type")), mark.getDouble("x"), mark.getDouble("z"))).toList();
	}
}
