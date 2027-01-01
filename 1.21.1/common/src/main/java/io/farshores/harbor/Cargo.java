package io.farshores.harbor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.farshores.ModContent;
import io.farshores.platform.OldTag;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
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
	public static final StreamCodec<RegistryFriendlyByteBuf, Cargo> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_LONG, Cargo::origin, ByteBufCodecs.VAR_LONG, Cargo::destination, BlockPos.STREAM_CODEC, Cargo::dock,
		ByteBufCodecs.VAR_INT, Cargo::pay, ByteBufCodecs.VAR_INT, Cargo::freshFor, ByteBufCodecs.VAR_LONG, Cargo::since, Cargo::new
	);

	private static final String OLD_KEY = "Cargo";

	/** What is written on this crate, if it is one. */
	public static @Nullable Cargo of(ItemStack crate) {
		return OldTag.read(crate, ModContent.CARGO_LABEL, OLD_KEY, CODEC);
	}

	/** The same, for a crate that someone carries: one from an older world gets a new label. */
	static @Nullable Cargo carried(ItemStack crate) {
		return OldTag.settle(crate, ModContent.CARGO_LABEL, OLD_KEY, CODEC);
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

		double late = Math.clamp(-this.freshLeft(now) / (double) this.freshFor, 0, 1);
		return Math.max(1, (int) Math.round(this.pay * (1 - late / 2)));
	}
}
