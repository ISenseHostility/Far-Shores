package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;

/** Hands the ship's corners to the game. */
final class ShipMesh implements ShipModel.Pen {
	private final PoseStack.Pose pose;
	private final VertexConsumer buffer;
	private final int light;
	private final boolean lamp;

	ShipMesh(PoseStack.Pose pose, VertexConsumer buffer, int light, boolean lamp) {
		this.pose = pose;
		this.buffer = buffer;
		this.light = light;
		this.lamp = lamp;
	}

	@Override
	public void corner(Vec3 at, int color, float u, float v, Vec3 normal, boolean bright) {
		this.buffer.addVertex(this.pose, (float) at.x, (float) at.y, (float) at.z)
			.setColor(FastColor.ARGB32.opaque(color))
			.setUv(u, v)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(bright ? LightTexture.FULL_BRIGHT : this.lamp ? lit(this.light, at) : this.light)
			.setNormal(this.pose, (float) normal.x, (float) normal.y, (float) normal.z);
	}

	/** How light it is there on board, with the lantern burning at her stern. */
	static int lit(int light, Vec3 at) {
		int glow = (int) Math.round(13.5 - at.distanceTo(ShipModel.LAMP) * 1.7);
		return glow <= LightTexture.block(light) ? light : LightTexture.pack(glow, LightTexture.sky(light));
	}
}
