package io.farshores.client.mixin;

import io.farshores.client.ShipPick;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"), cancellable = true)
	private void farshores$lookAtShip(Entity viewer, double blockReach, double entityReach, float partialTicks, CallbackInfoReturnable<HitResult> cir) {
		cir.setReturnValue(ShipPick.pick(cir.getReturnValue(), viewer, partialTicks));
	}
}
