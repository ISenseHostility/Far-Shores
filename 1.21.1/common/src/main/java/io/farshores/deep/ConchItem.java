package io.farshores.deep;

import io.farshores.ModContent;
import io.farshores.ship.Ship;
import io.farshores.voyage.VoyageGoals;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Blown in a boat, it raises a sea behind you that carries the boat wherever you steer. */
public class ConchItem extends Item {
	private static final int LASTS = 20 * 60;
	private static final int COOLDOWN = 20 * 90;

	public ConchItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!(player.getVehicle() instanceof Boat) && !(player.getVehicle() instanceof Ship)) {
			if (!level.isClientSide()) {
				player.displayClientMessage(Component.translatable("item.farshores.conch.ashore"), true);
			}
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}

		if (level instanceof ServerLevel && player instanceof ServerPlayer serverPlayer) {
			player.addEffect(new MobEffectInstance(ModContent.FOLLOWING_SEA, LASTS, 0, false, false, true));
			player.getCooldowns().addCooldown(this, COOLDOWN);
			level.playSound(null, player.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(3).value(), SoundSource.PLAYERS, 4.0F, 0.7F);
			VoyageGoals.award(serverPlayer, "conch");
		}

		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
