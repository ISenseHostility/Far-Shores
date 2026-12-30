package io.farshores.bell;

import io.farshores.ModContent;
import io.farshores.deep.SafeLight;
import io.farshores.voyage.VoyageGoals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BubbleColumnUpParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class DivingBellBlockEntity extends BlockEntity {
	/** A full breath takes under two seconds. */
	private static final int AIR_PER_TICK = 10;

	public DivingBellBlockEntity(BlockPos pos, BlockState state) {
		super(ModContent.DIVING_BELL_ENTITY, pos, state);
	}

	/** Anyone whose head is within a couple of blocks of the bell's mouth can breathe. */
	public static AABB airPocket(BlockPos pos) {
		return new AABB(pos).inflate(2.0, 0, 2.0).expandTowards(0, -3, 0);
	}

	static void giveAir(Level level, BlockPos pos, BlockState state, DivingBellBlockEntity bell) {
		SafeLight.bellTicked(level, pos);
		AABB pocket = airPocket(pos);
		for (Player player : level.players()) {
			if (pocket.contains(player.getEyePosition()) && player.isEyeInFluid(FluidTags.WATER)) {
				int air = player.getAirSupply();
				if (air < player.getMaxAirSupply()) {
					player.setAirSupply(Math.min(player.getMaxAirSupply(), air + AIR_PER_TICK));
				}

				if (player instanceof ServerPlayer serverPlayer && level.getGameTime() % 20 == 0) {
					VoyageGoals.award(serverPlayer, "diving_bell");
				}
			}
		}
	}

	static void bubble(Level level, BlockPos pos, BlockState state, DivingBellBlockEntity bell) {
		if (level.getRandom().nextInt(3) == 0) {
			double x = pos.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 2;
			double z = pos.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 2;
			level.addParticle(BubbleColumnUpParticleOptions.HALF_POP, x, pos.getY() - 0.8, z, 0, 0.04, 0);
		}
	}
}
