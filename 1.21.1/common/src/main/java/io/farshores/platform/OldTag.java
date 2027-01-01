package io.farshores.platform;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/** In 1.20.1 our items had their writing in a tag. When such a world moves on, the game puts that aside as custom data. */
public final class OldTag {
	private OldTag() {
	}

	/** What is written on this item, wherever it is. */
	public static <T> @Nullable T read(ItemStack stack, DataComponentType<T> type, String key, Codec<T> codec) {
		T written = stack.get(type);
		CustomData old = written == null ? stack.get(DataComponents.CUSTOM_DATA) : null;
		if (old == null) {
			return written;
		}

		CompoundTag tag = old.copyTag();
		return tag.contains(key) ? codec.parse(NbtOps.INSTANCE, tag.get(key)).result().orElse(null) : null;
	}

	/** The same, and from now on it is where it belongs. */
	public static <T> @Nullable T settle(ItemStack stack, DataComponentType<T> type, String key, Codec<T> codec) {
		T written = read(stack, type, key, codec);
		if (written != null && !stack.has(type)) {
			stack.set(type, written);
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(key));
		}
		return written;
	}
}
