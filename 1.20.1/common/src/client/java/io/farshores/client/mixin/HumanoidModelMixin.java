package io.farshores.client.mixin;

import io.farshores.ship.Ship;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> extends EntityModel<T> {
	@Shadow
	@Final
	public ModelPart rightArm;
	@Shadow
	@Final
	public ModelPart leftArm;

	/** Nobody steers a ship sitting down. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void farshores$standAtTheWheel(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (entity.getVehicle() instanceof Ship) {
			this.riding = false;
		}
	}

	/** Both hands on the spokes. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void farshores$handsOnTheWheel(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		if (entity.getVehicle() instanceof Ship) {
			this.rightArm.xRot = -1.15F;
			this.rightArm.yRot = 0.12F;
			this.rightArm.zRot = 0;
			this.leftArm.xRot = -1.0F;
			this.leftArm.yRot = -0.12F;
			this.leftArm.zRot = 0;
		}
	}
}
