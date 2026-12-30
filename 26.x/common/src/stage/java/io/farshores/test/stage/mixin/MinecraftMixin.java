package io.farshores.test.stage.mixin;

import io.farshores.test.stage.Stage;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void farshores$ticked(CallbackInfo ci) {
		Stage.ticked((Minecraft) (Object) this);
	}

	/** Never more than one tick at a time, so that nothing goes by unseen on a slow machine. */
	@Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/DeltaTracker$Timer;advanceGameTime(J)I"))
	private int farshores$oneByOne(DeltaTracker.Timer timer, long millis) {
		int ticks = timer.advanceGameTime(millis);
		return Stage.isUp() ? Math.min(1, ticks) : ticks;
	}

	@Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;renderFrame(Z)V"))
	private void farshores$sometimes(Minecraft client, boolean advance) {
		if (Stage.draws()) {
			client.renderFrame(advance);
		}
	}

	@Inject(method = "isWindowActive", at = @At("HEAD"), cancellable = true)
	private void farshores$alwaysActive(CallbackInfoReturnable<Boolean> cir) {
		if (Stage.isUp()) {
			cir.setReturnValue(true);
		}
	}
}
