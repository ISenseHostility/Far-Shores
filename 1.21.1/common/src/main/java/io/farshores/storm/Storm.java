package io.farshores.storm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * A storm is a place that moves. Everything about it follows from these few numbers and the time, so the
 * server and every client agree on it without another word between them.
 */
public record Storm(long id, double fromX, double fromZ, double driftX, double driftZ, long begins, int lasts) {
	/** From the middle: still, then the wall, then full weather, then thinning out to nothing. */
	public static final double EYE = 34;
	private static final double WALL = 50;
	private static final double FULL = 135;
	public static final double EDGE = 215;
	public static final int LASTS = 20 * 60 * 15;
	/** How long it takes to gather, and to blow itself out. */
	public static final int GATHERS = 20 * 60;
	/** How much the wind leans in towards the eye. Let it carry you and it will take you there. */
	private static final double INWARD = 0.32;

	public static final Codec<Storm> CODEC = RecordCodecBuilder.create(
		i -> i.group(
				Codec.LONG.fieldOf("id").forGetter(Storm::id),
				Codec.DOUBLE.fieldOf("x").forGetter(Storm::fromX),
				Codec.DOUBLE.fieldOf("z").forGetter(Storm::fromZ),
				Codec.DOUBLE.fieldOf("drift_x").forGetter(Storm::driftX),
				Codec.DOUBLE.fieldOf("drift_z").forGetter(Storm::driftZ),
				Codec.LONG.fieldOf("begins").forGetter(Storm::begins),
				Codec.INT.fieldOf("lasts").forGetter(Storm::lasts)
			)
			.apply(i, Storm::new)
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, Storm> STREAM_CODEC = StreamCodec.of(
		(to, storm) -> to.writeLong(storm.id).writeDouble(storm.fromX).writeDouble(storm.fromZ).writeDouble(storm.driftX).writeDouble(storm.driftZ).writeLong(storm.begins).writeInt(storm.lasts),
		from -> new Storm(from.readLong(), from.readDouble(), from.readDouble(), from.readDouble(), from.readDouble(), from.readLong(), from.readInt())
	);

	public double x(double time) {
		return this.fromX + this.driftX * (time - this.begins);
	}

	public double z(double time) {
		return this.fromZ + this.driftZ * (time - this.begins);
	}

	public double distance(double time, double x, double z) {
		return Math.hypot(x - this.x(time), z - this.z(time));
	}

	public boolean isBlowing(double time) {
		return time >= this.begins && time < this.begins + this.lasts;
	}

	/** 0 to 1: how far it has gathered, or how much of it is left. */
	public double vigor(double time) {
		return smooth(Math.min(time - this.begins, this.begins + this.lasts - time) / GATHERS);
	}

	/** 0 to 1 at one spot. 0 in the eye as well as outside. */
	public double strength(double time, double x, double z) {
		double distance = this.distance(time, x, z);
		if (distance >= EDGE || distance <= EYE) {
			return 0;
		}

		double here = distance < WALL ? smooth((distance - EYE) / (WALL - EYE)) : 1 - smooth((distance - FULL) / (EDGE - FULL));
		return here * this.vigor(time);
	}

	public boolean inEye(double time, double x, double z) {
		return this.vigor(time) > 0.5 && this.distance(time, x, z) < EYE;
	}

	/** Which way the wind goes: round the eye, and a little inward. */
	public Vec3 wind(double time, double x, double z) {
		double dx = x - this.x(time);
		double dz = z - this.z(time);
		double distance = Math.max(1, Math.hypot(dx, dz));
		dx /= distance;
		dz /= distance;
		return new Vec3(-dz - dx * INWARD, 0, dx - dz * INWARD).normalize();
	}

	static double smooth(double t) {
		t = Math.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}
}
