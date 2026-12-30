package io.farshores.island;

import io.farshores.platform.Nbt;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A few broken columns on the sea floor around a chest, with one light still burning. */
public class SunkenCachePiece extends StructurePiece {
	private static final int REACH = 3;
	private final BlockPos floor;
	private final long seed;

	public SunkenCachePiece(BlockPos floor, long seed) {
		super(Islands.CACHE_PIECE, 0, new BoundingBox(floor.getX() - REACH, floor.getY() - 4, floor.getZ() - REACH, floor.getX() + REACH, floor.getY() + 6, floor.getZ() + REACH));
		this.floor = floor;
		this.seed = seed;
	}

	public SunkenCachePiece(CompoundTag tag) {
		super(Islands.CACHE_PIECE, tag);
		this.floor = Nbt.read(tag, "Floor", BlockPos.CODEC).orElseThrow();
		this.seed = Nbt.longOr(tag, "Seed", 0);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		Nbt.store(tag, "Floor", BlockPos.CODEC, this.floor);
		tag.putLong("Seed", this.seed);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		IslandPiece.Brush brush = new IslandPiece.Brush(level, chunkBB);
		Random dice = new Random(this.seed ^ 0xCAC4EL);
		int x = this.floor.getX();
		int y = this.floor.getY();
		int z = this.floor.getZ();
		for (int dx = -REACH; dx <= REACH; dx++) {
			for (int dz = -REACH; dz <= REACH; dz++) {
				boolean corner = Math.abs(dx) == REACH && Math.abs(dz) == REACH;
				BlockState paving = worn(dice);
				if (corner) {
					continue;
				}
				for (int down = 1; down <= 4; down++) {
					BlockPos under = new BlockPos(x + dx, y - down, z + dz);
					if (chunkBB.isInside(under) && !level.getBlockState(under).isSolidRender(level, under)) {
						level.setBlock(under, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
				brush.put(x + dx, y, z + dz, paving);
				// Clear any slope or rubble, so the chest can always be opened.
				for (int up = 1; up <= 3; up++) {
					brush.put(x + dx, y + up, z + dz, Blocks.WATER.defaultBlockState());
				}
			}
		}

		int lit = dice.nextInt(4);
		for (int i = 0; i < 4; i++) {
			int columnX = x + (i % 2 == 0 ? -2 : 2);
			int columnZ = z + (i < 2 ? -2 : 2);
			int height = i == lit ? 3 : 1 + dice.nextInt(3);
			for (int up = 1; up <= height; up++) {
				brush.put(columnX, y + up, columnZ, worn(dice));
			}
			if (i == lit) {
				brush.put(columnX, y + height + 1, columnZ, Blocks.SEA_LANTERN.defaultBlockState());
			}
		}

		BlockPos chest = new BlockPos(x, y + 1, z);
		if (brush.put(x, y + 1, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, true)) && level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity container) {
			container.setLootTable(IslandPiece.lootTable("sunken_cache"), dice.nextLong());
		}
	}

	private static BlockState worn(Random dice) {
		return switch (dice.nextInt(5)) {
			case 0 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
			case 1 -> Blocks.PRISMARINE.defaultBlockState();
			case 2 -> Blocks.STONE_BRICKS.defaultBlockState();
			default -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
		};
	}
}
