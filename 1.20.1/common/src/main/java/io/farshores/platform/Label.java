package io.farshores.platform;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What is written on an item, and a few things that newer versions of the game do by themselves. */
public final class Label {
	private Label() {
	}

	public static void lore(ItemStack stack, List<Component> lines) {
		ListTag lore = new ListTag();
		lines.forEach(line -> lore.add(StringTag.valueOf(Component.Serializer.toJson(line))));
		stack.getOrCreateTagElement(ItemStack.TAG_DISPLAY).put(ItemStack.TAG_LORE, lore);
	}

	public static <T> void put(ItemStack stack, String key, Codec<T> codec, T value) {
		Nbt.store(stack.getOrCreateTag(), key, codec, value);
	}

	public static <T> @Nullable T read(ItemStack stack, String key, Codec<T> codec) {
		CompoundTag tag = stack.getTag();
		return tag != null && tag.contains(key, Tag.TAG_COMPOUND) ? Nbt.read(tag, key, codec).orElse(null) : null;
	}

	/** Takes this many off the stack, unless whoever holds it has no end of them. */
	public static void use(ItemStack stack, int count, Player player) {
		if (!player.getAbilities().instabuild) {
			stack.shrink(count);
		}
	}
}
