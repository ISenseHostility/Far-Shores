package io.farshores.client.mixin;

import io.farshores.ship.Seat;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class WalkOnDeckMixin {
	@Shadow
	protected abstract void updateWalkAnimation(float distance);

	/** Someone standing on a ship under sail is not running, however fast they go by. */
	@Inject(method = "calculateEntityAnimation", at = @At("HEAD"), cancellable = true)
	private void farshores$walkOnDeck(boolean useY, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		Seat seat = self.level().isClientSide() && !(self instanceof LocalPlayer) && !self.isPassenger() ? Seat.of(self) : null;
		if (seat != null) {
			this.updateWalkAnimation(seat.walked);
			ci.cancel();
		}
	}
}
