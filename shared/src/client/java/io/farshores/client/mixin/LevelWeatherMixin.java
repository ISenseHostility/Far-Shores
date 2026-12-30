package io.farshores.client.mixin;

import io.farshores.client.StormSky;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A storm overhead is weather like any other to the sky, the rain, the light and the fog, but only here. */
@Mixin(Level.class)
public abstract class LevelWeatherMixin {
	@Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
	private void farshores$stormRain(float partialTick, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientLevel) {
			cir.setReturnValue(Math.max(cir.getReturnValueF(), StormSky.strength(partialTick)));
		}
	}

	@Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true)
	private void farshores$stormGloom(float partialTick, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientLevel) {
			cir.setReturnValue(Math.max(cir.getReturnValueF(), StormSky.strength(partialTick) * 0.9F));
		}
	}
}
