package io.farshores.deep;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.platform.Nbt;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Digs the trench and puts in what lies on its floor: two vents whose updraught reaches the surface, two
 * diving bells that never came back up, and the Tenth Stone in the middle.
 */
public class TrenchPiece extends StructurePiece {
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	/** Sea plants are scattered up to this far into the next chunk. */
	private static final int PLANTED_FROM = 8;
	private static final int VENT_AT = 62;
	private static final int BELL_AT = 34;
	private static final int PAVED = 9;
	private static final int STONE_HEIGHT = 15;

	private final BlockPos center;
	private final int rim;
	private final int surface;
	private final double angle;
	private final long seed;
	private final TrenchShape shape;

	/**
	 * @param center middle of the trench floor
	 * @param rim Y of the sea floor above it
	 * @param surface Y of the highest layer of sea water
	 */
	public TrenchPiece(BlockPos center, int rim, int surface, double angle, long seed) {
		super(Trenches.PIECE, 0, new BoundingBox(
			center.getX() - TrenchShape.REACH, center.getY() - 6, center.getZ() - TrenchShape.REACH,
			center.getX() + TrenchShape.REACH, surface, center.getZ() + TrenchShape.REACH
		));
		this.center = center;
		this.rim = rim;
		this.surface = surface;
		this.angle = angle;
		this.seed = seed;
		this.shape = new TrenchShape(center.getX(), center.getZ(), angle, rim, center.getY(), seed);
	}

	public TrenchPiece(CompoundTag tag) {
		super(Trenches.PIECE, tag);
		this.center = Nbt.read(tag, "Center", BlockPos.CODEC).orElseThrow();
		this.rim = Nbt.intOr(tag, "Rim", 30);
		this.surface = Nbt.intOr(tag, "Surface", 62);
		this.angle = Nbt.doubleOr(tag, "Angle", 0);
		this.seed = Nbt.longOr(tag, "Seed", 0);
		this.shape = new TrenchShape(this.center.getX(), this.center.getZ(), this.angle, this.rim, this.center.getY(), this.seed);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		Nbt.store(tag, "Center", BlockPos.CODEC, this.center);
		tag.putInt("Rim", this.rim);
		tag.putInt("Surface", this.surface);
		tag.putDouble("Angle", this.angle);
		tag.putLong("Seed", this.seed);
	}

	public BlockPos center() {
		return this.center;
	}

	public boolean contains(BlockPos pos) {
		return pos.getY() < this.rim && pos.getY() > this.shape.floor(pos.getX(), pos.getZ());
	}

	/** The bell hanging in this half of the trench. */
	public BlockPos bell(boolean far) {
		int[] at = this.shape.onMiddle(far ? BELL_AT : -BELL_AT);
		return new BlockPos(at[0], this.shape.floor(at[0], at[1]) + 4, at[1]);
	}

