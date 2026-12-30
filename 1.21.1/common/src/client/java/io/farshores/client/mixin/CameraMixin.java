package io.farshores.client.mixin;

import io.farshores.ship.Ship;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Entity entity;

	/** From outside, the helmsman's view takes in the whole ship. */
	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float farshores$takeInTheShip(float distance) {
		return this.entity != null && this.entity.getVehicle() instanceof Ship ? distance + 9 : distance;
	}
}
