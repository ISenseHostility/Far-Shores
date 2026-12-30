package io.farshores.mixin;

import io.farshores.ship.Deck;
import io.farshores.ship.Seat;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where a player on a ship is follows from where on the ship they are, not from what their game says of the world. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PlayerMovesMixin {
	@Shadow
	public ServerPlayer player;
	@Shadow
	private double firstGoodX;
	@Shadow
	private double firstGoodY;
	@Shadow
	private double firstGoodZ;
	@Shadow
	private double lastGoodX;
	@Shadow
	private double lastGoodY;
	@Shadow
	private double lastGoodZ;

	/** On deck they already are where they said they are; there is no way left for the game to check. */
	@Inject(method = "handlePlayerPositionChange", at = @At("HEAD"))
	private void farshores$alreadyThere(CallbackInfo ci) {
		if (Seat.of(this.player) != null) {
			this.firstGoodX = this.lastGoodX = this.player.getX();
			this.firstGoodY = this.lastGoodY = this.player.getY();
			this.firstGoodZ = this.lastGoodZ = this.player.getZ();
		}
	}

	@ModifyVariable(method = "handlePlayerPositionChange", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double farshores$x(double x) {
		return Seat.of(this.player) == null ? x : this.player.getX();
	}

	@ModifyVariable(method = "handlePlayerPositionChange", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private double farshores$y(double y) {
		return Seat.of(this.player) == null ? y : this.player.getY();
	}

	@ModifyVariable(method = "handlePlayerPositionChange", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private double farshores$z(double z) {
		return Seat.of(this.player) == null ? z : this.player.getZ();
	}

	@Inject(method = "noBlocksAround", at = @At("HEAD"), cancellable = true)
	private void farshores$notFloating(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Seat.of(entity) != null || entity.getVehicle() instanceof io.farshores.ship.Ship) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "forceSendPlayerSupportBlocks", at = @At("HEAD"), cancellable = true)
	private void farshores$standingOnDeck(CallbackInfo ci) {
		if (Seat.of(this.player) != null) {
			ci.cancel();
		}
	}

	@Inject(method = "teleport(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)V", at = @At("HEAD"), cancellable = true)
	private void farshores$leaveDeck(PositionMoveRotation destination, Set<Relative> relatives, CallbackInfo ci) {
		if (Deck.takesOver(this.player)) {
			ci.cancel();
		}
	}
}
