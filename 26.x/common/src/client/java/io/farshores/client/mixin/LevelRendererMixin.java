package io.farshores.client.mixin;

import io.farshores.client.StormView;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	/** Storms on the horizon, drawn along with everything else there is to see. */
	@Inject(method = "submitFeatures", at = @At("RETURN"))
	private void farshores$storms(LevelRenderState level, SubmitNodeCollector collector, boolean renderOutline, CallbackInfo ci) {
		StormView.draw(level, collector);
	}
}
