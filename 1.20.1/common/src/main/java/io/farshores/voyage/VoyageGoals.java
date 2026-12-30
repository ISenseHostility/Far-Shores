package io.farshores.voyage;

import io.farshores.FarShores;
import net.minecraft.advancements.Advancement;
import net.minecraft.server.level.ServerPlayer;

public final class VoyageGoals {
	private VoyageGoals() {
	}

	/** Awards one of this mod's advancements. They use a single criterion called "done" that only code can meet. */
	public static void award(ServerPlayer player, String name) {
		Advancement advancement = player.level().getServer().getAdvancements().getAdvancement(FarShores.id("voyage/" + name));
		if (advancement != null) {
			player.getAdvancements().award(advancement, "done");
		}
	}

	public static boolean has(ServerPlayer player, String name) {
		Advancement advancement = player.level().getServer().getAdvancements().getAdvancement(FarShores.id("voyage/" + name));
		return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
	}
}
