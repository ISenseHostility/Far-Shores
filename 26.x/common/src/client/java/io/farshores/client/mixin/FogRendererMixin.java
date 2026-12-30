package io.farshores.client.mixin;

import io.farshores.client.DeepWater;
import io.farshores.client.StormSky;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applied last, because the game brightens water again as your eyes get used to it. */
@Mixin(FogRenderer.class)
public class FogRendererMixin {
	@Inject(method = "computeFogColor", at = @At("TAIL"))
	private void farshores$darkenWithDepth(Camera camera, float partialTicks, ClientLevel level, int renderDistance, float darkenWorldAmount, Vector4f dest, CallbackInfo ci) {
		if (camera.getFogType() == FogType.WATER) {
			float gloom = DeepWater.gloom(level, camera);
			dest.x *= 1 - 0.97F * gloom;
			dest.y *= 1 - 0.95F * gloom;
			dest.z *= 1 - 0.93F * gloom;
		} else if (camera.getFogType() == FogType.NONE) {
			StormSky.tintFog(dest);
		}
	}
}
