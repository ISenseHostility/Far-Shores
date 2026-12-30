package io.farshores.storm;

import io.farshores.voyage.Heading;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import org.jspecify.annotations.Nullable;

/** Clouds over as a storm comes near. In the hand, it says which way and how far. */
public class StormGlassItem extends Item {
	private static final int CLOUDING = 900;

	public StormGlassItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public void inventoryTick(ItemStack glass, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		long time = level.getGameTime();
		if (!(owner instanceof ServerPlayer player) || time % 10 != 0) {
			return;
		}

		Storm storm = Gales.nearest(level, player.getX(), player.getZ());
		double distance = storm == null ? Double.MAX_VALUE : storm.distance(time, player.getX(), player.getZ());
		float look = storm == null ? 0 : distance < Storm.EYE ? 0 : distance < Storm.EDGE ? 3 : distance < CLOUDING ? 2 : 1;
		CustomModelData shown = glass.get(DataComponents.CUSTOM_MODEL_DATA);
		if (shown == null || shown.getFloat(0) == null || shown.getFloat(0) != look) {
			glass.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(look), List.of(), List.of(), List.of()));
		}

		if (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
			player.sendOverlayMessage(read(player, storm, time, distance));
		}
	}

	static Component read(ServerPlayer player, @Nullable Storm storm, long time, double distance) {
		if (storm == null) {
			return Component.translatable("item.farshores.storm_glass.clear");
		}
		if (distance < Storm.EYE) {
			return Component.translatable("item.farshores.storm_glass.eye");
		}

		String arrow = Heading.arrow(player, storm.x(time), storm.z(time));
		return distance < Storm.EDGE
			? Component.translatable("item.farshores.storm_glass.inside", arrow, (int) (distance - Storm.EYE))
			: Component.translatable("item.farshores.storm_glass.near", arrow, (int) (distance - Storm.EDGE));
	}
}
