package io.farshores.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.farshores.client.BoatRock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.BoatRenderer;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boats in a storm pitch and roll, and lean with the waves they climb. */
@Mixin(BoatRenderer.class)
public class BoatRockMixin {
	@Unique
	private static final double THWARTS = 0.375;

	@Inject(
		method = "render(Lnet/minecraft/world/entity/vehicle/Boat;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V", ordinal = 0, shift = At.Shift.AFTER)
	)
	private void farshores$rock(Boat boat, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		BoatRock rock = BoatRock.of(boat, partialTicks);
		if (rock != BoatRock.STILL) {
			// The game turns a boat about its thwarts, not its keel, so a steep tilt would swing the boards under water.
			double upright = Math.cos(Math.toRadians(rock.pitch())) * Math.cos(Math.toRadians(rock.roll()));
			poseStack.translate(0, THWARTS * (1 / Math.max(0.5, upright) - 1) + rock.rise(), 0);
			poseStack.mulPose(Axis.XP.rotationDegrees(rock.pitch()));
			poseStack.mulPose(Axis.ZP.rotationDegrees(rock.roll()));
		}
	}
}
