package io.farshores.ship;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Where the ship is and how she lies, and the way between places on her and places in the world. */
public final class ShipPose {
	public final double x;
	public final double y;
	public final double z;
	/** Which way her bow points, as the game measures it. */
	public final float yaw;
	/** Degrees her bow is up. */
	public final float pitch;
	/** Degrees her port side is down. */
	public final float roll;
	private final double xx, xy, xz, yx, yy, yz, zx, zy, zz;

	public ShipPose(double x, double y, double z, float yaw, float pitch, float roll) {
		this.x = x;
		this.y = y;
		this.z = z;
		this.yaw = yaw;
		this.pitch = pitch;
		this.roll = roll;
		double sinYaw = Math.sin(Math.toRadians(yaw));
		double cosYaw = Math.cos(Math.toRadians(yaw));
		double sinPitch = Math.sin(Math.toRadians(pitch));
		double cosPitch = Math.cos(Math.toRadians(pitch));
		double sinRoll = Math.sin(Math.toRadians(roll));
		double cosRoll = Math.cos(Math.toRadians(roll));
		// Port, up and forward on board, as seen from the world.
		this.xx = cosRoll * cosYaw - sinRoll * sinPitch * sinYaw;
		this.xy = -sinRoll * cosPitch;
		this.xz = cosRoll * sinYaw + sinRoll * sinPitch * cosYaw;
		this.yx = sinRoll * cosYaw + cosRoll * sinPitch * sinYaw;
		this.yy = cosRoll * cosPitch;
		this.yz = sinRoll * sinYaw - cosRoll * sinPitch * cosYaw;
		this.zx = -cosPitch * sinYaw;
		this.zy = sinPitch;
		this.zz = cosPitch * cosYaw;
	}

	public Vec3 position() {
		return new Vec3(this.x, this.y, this.z);
	}

	public Vec3 toWorld(Vec3 on) {
		return new Vec3(
			this.x + on.x * this.xx + on.y * this.yx + on.z * this.zx, this.y + on.x * this.xy + on.y * this.yy + on.z * this.zy, this.z + on.x * this.xz + on.y * this.yz + on.z * this.zz
		);
	}

	/** A direction on board, in the world. */
	public Vec3 turn(Vec3 on) {
		return this.toWorld(on).subtract(this.x, this.y, this.z);
	}

	public Vec3 toLocal(Vec3 at) {
		return this.unturn(at.subtract(this.x, this.y, this.z));
	}

	public Vec3 unturn(Vec3 way) {
		return new Vec3(way.x * this.xx + way.y * this.xy + way.z * this.xz, way.x * this.yx + way.y * this.yy + way.z * this.yz, way.x * this.zx + way.y * this.zy + way.z * this.zz);
	}

	public ShipPose lerp(ShipPose to, float t) {
		return new ShipPose(
			Mth.lerp(t, this.x, to.x), Mth.lerp(t, this.y, to.y), Mth.lerp(t, this.z, to.z), Mth.rotLerp(t, this.yaw, to.yaw), Mth.lerp(t, this.pitch, to.pitch), Mth.lerp(t, this.roll, to.roll)
		);
	}

	/** Turns a drawing of her the way she lies. */
	public Matrix4f matrix() {
		return new Matrix4f(
			(float) this.xx, (float) this.xy, (float) this.xz, 0, (float) this.yx, (float) this.yy, (float) this.yz, 0, (float) this.zx, (float) this.zy, (float) this.zz, 0, 0, 0, 0, 1
		);
	}
}
