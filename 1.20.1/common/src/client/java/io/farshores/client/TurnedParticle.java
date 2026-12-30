package io.farshores.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A particle that lies as it is told to, instead of facing whoever looks at it. */
abstract class TurnedParticle extends TextureSheetParticle {
	private static final int[][] CORNERS = {{1, -1}, {1, 1}, {-1, 1}, {-1, -1}};

	TurnedParticle(ClientLevel level, double x, double y, double z) {
		super(level, x, y, z);
	}

	void draw(VertexConsumer buffer, Camera camera, Quaternionf rotation, float partialTick) {
		Vec3 eye = camera.getPosition();
		float size = this.getQuadSize(partialTick);
		int light = this.getLightColor(partialTick);
		for (int[] corner : CORNERS) {
			Vector3f at = rotation.transform(new Vector3f(corner[0], corner[1], 0)).mul(size);
			buffer.vertex(at.x + Mth.lerp(partialTick, this.xo, this.x) - eye.x, at.y + Mth.lerp(partialTick, this.yo, this.y) - eye.y, at.z + Mth.lerp(partialTick, this.zo, this.z) - eye.z)
				.uv(corner[0] > 0 ? this.getU1() : this.getU0(), corner[1] > 0 ? this.getV0() : this.getV1())
				.color(this.rCol, this.gCol, this.bCol, this.alpha)
				.uv2(light)
				.endVertex();
		}
	}
}
