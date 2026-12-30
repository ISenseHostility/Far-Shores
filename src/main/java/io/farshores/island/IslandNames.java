package io.farshores.island;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;

/** Every island has a name of its own, the same for everyone, worked out from where it is. */
public final class IslandNames {
	private static final int FIRST = 20;
	private static final int LAST = 14;

	private IslandNames() {
	}

	public static Component of(long seed, ChunkPos pos) {
		long h = seed ^ pos.x() * 341873128712L ^ pos.z() * 132897987541L;
		h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
		h ^= h >>> 33;
		int first = (int) Long.remainderUnsigned(h, FIRST);
		int last = (int) Long.remainderUnsigned(h >>> 24, LAST);
		return Component.translatable("island.farshores.name", Component.translatable("island.farshores.first." + first), Component.translatable("island.farshores.last." + last));
	}
}
