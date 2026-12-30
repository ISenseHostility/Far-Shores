package io.farshores;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Shut by day, open and glowing by night. Bone meal drops another, so one is enough to start a garden. */
public class MoonbellBlock extends FlowerBlock implements BonemealableBlock {
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

	public MoonbellBlock(BlockBehaviour.Properties properties) {
		super(MobEffects.NIGHT_VISION, 12, properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(OPEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(OPEN);
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		this.followTheSky(state, level, pos, random);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		this.followTheSky(state, level, pos, random);
	}

	private void followTheSky(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean open = level.isDarkOutside();
		if (state.getValue(OPEN) == open) {
			return;
		}

		level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
		// One flower wakes its neighbours, so a patch opens in a slow ripple.
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 2, 3))) {
			BlockState other = level.getBlockState(near);
			if (other.is(this) && other.getValue(OPEN) != open) {
				level.scheduleTick(near.immutable(), this, 5 + random.nextInt(30));
			}
		}
	}

	@Override
	public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
		return true;
	}

	@Override
	public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
		return true;
	}

	@Override
	public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
		popResource(level, pos, new net.minecraft.world.item.ItemStack(this));
	}
}
