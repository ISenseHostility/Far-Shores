package io.farshores.storm;

import io.farshores.ModContent;
import io.farshores.platform.Label;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A little of the eye, to take with you: wind and wave let go of everyone close by for a while. */
public class StormPearlItem extends Item {
	private static final int LASTS = 20 * 120;
	private static final double SHARED = 16;

	public StormPearlItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel) {
			for (Player near : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(SHARED))) {
				near.addEffect(new MobEffectInstance(ModContent.STILLNESS, LASTS, 0, false, false, true));
			}
			level.playSound(null, player.blockPosition(), SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_RARE, SoundSource.PLAYERS, 1.5F, 0.9F);
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2.0F, 0.5F);
			serverLevel.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.8, player.getZ(), 40, 3, 0.4, 3, 0.02);
		}

		Label.use(player.getItemInHand(hand), 1, player);
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
