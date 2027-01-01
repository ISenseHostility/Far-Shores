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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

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
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}

		ItemStack compass = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(compass, 60);
		IslandFinder.Island island = level.dimension() == Level.OVERWORLD
			? IslandFinder.nearest(serverLevel, player.blockPosition(), Voyages.get(serverLevel).of(player.getUUID()).visited(), REACH)
			: null;
		if (island == null) {
			compass.remove(DataComponents.LODESTONE_TRACKER);
			player.sendOverlayMessage(Component.translatable("item.farshores.heart_compass.still"));
			return InteractionResult.FAIL;
		}

		BlockPos target = island.center(serverLevel);
		compass.set(DataComponents.LODESTONE_TRACKER, bound(target));
		player.sendOverlayMessage(Component.translatable("item.farshores.heart_compass.settles", Logbook.bearing(player.blockPosition(), target)));
		level.playSound(null, player.blockPosition(), SoundEvents.CONDUIT_AMBIENT_SHORT, SoundSource.PLAYERS, 1.0F, 1.4F);
		VoyageGoals.award(serverPlayer, "heart_compass");
		return InteractionResult.SUCCESS;
	}

	/** Once its holder has been ashore the needle lets go, so it never leads anyone back to an old find. */
	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		LodestoneTracker tracker = OldTag.settle(stack, DataComponents.LODESTONE_TRACKER, "Island", OLD_TARGET);
		if (level.getGameTime() % 20 == 0 && tracker != null && tracker.target().isPresent() && owner instanceof Player player) {
			long island = ChunkPos.containing(tracker.target().get().pos()).pack();
			if (Voyages.get(level).of(player.getUUID()).visited().contains(island)) {
				stack.remove(DataComponents.LODESTONE_TRACKER);
			}
		}
	}
}
