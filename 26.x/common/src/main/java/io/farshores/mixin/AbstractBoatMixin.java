package io.farshores.mixin;

import io.farshores.ModContent;
import io.farshores.current.CurrentRider;
import io.farshores.current.SeaCurrents;
import io.farshores.storm.Gales;
import io.farshores.storm.GreatWave;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoat.class)
public abstract class AbstractBoatMixin extends VehicleEntity {
	@Shadow
	private AbstractBoat.Status status;
	@Shadow
	private boolean inputUp;

	private AbstractBoatMixin(EntityType<?> type, Level level) {
		super(type, level);
	}

	/** Only crewed boats are carried, so a boat you leave moored stays where it is. This runs on the side that steers. */
	@Inject(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V")
	)
	private void farshores$rideCurrent(CallbackInfo ci) {
		if (!(this.getControllingPassenger() instanceof Player player)) {
			return;
		}

		if (this.status == AbstractBoat.Status.IN_WATER) {
			Vec3 heading = this.getForward().multiply(1, 0, 1).normalize();
			// Whichever pushes hardest, never two at once, so nothing outruns the world loading in front of it.
			Vec3 push = Gales.push(Gales.around(player), heading);
			SeaCurrents.Flow flow = CurrentRider.flowAt(this.level(), this.getX(), this.getY(), this.getZ());
			if (flow.isPresent()) {
				push = farshores$stronger(push, CurrentRider.push(flow, heading));
			}
			if (this.inputUp && player.hasEffect(ModContent.FOLLOWING_SEA)) {
				push = farshores$stronger(push, CurrentRider.followingSea(heading));
			}
			this.setDeltaMovement(this.getDeltaMovement().add(push));
		}
	}

	/** Before the game reads how far to move the boat this tick: one tick late, and it would trail under the wave. */
	@Inject(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;getDeltaMovement()Lnet/minecraft/world/phys/Vec3;", ordinal = 0)
	)
	private void farshores$rideWave(CallbackInfo ci) {
		if (!(this.getControllingPassenger() instanceof Player)) {
			return;
		}

		double lift = GreatWave.lift((AbstractBoat) (Object) this);
		if (!Double.isNaN(lift)) {
			this.setDeltaMovement(this.getDeltaMovement().x, lift, this.getDeltaMovement().z);
		}
	}

	@Unique
	private static Vec3 farshores$stronger(Vec3 a, Vec3 b) {
		return a.lengthSqr() > b.lengthSqr() ? a : b;
	}
}
