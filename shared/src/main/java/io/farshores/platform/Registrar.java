package io.farshores.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/** Takes the mod's content into the game. Each mod loader has its own way and its own moment for that. */
@FunctionalInterface
public interface Registrar {
	<T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing);
}
