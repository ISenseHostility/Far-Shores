package io.farshores.client.mixin;

import io.farshores.client.StormSky;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rain this thick closes the horizon in. */
@Mixin(AtmosphericFogEnvironment.class)
public class StormFogMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private void farshores$closeIn(FogData fog, Camera camera, ClientLevel level, float renderDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
		float strength = StormSky.strength(deltaTracker.getGameTimeDeltaPartialTick(false));
		if (strength > 0) {
			float close = Math.min(1, strength * 1.25F);
			fog.environmentalStart = Mth.lerp(close, Math.min(fog.environmentalStart, renderDistance), 8);
			fog.environmentalEnd = Mth.lerp(close, Math.min(fog.environmentalEnd, renderDistance * 1.5F), 92);
			fog.skyEnd = Mth.lerp(close, fog.skyEnd, 92);
			fog.cloudEnd = Mth.lerp(close, fog.cloudEnd, 110);
		}
	}
}
