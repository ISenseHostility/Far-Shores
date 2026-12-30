package io.farshores.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.farshores.client.ShipPick;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@ModifyReturnValue(method = "raycastHitResult", at = @At("RETURN"))
	private HitResult farshores$lookAtShip(HitResult hit, float partialTicks, Entity cameraEntity) {
		return ShipPick.pick(hit, cameraEntity, partialTicks);
	}
}
