package io.farshores.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.farshores.client.Afloat;
import io.farshores.client.BoatRock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boats in a storm pitch and roll, and lean with the waves they climb. */
@Mixin(AbstractBoatRenderer.class)
public class BoatRockMixin {
	@Unique
	private static final double THWARTS = 0.375;

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V", at = @At("TAIL"))
	private void farshores$feelTheSea(AbstractBoat boat, BoatRenderState state, float partialTicks, CallbackInfo ci) {
		((Afloat) state).farshores$rock(BoatRock.of(boat, partialTicks));
	}

	@Inject(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 0, shift = At.Shift.AFTER)
	)
	private void farshores$rock(BoatRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		BoatRock rock = ((Afloat) state).farshores$rock();
		if (rock != BoatRock.STILL) {
			// The game turns a boat about its thwarts, not its keel, so a steep tilt would swing the boards under water.
			double upright = Math.cos(Math.toRadians(rock.pitch())) * Math.cos(Math.toRadians(rock.roll()));
			poseStack.translate(0, THWARTS * (1 / Math.max(0.5, upright) - 1) + rock.rise(), 0);
			poseStack.rotateDegrees(Axis.XP, rock.pitch());
			poseStack.rotateDegrees(Axis.ZP, rock.roll());
		}
	}
}
