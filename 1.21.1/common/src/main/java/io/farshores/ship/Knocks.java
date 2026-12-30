package io.farshores.ship;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** The game's own sounds of working with wood and cloth, by name. */
public final class Knocks {
	public static final SoundEvent WOOD_PLACE = of("wood.place");
	public static final SoundEvent WOOD_HIT = of("wood.hit");
	public static final SoundEvent WOOD_BREAK = of("wood.break");
	public static final SoundEvent WOOD_STEP = of("wood.step");
	public static final SoundEvent WOOL_PLACE = of("wool.place");
	public static final SoundEvent LANTERN_PLACE = of("lantern.place");

	private Knocks() {
	}

	private static SoundEvent of(String name) {
		return SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace("block." + name));
	}
}
