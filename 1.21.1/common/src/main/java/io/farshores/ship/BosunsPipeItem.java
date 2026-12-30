package io.farshores.ship;

import io.farshores.voyage.Heading;
import io.farshores.voyage.Voyages;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Blown, it says which way your own ship lies. If she is near enough to hear it, her bell answers. */
public class BosunsPipeItem extends Item {
	public BosunsPipeItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (level instanceof ServerLevel serverLevel) {
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.5F, 1.78F);
			level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 1.0F, 2.0F);
			player.getCooldowns().addCooldown(this, 20);
			player.displayClientMessage(answer(serverLevel, player), true);
		}
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}

	private static Component answer(ServerLevel level, Player player) {
		Voyages.ShipMark mark = Voyages.get(level).of(player.getUUID()).ship();
		if (mark == null) {
			return Component.translatable("item.farshores.bosuns_pipe.none");
		}

		double x = mark.at().getX() + 0.5;
		double z = mark.at().getZ() + 0.5;
		if (level.getEntity(mark.id()) instanceof Ship ship) {
			if (Ship.under(player) == ship) {
				return Component.translatable("item.farshores.bosuns_pipe.aboard", ship.getName());
			}
			x = ship.getX();
			z = ship.getZ();
			if (ship.distanceTo(player) < 160) {
				ship.playSound(SoundEvents.BELL_BLOCK, 8, 1.2F);
			}
		}
		int off = (int) Math.hypot(x - player.getX(), z - player.getZ());
		return Component.translatable("item.farshores.bosuns_pipe.there", Heading.arrow(player, x, z), mark.name(), off);
	}
}
