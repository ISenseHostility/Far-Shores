package io.farshores.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.farshores.storm.Gales;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Level.class)
public abstract class LevelMixin {
	/** Rain that belongs to a storm is as wet as any other: it puts out fires, and tridents can ride it. */
	@ModifyExpressionValue(method = "precipitationAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isRaining()Z"))
	private boolean farshores$stormRain(boolean raining, BlockPos pos) {
		return raining || Gales.rainsAt((Level) (Object) this, pos);
	}
}
