package io.farshores.mixin;

import io.farshores.ModContent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class BreathMixin {
	/** A breath lasts three times as long in a diver's helmet. */
	@Inject(method = "decreaseAirSupply", at = @At("HEAD"), cancellable = true)
	private void farshores$helmet(int air, CallbackInfoReturnable<Integer> cir) {
		LivingEntity diver = (LivingEntity) (Object) this;
		if (diver.getItemBySlot(EquipmentSlot.HEAD).is(ModContent.DIVERS_HELMET) && diver.getRandom().nextInt(3) > 0) {
			cir.setReturnValue(air);
		}
	}
}
