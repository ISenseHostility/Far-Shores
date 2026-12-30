package io.farshores.mixin;

import io.farshores.ship.Seat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
	/** Someone sneaking looks for a block to stand on, and on a ship there is none. The rails keep them on. */
	@Inject(method = "canFallAtLeast", at = @At("HEAD"), cancellable = true)
	private void farshores$onDeck(CallbackInfoReturnable<Boolean> cir) {
		if (Seat.of((Entity) (Object) this) != null) {
			cir.setReturnValue(false);
		}
	}
}
