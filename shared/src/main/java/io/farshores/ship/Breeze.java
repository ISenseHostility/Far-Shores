package io.farshores.ship;

import io.farshores.current.CurrentSeed;
import io.farshores.storm.Gales;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The everyday wind. It blows the same way for everyone nearby and comes round slowly, over many minutes. */
public final class Breeze {
	private Breeze() {
	}

	/** Which way the wind goes, and in its length how hard: about 1 on an ordinary day, up to 1.5 in a storm. */
	public static Vec3 at(Level level, double x, double z) {
		double seed = Math.floorMod(CurrentSeed.of(level).orElse(0), 6283) / 1000.0;
		double time = level.getGameTime();
		double angle = seed + 1.2 * Math.sin(time / 11000 + seed * 3) + 0.7 * Math.sin(time / 4700 + seed * 7) + 0.8 * Math.sin(x / 1700 + seed * 5) + 0.8 * Math.sin(z / 1900 + seed * 11);
		double strength = 0.95 + 0.08 * Math.sin(time / 900 + x / 300);
		Vec3 breeze = new Vec3(Math.cos(angle) * strength, 0, Math.sin(angle) * strength);
		if (Gales.eyeAt(level, x, z) != null) {
			// Only what is left of it, in there.
			return breeze.scale(0.4);
		}

		Gales.Gale gale = Gales.at(level, x, z);
		return gale.strength() <= 0 ? breeze : breeze.lerp(gale.wind().scale(1 + 0.5 * gale.strength()), Math.min(1, gale.strength() * 3));
	}

	/** How much of the wind a ship can use, by how far it is from dead astern. Best a little abaft the beam; into it she only creeps. */
	public static double drive(double withHeading) {
		return withHeading >= 0 ? Mth.lerp(withHeading, 1.0, 0.92) : Mth.lerp(Math.pow(-withHeading, 1.3), 1.0, 0.42);
	}
}
