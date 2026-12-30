package io.farshores.bell;

import com.mojang.serialization.MapCodec;
import io.farshores.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public class DivingBellBlock extends BaseEntityBlock {
	private static final VoxelShape SHAPE = box(0, 4, 0, 16, 16, 16);

	private static final MapCodec<DivingBellBlock> CODEC = simpleCodec(DivingBellBlock::new);

	public DivingBellBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<DivingBellBlock> codec() {
		return CODEC;
	}

	/** Shared by the bell and every length of its rope: an empty hand brings the lot back up. */
	static InteractionResult haulUp(Level level, BlockPos pos, Player player) {
		if (!level.isClientSide()) {
			if (!BellLine.haulUp(level, pos)) {
				return InteractionResult.PASS;
			}

			if (!player.hasInfiniteMaterials() || !player.getInventory().contains(new ItemStack(ModContent.DIVING_BELL_ITEM))) {
				player.getInventory().placeItemBackInInventory(new ItemStack(ModContent.DIVING_BELL_ITEM));
			}

			level.playSound(null, pos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return haulUp(level, pos, player);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return Fluids.WATER.getSource(false);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DivingBellBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, ModContent.DIVING_BELL_ENTITY, level.isClientSide() ? DivingBellBlockEntity::bubble : DivingBellBlockEntity::giveAir);
	}

	@Override
	public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
		return new ItemStack(ModContent.DIVING_BELL_ITEM);
	}
}
