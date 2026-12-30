package io.farshores.voyage;

import io.farshores.deep.Trenches;
import io.farshores.harbor.Harbors;
import io.farshores.island.Islands;
import io.farshores.platform.Label;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.jspecify.annotations.Nullable;

/** Opens into a chart to the nearest island, or trench, this player has neither visited nor been given a chart to. */
public class MessageBottleItem extends Item {
	/** Grid cells to search. The placement grid is 26 chunks, so this reaches about 3,700 blocks. */
	private static final int REACH = 9;

	private final ResourceKey<StructureSet> leadsTo;

	public MessageBottleItem(Item.Properties properties, ResourceKey<StructureSet> leadsTo) {
		super(properties);
		this.leadsTo = leadsTo;
	}

	/** Once someone has been sent to an island, the next bottle tells them about the harbors, if they have not found one. */
	private Harbors.@Nullable Harbor harborFor(ServerLevel level, Player player, Voyages.Log log) {
		if (this.leadsTo != Islands.SET || level.dimension() != Level.OVERWORLD || log.knowsHarbor() || log.charted().isEmpty()) {
			return null;
		}

		List<Harbors.Harbor> nearest = Harbors.nearest(level, player.blockPosition(), Set.of(), 1);
		return nearest.isEmpty() ? null : nearest.get(0);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}

		Voyages voyages = Voyages.get(serverLevel);
		Harbors.Harbor harbor = this.harborFor(serverLevel, player, voyages.of(player.getUUID()));
		IslandFinder.Island island = harbor != null ? null : level.dimension() == Level.OVERWORLD
			? IslandFinder.nearest(serverLevel, player.blockPosition(), voyages.known(player.getUUID()), REACH, this.leadsTo, Double.MAX_VALUE)
			: null;
		if (island == null && harbor == null) {
			// Keep the bottle: it may well mean something somewhere else.
			player.displayClientMessage(Component.translatable(this.getDescriptionId() + ".illegible"), true);
			player.getCooldowns().addCooldown(this, 60);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}

		ItemStack chart;
		if (harbor != null) {
			voyages.foundHarbor(player.getUUID());
			chart = SeaChart.toHarbor(serverLevel, player.blockPosition(), harbor);
		} else {
			voyages.chart(player.getUUID(), island.chunk());
			chart = this.leadsTo == Trenches.SET ? SeaChart.toTrench(serverLevel, player.blockPosition(), island) : SeaChart.to(serverLevel, player.blockPosition(), island);
		}

		ItemStack bottles = player.getItemInHand(hand);
		Label.use(bottles, 1, player);
		level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
		VoyageGoals.award(serverPlayer, "root");
		if (bottles.isEmpty()) {
			// The game empties this hand once we return, so the chart has to be handed over as its replacement.
			player.setItemInHand(hand, chart);
			player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
			return InteractionResultHolder.success(chart);
		}

		player.getInventory().placeItemBackInInventory(chart);
		player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
