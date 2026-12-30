package io.farshores.harbor;

import io.farshores.platform.Label;
import io.farshores.voyage.SeaChart;
import java.util.List;
import java.util.Set;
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

/** A rolled chart. Opened, it shows the harbors nearest to wherever it was opened. */
public class HarborChartItem extends Item {
	private static final int HARBORS = 4;

	public HarborChartItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}

		List<Harbors.Harbor> harbors = level.dimension() == Level.OVERWORLD ? Harbors.nearest(serverLevel, player.blockPosition(), Set.of(), HARBORS) : List.of();
		if (harbors.isEmpty()) {
			player.displayClientMessage(Component.translatable("item.farshores.harbor_chart.blank"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}

		ItemStack rolled = player.getItemInHand(hand);
		Label.use(rolled, 1, player);
		ItemStack chart = SeaChart.toHarbors(serverLevel, player.blockPosition(), harbors);
		level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
		if (rolled.isEmpty()) {
			player.setItemInHand(hand, chart);
			return InteractionResultHolder.success(chart);
		}

		player.getInventory().placeItemBackInInventory(chart);
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
