package io.farshores.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.farshores.client.ShipRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	/** The lantern at a ship's stern shines on whoever is near it. */
	@ModifyReturnValue(method = "getPackedLightCoords", at = @At("RETURN"))
	private int farshores$byLanternlight(int light, Entity entity, float partialTicks) {
		return ShipRenderer.byLanternlight(light, entity);
	}
}
