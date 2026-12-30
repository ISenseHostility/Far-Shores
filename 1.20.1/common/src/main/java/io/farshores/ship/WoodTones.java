package io.farshores.ship;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/** What color a hull or a mast comes out, by the wood that went into it. */
final class WoodTones {
	private static final Map<String, Integer> TONES = Map.ofEntries(
		Map.entry("oak", 0xBC975A), Map.entry("spruce", 0x846138), Map.entry("birch", 0xDFCB8C), Map.entry("jungle", 0xBA855D), Map.entry("acacia", 0xC3683A), Map.entry("dark_oak", 0x4D3217), Map.entry("mangrove", 0x883F38),
		Map.entry("cherry", 0xFFCEC8), Map.entry("bamboo", 0xE0C95D), Map.entry("crimson", 0x753851), Map.entry("warped", 0x327973), Map.entry("pale_oak", 0xFFFCFB), Map.entry("poplar", 0xAD9F93), Map.entry("driftwood", 0xE7DECD)
	);

	private WoodTones() {
	}

	static int of(ResourceLocation wood) {
		String name = wood.getPath().replaceFirst("^stripped_", "").replaceFirst("_(planks|log|wood|stem|hyphae|block)$", "");
		Integer tone = TONES.get(name);
		if (tone != null) {
			return tone;
		}

		// Wood from some other mod: whatever color a map would show it in.
		Block block = BuiltInRegistries.BLOCK.get(wood);
		return block.defaultMapColor().col;
	}
}
