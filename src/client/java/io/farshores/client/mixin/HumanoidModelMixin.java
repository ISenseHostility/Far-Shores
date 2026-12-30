package io.farshores.client.mixin;

import io.farshores.client.ShipRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
	@Shadow
	@Final
	public ModelPart rightArm;
	@Shadow
	@Final
	public ModelPart leftArm;

	/** Both hands on the spokes. */
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void farshores$handsOnTheWheel(HumanoidRenderState state, CallbackInfo ci) {
		if (Boolean.TRUE.equals(state.getData(ShipRenderer.STEERING))) {
			this.rightArm.xRot = -1.15F;
			this.rightArm.yRot = 0.12F;
			this.rightArm.zRot = 0;
			this.leftArm.xRot = -1.0F;
			this.leftArm.yRot = -0.12F;
			this.leftArm.zRot = 0;
		}
	}
}
