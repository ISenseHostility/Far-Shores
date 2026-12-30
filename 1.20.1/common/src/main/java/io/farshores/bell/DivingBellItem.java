package io.farshores.bell;

import io.farshores.platform.Label;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class DivingBellItem extends Item {
	public DivingBellItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK) {
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		}

		BlockPos pos = hit.getBlockPos();
		if (!level.getFluidState(pos).is(FluidTags.WATER) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), player.getItemInHand(hand))) {
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		}

		if (level.isClientSide()) {
			return InteractionResultHolder.success(player.getItemInHand(hand));
		}

		BellLine.Result result = BellLine.lower(level, pos);
		if (result != BellLine.Result.LOWERED) {
			player.displayClientMessage(Component.translatable(result == BellLine.Result.TOO_SHALLOW ? "item.farshores.diving_bell.shallow" : "item.farshores.diving_bell.blocked"), true);
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}

		level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1.0F, 0.7F);
		level.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.6F, 0.8F);
		ItemStack stack = player.getItemInHand(hand);
		Label.use(stack, 1, player);
		return InteractionResultHolder.success(player.getItemInHand(hand));
	}
}
