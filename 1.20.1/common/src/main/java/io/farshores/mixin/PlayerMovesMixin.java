package io.farshores.mixin;

import io.farshores.ship.Deck;
import io.farshores.ship.Seat;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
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
	@Inject(method = "handleMovePlayer", at = @At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;awaitingPositionFromClient:Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
	private void farshores$alreadyThere(CallbackInfo ci) {
		if (Seat.of(this.player) != null) {
			this.firstGoodX = this.lastGoodX = this.player.getX();
			this.firstGoodY = this.lastGoodY = this.player.getY();
			this.firstGoodZ = this.lastGoodZ = this.player.getZ();
		}
	}

	@ModifyArg(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;clampHorizontal(D)D", ordinal = 0))
	private double farshores$x(double x) {
		return Seat.of(this.player) == null ? x : this.player.getX();
	}

	@ModifyArg(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;clampVertical(D)D", ordinal = 0))
	private double farshores$y(double y) {
		return Seat.of(this.player) == null ? y : this.player.getY();
	}

	@ModifyArg(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;clampHorizontal(D)D", ordinal = 1))
	private double farshores$z(double z) {
		return Seat.of(this.player) == null ? z : this.player.getZ();
	}

	@Inject(method = "noBlocksAround", at = @At("HEAD"), cancellable = true)
	private void farshores$notFloating(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Seat.of(entity) != null || entity.getVehicle() instanceof io.farshores.ship.Ship) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"), cancellable = true)
	private void farshores$leaveDeck(double x, double y, double z, float yaw, float pitch, Set<RelativeMovement> relatives, CallbackInfo ci) {
		if (Deck.takesOver(this.player)) {
			ci.cancel();
		}
	}
}
