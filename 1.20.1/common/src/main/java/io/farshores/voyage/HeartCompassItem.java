package io.farshores.voyage;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Points to the nearest island its holder has not set foot on. Only the holder's own
 * voyages count, so the same compass points elsewhere in other hands.
 */
public class HeartCompassItem extends Item {
	private static final int REACH = 9;
	private static final String TARGET = "Island";

	public HeartCompassItem(Item.Properties properties) {
		super(properties);
	}

	/** Where the needle points, in the overworld, or null if it has let go. */
	public static @Nullable BlockPos target(ItemStack compass) {
		return compass.hasTag() && compass.getTag().contains(TARGET) ? NbtUtils.readBlockPos(compass.getTag().getCompound(TARGET)) : null;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}

		ItemStack compass = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(this, 60);
		IslandFinder.Island island = level.dimension() == Level.OVERWORLD
			? IslandFinder.nearest(serverLevel, player.blockPosition(), Voyages.get(serverLevel).of(player.getUUID()).visited(), REACH)
			: null;
		if (island == null) {
			compass.removeTagKey(TARGET);
			player.displayClientMessage(Component.translatable("item.farshores.heart_compass.still"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}

		BlockPos target = island.center(serverLevel);
		compass.getOrCreateTag().put(TARGET, NbtUtils.writeBlockPos(target));
		player.displayClientMessage(Component.translatable("item.farshores.heart_compass.settles", Logbook.bearing(player.blockPosition(), target)), true);
		level.playSound(null, player.blockPosition(), SoundEvents.CONDUIT_AMBIENT_SHORT, SoundSource.PLAYERS, 1.0F, 1.4F);
		VoyageGoals.award(serverPlayer, "heart_compass");
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}

	/** Once its holder has been ashore the needle lets go, so it never leads anyone back to an old find. */
	@Override
	public void inventoryTick(ItemStack stack, Level world, Entity owner, int slot, boolean selected) {
		if (!(world instanceof ServerLevel level)) {
			return;
		}

		BlockPos target = target(stack);
		if (level.getGameTime() % 20 == 0 && target != null && owner instanceof Player player) {
			long island = new ChunkPos(target).toLong();
			if (Voyages.get(level).of(player.getUUID()).visited().contains(island)) {
				stack.removeTagKey(TARGET);
			}
		}
	}
}
