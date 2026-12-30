package io.farshores.bell;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
		if (hit.getType() != HitResult.Type.BLOCK) {
			return InteractionResult.PASS;
		}

		BlockPos pos = hit.getBlockPos();
		if (!level.getFluidState(pos).is(FluidTags.WATER) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), player.getItemInHand(hand))) {
			return InteractionResult.PASS;
		}

		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		BellLine.Result result = BellLine.lower(level, pos);
		if (result != BellLine.Result.LOWERED) {
			player.sendOverlayMessage(Component.translatable(result == BellLine.Result.TOO_SHALLOW ? "item.farshores.diving_bell.shallow" : "item.farshores.diving_bell.blocked"));
			return InteractionResult.FAIL;
		}

		level.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS, 1.0F, 0.7F);
		level.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.6F, 0.8F);
		ItemStack stack = player.getItemInHand(hand);
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}
}
