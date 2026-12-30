package io.farshores.client.mixin;

import io.farshores.client.FarShoresClient;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Inject(method = "tick", at = @At("RETURN"))
	private void farshores$ticked(CallbackInfo ci) {
		FarShoresClient.ticked((ClientLevel) (Object) this);
	}
}
