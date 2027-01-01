package io.farshores.voyage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.farshores.platform.OldTag;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * Points to the nearest island its holder has not set foot on. The target lives in the vanilla lodestone
 * component, so the item model can use the vanilla compass needle.
 */
public class HeartCompassItem extends Item {
	private static final int REACH = 9;
	/** As 1.20.1 wrote it. */
	private static final Codec<LodestoneTracker> OLD_TARGET = RecordCodecBuilder.<BlockPos>create(
		i -> i.group(Codec.INT.fieldOf("X").forGetter(BlockPos::getX), Codec.INT.fieldOf("Y").forGetter(BlockPos::getY), Codec.INT.fieldOf("Z").forGetter(BlockPos::getZ)).apply(i, BlockPos::new)
	).xmap(HeartCompassItem::bound, tracker -> tracker.target().map(GlobalPos::pos).orElse(BlockPos.ZERO));

	public HeartCompassItem(Item.Properties properties) {
		super(properties);
	}

	private static LodestoneTracker bound(BlockPos target) {
		return new LodestoneTracker(Optional.of(GlobalPos.of(Level.OVERWORLD, target)), false);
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
			compass.remove(DataComponents.LODESTONE_TRACKER);
			player.displayClientMessage(Component.translatable("item.farshores.heart_compass.still"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}

		BlockPos target = island.center(serverLevel);
		compass.set(DataComponents.LODESTONE_TRACKER, bound(target));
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

		LodestoneTracker tracker = OldTag.settle(stack, DataComponents.LODESTONE_TRACKER, "Island", OLD_TARGET);
		if (level.getGameTime() % 20 == 0 && tracker != null && tracker.target().isPresent() && owner instanceof Player player) {
			long island = new ChunkPos(tracker.target().get().pos()).toLong();
			if (Voyages.get(level).of(player.getUUID()).visited().contains(island)) {
				stack.remove(DataComponents.LODESTONE_TRACKER);
			}
		}
	}
}
