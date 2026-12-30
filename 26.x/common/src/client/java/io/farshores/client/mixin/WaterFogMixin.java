package io.farshores.client.mixin;

import io.farshores.client.DeepWater;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Far enough to see a light across a trench, not far enough to see what is holding it. */
@Mixin(WaterFogEnvironment.class)
public class WaterFogMixin {
	private static final float SIGHT = 54;

	@Inject(method = "setupFog", at = @At("TAIL"))
	private void farshores$closeIn(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
		float gloom = DeepWater.gloom(level, camera);
		if (gloom > 0 && fog.environmentalEnd > SIGHT) {
			fog.environmentalEnd += (SIGHT - fog.environmentalEnd) * gloom;
			fog.skyEnd = fog.environmentalEnd;
			fog.cloudEnd = fog.environmentalEnd;
		}
	}
}