	/** The mouth of the vent in this half of the trench. */
	public BlockPos vent(boolean far) {
		int[] at = this.shape.onMiddle(far ? VENT_AT : -VENT_AT);
		return new BlockPos(at[0], this.shape.floor(at[0], at[1]), at[1]);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		int minX = Math.max(chunkBB.minX(), this.boundingBox.minX());
		int maxX = Math.min(chunkBB.maxX(), this.boundingBox.maxX());
		int minZ = Math.max(chunkBB.minZ(), this.boundingBox.minZ());
		int maxZ = Math.min(chunkBB.maxZ(), this.boundingBox.maxZ());
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				this.dig(level, x, z);
			}
		}

		// Chunks decorated earlier may have been planted from this one, and the other way round.
		for (int x = minX - PLANTED_FROM; x <= maxX + PLANTED_FROM; x++) {
			for (int z = minZ - PLANTED_FROM; z <= maxZ + PLANTED_FROM; z++) {
				this.uproot(level, x, z);
			}
		}

		// A second pass, once every wall this chunk owns is standing.
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				this.growLichen(level, chunkBB, x, z);
			}
		}

		Random dice = new Random(this.seed);
		this.vent(level, chunkBB, this.vent(false));
		this.vent(level, chunkBB, this.vent(true));
		this.lostBell(level, chunkBB, this.bell(false), dice);
		this.lostBell(level, chunkBB, this.bell(true), dice);
		this.tenthStone(level, chunkBB, dice);
	}

	private void dig(WorldGenLevel level, int x, int z) {
		int floor = this.shape.floor(x, z);
		int lowestBeside = floor;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				lowestBeside = Math.min(lowestBeside, this.shape.floor(x + dx, z + dz));
			}
		}
		if (lowestBeside == Integer.MAX_VALUE) {
			return;
		}

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
		if (ground > floor) {
			for (int y = this.surface; y > floor; y--) {
				// Above the old sea floor this only clears kelp and the like, which has lost its footing.
				if (y <= ground || !level.getBlockState(pos.set(x, y, z)).is(Blocks.WATER)) {
					level.setBlock(pos.set(x, y, z), WATER, Block.UPDATE_CLIENTS);
				}
			}
		}

		// Face every wall the trench exposes, which also plugs any cave it would have opened.
		int top = Math.min(ground, floor);
		for (int y = top; y >= lowestBeside - 2 && y >= top - 90; y--) {
			level.setBlock(pos.set(x, y, z), this.rock(x, y, z, y == top && floor != Integer.MAX_VALUE), Block.UPDATE_CLIENTS);
		}
	}

	/** Nothing green grows where there is no daylight. */
	private void uproot(WorldGenLevel level, int x, int z) {
		int floor = this.shape.floor(x, z);
		if (floor > this.surface - 48) {
			return;
		}

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
		for (int i = 0; i < 12; i++, pos.move(Direction.UP)) {
			BlockState state = level.getBlockState(pos);
			if (state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT)) {
				level.setBlock(pos, WATER, Block.UPDATE_CLIENTS);
			}
		}
	}

	private BlockState rock(int x, int y, int z, boolean upward) {
		int mix = (int) Math.floorMod(((x * 31L + z * 17L + y * 13L) ^ ((long) x * z >> 2)) + this.seed, 12L);
		int below = this.surface - y;
		Block block;
		if (below < 45) {
			block = upward && mix < 7 ? Blocks.GRAVEL : mix < 8 ? Blocks.STONE : mix < 10 ? Blocks.ANDESITE : Blocks.TUFF;
		} else if (below < Trenches.DARK) {
			block = upward && mix < 4 ? Blocks.GRAVEL : mix < 5 ? Blocks.TUFF : mix < 9 ? Blocks.DEEPSLATE : Blocks.STONE;
		} else {
			block = upward && mix < 5 ? Blocks.MUD : mix < 8 ? Blocks.DEEPSLATE : mix < 10 ? Blocks.COBBLED_DEEPSLATE : Blocks.SMOOTH_BASALT;
		}

		return block.defaultBlockState();
	}

	/** Thin patches of lichen, the only honest light on the walls. */
	private void growLichen(WorldGenLevel level, BoundingBox chunkBB, int x, int z) {
		int floor = this.shape.floor(x, z);
		if (floor == Integer.MAX_VALUE) {
			return;
		}

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int y = floor + 1; y < this.rim - 6; y++) {
			// Clustered: whole areas have none.
			if (Math.sin(x * 0.21 + this.seed % 7) + Math.sin(y * 0.17) + Math.sin(z * 0.23) < 1.1 || Math.floorMod(x * 7 + y * 11 + z * 5, 4) != 0) {
				continue;
			}

			for (Direction side : Direction.Plane.HORIZONTAL) {
				BlockPos wall = pos.set(x, y, z).relative(side);
				if (chunkBB.isInside(wall) && level.getBlockState(pos).is(Blocks.WATER) && level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite())) {
					level.setBlock(
						pos, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(side), true).setValue(BlockStateProperties.WATERLOGGED, true), Block.UPDATE_CLIENTS
					);
					break;
				}
			}
		}
	}

	/** A cracked chimney over soul sand. Its bubbles break the surface, which is how you find a trench from above, and are the quick way home. */
	private void vent(WorldGenLevel level, BoundingBox box, BlockPos at) {
		BlockState bubbles = Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false);
		for (int dx = -2; dx <= 3; dx++) {
			for (int dz = -2; dz <= 3; dz++) {
				int x = at.getX() + dx;
				int z = at.getZ() + dz;
				double across = Math.hypot(dx - 0.5, dz - 0.5);
				if (across > 3.2) {
					continue;
				}

				boolean throat = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
				int chimney = throat ? 0 : across < 2 ? 1 + Math.floorMod(x * 5 + z * 3, 3) : Math.floorMod(x + z, 2);
				for (int y = at.getY() - 3; y <= at.getY() + chimney; y++) {
					put(level, box, x, y, z, (Math.floorMod(x + y + z, 5) == 0 ? Blocks.MAGMA_BLOCK : Blocks.BASALT).defaultBlockState());
				}
				if (throat) {
					put(level, box, x, at.getY(), z, Blocks.SOUL_SAND.defaultBlockState());
					for (int y = at.getY() + 1; y <= this.surface; y++) {
						put(level, box, x, y, z, bubbles);
					}
				}
			}
		}
	}

	/** Hung from a gallows of driftwood by whoever came down here first. It still holds air. */
	private void lostBell(WorldGenLevel level, BoundingBox box, BlockPos bell, Random dice) {
		boolean alongX = Math.abs(Math.sin(this.angle)) > 0.7;
		int ground = bell.getY() - 4;
		BlockState post = ModContent.DRIFTWOOD.defaultBlockState();
		BlockState beam = post.setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
		for (int side = -1; side <= 1; side += 2) {
			int x = bell.getX() + (alongX ? side * 3 : 0);
			int z = bell.getZ() + (alongX ? 0 : side * 3);
			for (int y = ground - 2; y <= bell.getY() + 1; y++) {
				put(level, box, x, y, z, post);
			}
		}
		for (int i = -3; i <= 3; i++) {
			put(level, box, bell.getX() + (alongX ? i : 0), bell.getY() + 1, bell.getZ() + (alongX ? 0 : i), beam);
		}
		put(level, box, bell.getX(), bell.getY(), bell.getZ(), ModContent.DIVING_BELL.defaultBlockState());
		this.chest(level, box, new BlockPos(bell.getX() + (alongX ? 1 : 2), ground + 1, bell.getZ() + (alongX ? 2 : 1)), "lost_bell", dice.nextLong());
	}

	private void tenthStone(WorldGenLevel level, BoundingBox box, Random dice) {
		int cx = this.center.getX();
		int cy = this.center.getY();
		int cz = this.center.getZ();
		for (int dx = -PAVED; dx <= PAVED; dx++) {
			for (int dz = -PAVED; dz <= PAVED; dz++) {
				double across = Math.hypot(dx, dz);
				int mix = dice.nextInt(8);
				if (across > PAVED + 0.3) {
					continue;
				}

				Block paving = across > 5.5 && across < 6.6 ? ModContent.SEA_GLASS : mix == 0 ? Blocks.MUD : mix < 3 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
				put(level, box, cx + dx, cy, cz + dz, paving.defaultBlockState());
				put(level, box, cx + dx, cy - 1, cz + dz, (paving == ModContent.SEA_GLASS && (dx + dz & 1) == 0 ? Blocks.SEA_LANTERN : Blocks.DEEPSLATE).defaultBlockState());
				for (int y = cy + 1; y <= cy + 5; y++) {
					put(level, box, cx + dx, y, cz + dz, WATER);
				}
			}
		}

		// The stone itself, three across at the foot and one at the tip, with a light inside that shows through its veins.
		for (int y = 0; y <= STONE_HEIGHT; y++) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					int mix = dice.nextInt(7);
					int corner = Math.abs(dx) + Math.abs(dz);
					if (y > STONE_HEIGHT - 2 && corner > 0 || y > STONE_HEIGHT - 6 && corner > 1 || y > 3 && corner > 1 && mix == 0) {
						continue;
					}
					boolean vein = corner == 1 && (y + dx + dz * 2) % 5 == 0;
					boolean core = corner == 0 && y > 0 && y < STONE_HEIGHT - 1;
					put(level, box, cx + dx, cy + y, cz + dz, (core ? Blocks.SEA_LANTERN : vein ? y < 4 ? Blocks.AMETHYST_BLOCK : ModContent.SEA_GLASS : mix < 3 ? Blocks.TUFF : mix < 5 ? Blocks.DEEPSLATE : Blocks.COBBLED_DEEPSLATE).defaultBlockState());
				}
			}
		}

		// And nine small ones, listening.
		for (int i = 0; i < 9; i++) {
			double angle = i * Math.PI * 2 / 9;
			int x = cx + (int) Math.round(Math.cos(angle) * 8);
			int z = cz + (int) Math.round(Math.sin(angle) * 8);
			int height = 1 + dice.nextInt(2);
			for (int y = 1; y <= height; y++) {
				put(level, box, x, cy + y, z, (y == height ? Blocks.TUFF : Blocks.MOSSY_COBBLESTONE).defaultBlockState());
			}
		}

		this.chest(level, box, new BlockPos(cx, cy + 1, cz + 3), "tenth_stone", dice.nextLong());
	}

	private void chest(WorldGenLevel level, BoundingBox box, BlockPos pos, String loot, long lootSeed) {
		put(level, box, pos.getX(), pos.getY() - 1, pos.getZ(), Blocks.DEEPSLATE_TILES.defaultBlockState());
		put(level, box, pos.getX(), pos.getY() + 1, pos.getZ(), WATER);
		if (put(level, box, pos.getX(), pos.getY(), pos.getZ(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, true).setValue(ChestBlock.FACING, Direction.SOUTH))
			&& level.getBlockEntity(pos) instanceof RandomizableContainer container) {
			container.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, FarShores.id("chests/" + loot)), lootSeed);
		}
	}

	private static boolean put(WorldGenLevel level, BoundingBox box, int x, int y, int z, BlockState state) {
		BlockPos pos = new BlockPos(x, y, z);
		return box.isInside(pos) && level.setBlock(pos, state, Block.UPDATE_CLIENTS);
	}
}
