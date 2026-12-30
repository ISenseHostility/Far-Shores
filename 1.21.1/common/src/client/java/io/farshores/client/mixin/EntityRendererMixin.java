package io.farshores.client.mixin;

import io.farshores.client.ShipRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	/** The lantern at a ship's stern shines on whoever is near it. */
	@Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
	private void farshores$byLanternlight(Entity entity, float partialTicks, CallbackInfoReturnable<Integer> cir) {
		int light = cir.getReturnValueI();
		int lit = ShipRenderer.byLanternlight(light, entity);
		if (lit != light) {
			cir.setReturnValue(lit);
		}
	}
}
