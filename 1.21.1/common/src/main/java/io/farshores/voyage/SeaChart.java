package io.farshores.voyage;

import io.farshores.ModContent;
import io.farshores.harbor.Harbors;
import io.farshores.island.IslandNames;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

public final class SeaChart {
	private static final int LINES = 8;

	private SeaChart() {
	}

	public static ItemStack to(ServerLevel level, BlockPos from, IslandFinder.Island island) {
		return draw(
			level, from, island.center(level), ModContent.ISLAND_MARK,
			Component.translatable("item.farshores.sea_chart", IslandNames.of(level.getSeed(), island.chunk())).withStyle(ChatFormatting.AQUA),
			"item.farshores.sea_chart.line." + level.getRandom().nextInt(LINES)
		);
	}

	/** Always carries the same line, because it is the one thing a diver has to know. */
	public static ItemStack toTrench(ServerLevel level, BlockPos from, IslandFinder.Island trench) {
		return draw(level, from, trench.center(level), ModContent.TRENCH_MARK, Component.translatable("item.farshores.trench_chart").withStyle(ChatFormatting.DARK_AQUA), "item.farshores.trench_chart.line");
	}

	public static ItemStack toHarbor(ServerLevel level, BlockPos from, Harbors.Harbor harbor) {
		return draw(
			level, from, harbor.dock(), ModContent.HARBOR_MARK,
			Component.translatable("item.farshores.sea_chart", harbor.name(level)).withStyle(ChatFormatting.AQUA), "item.farshores.harbor_chart.line"
		);
	}

	/** Every harbor in the list is written down the side, since the farther ones may not fit on the sheet. */
	public static ItemStack toHarbors(ServerLevel level, BlockPos from, List<Harbors.Harbor> harbors) {
		ItemStack chart = MapItem.create(level, from.getX(), from.getZ(), (byte) 4, true, true);
		MapItem.renderBiomePreviewMap(level, chart);
		List<Component> side = new ArrayList<>();
		for (Harbors.Harbor harbor : harbors) {
			MapItemSavedData.addTargetDecoration(chart, harbor.dock(), "+" + side.size(), ModContent.HARBOR_MARK);
			side.add(
				Component.translatable("item.farshores.harbor_chart.entry", harbor.name(level), String.valueOf((int) harbor.distance(from)), Logbook.bearing(from, harbor.dock()))
					.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY))
			);
		}
		chart.set(DataComponents.CUSTOM_NAME, Component.translatable("item.farshores.harbor_chart.open").withStyle(style -> style.withItalic(false).withColor(ChatFormatting.AQUA)));
		chart.set(DataComponents.LORE, new ItemLore(side));
		return chart;
	}

	private static ItemStack draw(ServerLevel level, BlockPos from, BlockPos target, Holder<MapDecorationType> mark, MutableComponent name, String line) {
		// Wide enough, where it can be, for the reader to see themselves on it.
		double distance = Math.sqrt(from.distSqr(target));
		byte zoom = (byte) (distance < 220 ? 2 : distance < 460 ? 3 : 4);
		ItemStack chart = MapItem.create(level, target.getX(), target.getZ(), zoom, true, true);
		MapItem.renderBiomePreviewMap(level, chart);
		MapItemSavedData.addTargetDecoration(chart, target, "+", mark);
		chart.set(DataComponents.CUSTOM_NAME, name.withStyle(style -> style.withItalic(false)));
		chart.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable(line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
		return chart;
	}
}
