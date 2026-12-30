package io.farshores.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.farshores.client.DeepWater;
import io.farshores.client.StormSky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applied last, because the game brightens water again as your eyes get used to it. */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
	/** Far enough to see a light across a trench, not far enough to see what is holding it. */
	@Unique
	private static final float SIGHT = 54;

	@Shadow
	private static float fogRed;
	@Shadow
	private static float fogGreen;
	@Shadow
	private static float fogBlue;

	@Inject(method = "setupColor", at = @At("TAIL"))
	private static void farshores$darkenWithDepth(Camera camera, float partialTicks, ClientLevel level, int renderDistance, float darkenWorldAmount, CallbackInfo ci) {
		Vector3f color = new Vector3f(fogRed, fogGreen, fogBlue);
		if (camera.getFluidInCamera() == FogType.WATER) {
			float gloom = DeepWater.gloom(level, camera);
			color.mul(1 - 0.97F * gloom, 1 - 0.95F * gloom, 1 - 0.93F * gloom);
		} else if (camera.getFluidInCamera() == FogType.NONE) {
			StormSky.tintFog(color);
		}
		fogRed = color.x;
		fogGreen = color.y;
		fogBlue = color.z;
		RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0);
	}

	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void farshores$closeIn(Camera camera, FogRenderer.FogMode mode, float far, boolean thick, float partialTicks, CallbackInfo ci) {
		if (!(camera.getEntity().level() instanceof ClientLevel level)) {
			return;
		}

		float end = RenderSystem.getShaderFogEnd();
		if (camera.getFluidInCamera() == FogType.WATER) {
			float gloom = DeepWater.gloom(level, camera);
			if (gloom > 0 && end > SIGHT) {
				RenderSystem.setShaderFogEnd(end + (SIGHT - end) * gloom);
			}
		} else if (camera.getFluidInCamera() == FogType.NONE) {
			// Rain this thick closes the horizon in.
			float strength = StormSky.strength(partialTicks);
			if (strength > 0) {
				float close = Math.min(1, strength * 1.25F);
				float nearest = mode == FogRenderer.FogMode.FOG_SKY ? 0 : 8;
				RenderSystem.setShaderFogStart(Math.min(RenderSystem.getShaderFogStart(), Mth.lerp(close, RenderSystem.getShaderFogStart(), nearest)));
				RenderSystem.setShaderFogEnd(Math.min(end, Mth.lerp(close, end, 92)));
			}
		}
	}
}
