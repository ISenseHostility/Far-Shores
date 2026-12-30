package io.farshores.deep;

import io.farshores.ModContent;
import io.farshores.voyage.VoyageGoals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Blocks;

/** Past the end of a bell's rope the water squeezes the breath out of you, unless you wear a diver's helmet. */
public final class Pressure {
	public static final int EVERY = 5;
	/** On top of the one a tick the game takes, so a breath lasts a third as long. */
	private static final int EXTRA_PER_TICK = 2;

	private Pressure() {
	}

	/** Call every {@link #EVERY} ticks. Returns whether the player is in the dark part of a trench. */
	public static boolean tick(ServerLevel level, ServerPlayer player, boolean wasInDark) {
		BlockPos eyes = BlockPos.containing(player.getEyePosition());
		// The structure lookup comes last: nearly everyone fails the first two tests.
		if (eyes.getY() > level.getSeaLevel() - Trenches.DARK || !player.isEyeInFluid(FluidTags.WATER)) {
			return false;
		}

		TrenchPiece trench = Trenches.at(level, eyes);
		if (trench == null) {
			return false;
		}

		boolean helmet = player.getItemBySlot(EquipmentSlot.HEAD).is(ModContent.DIVERS_HELMET);
		if (!wasInDark) {
			VoyageGoals.award(player, "the_dark");
			if (!helmet) {
				player.displayClientMessage(Component.translatable("farshores.pressure"), true);
			}
		}

		boolean breathing = player.canBreatheUnderwater() || MobEffectUtil.hasWaterBreathing(player) || player.getAbilities().invulnerable || level.getBlockState(eyes).is(Blocks.BUBBLE_COLUMN);
		if (!helmet && !breathing && player.getAirSupply() > 0 && !nearBell(level, player)) {
			player.setAirSupply(Math.max(0, player.getAirSupply() - EXTRA_PER_TICK * EVERY));
			if (level.getGameTime() % 40 < EVERY) {
				level.sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getEyeY(), player.getZ(), 5, 0.2, 0.1, 0.2, 0.05);
			}
		}

		// The low note, from the stone at the bottom.
		BlockPos stone = trench.center().above(8);
		if (level.getGameTime() % 160 < EVERY && stone.closerToCenterThan(player.position(), 60)) {
			level.playSound(null, stone, SoundEvents.CONDUIT_AMBIENT, SoundSource.AMBIENT, 4.0F, 0.5F);
		}

		return true;
	}

	private static boolean nearBell(ServerLevel level, ServerPlayer player) {
		return SafeLight.bellWithin(level, player.getEyePosition(), 4);
	}
}
