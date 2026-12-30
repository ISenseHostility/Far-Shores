package io.farshores.mixin;

import io.farshores.storm.Gales;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelMixin {
	/** Rain that belongs to a storm is as wet as any other: it puts out fires, and tridents can ride it. */
	@Inject(method = "isRainingAt", at = @At("HEAD"), cancellable = true)
	private void farshores$stormRain(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		Level level = (Level) (Object) this;
		if (!level.isRaining() && Gales.rainsAt(level, pos) && level.canSeeSky(pos) && level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos).getY() <= pos.getY()
			&& level.getBiome(pos).value().getPrecipitationAt(pos) == Biome.Precipitation.RAIN) {
			cir.setReturnValue(true);
		}
	}
}
