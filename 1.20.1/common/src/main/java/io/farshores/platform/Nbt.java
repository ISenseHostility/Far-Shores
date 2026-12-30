package io.farshores.platform;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

/** Reading and writing tags without minding what is missing. */
public final class Nbt {
	private Nbt() {
	}

	public static <T> void store(CompoundTag tag, String key, Codec<T> codec, T value) {
		codec.encodeStart(NbtOps.INSTANCE, value).result().ifPresent(written -> tag.put(key, written));
	}

	public static <T> Optional<T> read(CompoundTag tag, String key, Codec<T> codec) {
		return tag.contains(key) ? codec.parse(NbtOps.INSTANCE, tag.get(key)).result() : Optional.empty();
	}

	public static int intOr(CompoundTag tag, String key, int otherwise) {
		return tag.contains(key, CompoundTag.TAG_ANY_NUMERIC) ? tag.getInt(key) : otherwise;
	}

	public static long longOr(CompoundTag tag, String key, long otherwise) {
		return tag.contains(key, CompoundTag.TAG_ANY_NUMERIC) ? tag.getLong(key) : otherwise;
	}

	public static float floatOr(CompoundTag tag, String key, float otherwise) {
		return tag.contains(key, CompoundTag.TAG_ANY_NUMERIC) ? tag.getFloat(key) : otherwise;
	}

	public static double doubleOr(CompoundTag tag, String key, double otherwise) {
		return tag.contains(key, CompoundTag.TAG_ANY_NUMERIC) ? tag.getDouble(key) : otherwise;
	}
}
