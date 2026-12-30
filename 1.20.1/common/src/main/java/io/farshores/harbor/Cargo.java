package io.farshores.harbor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.farshores.platform.Label;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What a crate has written on its lid.
 *
 * @param origin the harbor it came from, as a packed chunk position, and {@code destination} the one it is for
 * @param dock where the destination's pier is
 * @param pay emeralds on delivery, before anything is taken off for lateness
 * @param freshFor how many ticks it keeps its full price, or 0 if it does not spoil
 * @param since when someone first picked it up, or 0 if nobody has yet
 */
public record Cargo(long origin, long destination, BlockPos dock, int pay, int freshFor, long since) {
	public static final Codec<Cargo> CODEC = RecordCodecBuilder.create(
		i -> i.group(
			Codec.LONG.fieldOf("origin").forGetter(Cargo::origin),
			Codec.LONG.fieldOf("destination").forGetter(Cargo::destination),
			BlockPos.CODEC.fieldOf("dock").forGetter(Cargo::dock),
			Codec.INT.fieldOf("pay").forGetter(Cargo::pay),
			Codec.INT.optionalFieldOf("fresh_for", 0).forGetter(Cargo::freshFor),
			Codec.LONG.optionalFieldOf("since", 0L).forGetter(Cargo::since)
		).apply(i, Cargo::new)
	);
	private static final String KEY = "Cargo";

	/** What is written on this crate, if it is one. */
	public static @Nullable Cargo of(ItemStack crate) {
		return Label.read(crate, KEY, CODEC);
	}

	public void writeOn(ItemStack crate) {
		Label.put(crate, KEY, CODEC, this);
	}

	public Cargo pickedUp(long now) {
		// 0 means "not yet", so a crate picked up in the world's very first tick counts from the second.
		return new Cargo(this.origin, this.destination, this.dock, this.pay, this.freshFor, Math.max(1, now));
	}

	/** Ticks of freshness left; negative once it is past its best. */
	public long freshLeft(long now) {
		return this.since == 0 ? this.freshFor : this.freshFor - (now - this.since);
	}

	/** Loses value slowly once it is past its best, down to half. */
	public int payAt(long now) {
		if (this.freshFor == 0) {
			return this.pay;
		}

		double late = Mth.clamp(-this.freshLeft(now) / (double) this.freshFor, 0, 1);
		return Math.max(1, (int) Math.round(this.pay * (1 - late / 2)));
	}
}
