package io.farshores.client.mixin;

import io.farshores.client.ShipPick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Shadow
	@Final
	Minecraft minecraft;

	@Inject(method = "pick(F)V", at = @At("RETURN"))
	private void farshores$lookAtShip(float partialTicks, CallbackInfo ci) {
		Entity viewer = this.minecraft.getCameraEntity();
		HitResult other = this.minecraft.hitResult;
		if (viewer == null || this.minecraft.level == null || other == null) {
			return;
		}
		HitResult found = ShipPick.pick(other, viewer, partialTicks);
		if (found != other) {
			this.minecraft.hitResult = found;
			this.minecraft.crosshairPickEntity = ((EntityHitResult) found).getEntity();
		}
	}
}
