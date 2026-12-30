package io.farshores.voyage;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** An arrow that turns as you do. */
public final class Heading {
	private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	private Heading() {
	}

	public static String arrow(Entity from, double x, double z) {
		float wanted = (float) Math.toDegrees(Math.atan2(from.getX() - x, z - from.getZ()));
		return ARROWS[Math.floorMod(Math.round(Mth.wrapDegrees(wanted - from.getYRot()) / 45), 8)];
	}
}
