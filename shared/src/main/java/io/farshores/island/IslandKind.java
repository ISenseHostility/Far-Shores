package io.farshores.island;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum IslandKind implements StringRepresentable {
	/** A sandbar with palms and a camp whose fire never quite went out. Source of driftwood. */
	CASTAWAY("castaway_cay", 11, 14, 3.2, 0.42),
	/** Mossy, wooded and dark, until the moonbells open. */
	LANTERN("lantern_isle", 15, 19, 6.5, 0.24),
	/** Bare rock, a ring of standing stones, and a tidal pool lit from below. Source of sea glass. */
	STONES("choir_stones", 13, 15, 3.4, 0.74);

	public static final Codec<IslandKind> CODEC = StringRepresentable.fromEnum(IslandKind::values);

	private final String name;
	public final int minRadius;
	public final int maxRadius;
	/** Height of the middle of the island above the sea. */
	public final double peak;
	/** How much of the island, from the middle out, is level ground. */
	public final double plateau;

	IslandKind(String name, int minRadius, int maxRadius, double peak, double plateau) {
		this.name = name;
		this.minRadius = minRadius;
		this.maxRadius = maxRadius;
		this.peak = peak;
		this.plateau = plateau;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}
}
