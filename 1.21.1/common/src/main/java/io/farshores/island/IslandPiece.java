package io.farshores.island;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.platform.Nbt;
import io.farshores.voyage.Logbook;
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
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Builds the island one chunk at a time. Everything random comes from the piece's own seed, in the same
 * order every time, so neighbouring chunks agree on where each palm and stone goes.
 */
public class IslandPiece extends StructurePiece {
	private static final int TALLEST = 24;
	private final IslandKind kind;
	private final BlockPos center;
	private final int radius;
	private final long seed;
	private final BlockPos cache;
	private final IslandShape shape;

	/** @param center middle of the island, at the highest layer of sea water */
	public IslandPiece(IslandKind kind, BlockPos center, int radius, long seed, int floor, BlockPos cache) {
		super(Islands.ISLAND_PIECE, 0, bounds(center, radius, floor));
		this.kind = kind;
		this.center = center;
		this.radius = radius;
		this.seed = seed;
		this.cache = cache;
		this.shape = new IslandShape(center.getX(), center.getZ(), radius, kind, seed);
	}

	public IslandPiece(CompoundTag tag) {
		super(Islands.ISLAND_PIECE, tag);
		this.kind = Nbt.read(tag, "Kind", IslandKind.CODEC).orElse(IslandKind.CASTAWAY);
		this.center = Nbt.read(tag, "Center", BlockPos.CODEC).orElseThrow();
		this.radius = Nbt.intOr(tag, "Radius", 12);
		this.seed = Nbt.longOr(tag, "Seed", 0);
		this.cache = Nbt.read(tag, "Cache", BlockPos.CODEC).orElse(this.center);
		this.shape = new IslandShape(this.center.getX(), this.center.getZ(), this.radius, this.kind, this.seed);
	}

	private static BoundingBox bounds(BlockPos center, int radius, int floor) {
		int reach = (int) (radius * 1.27) + IslandShape.SKIRT;
		int bottom = Math.min(floor, center.getY() - 30) - 8;
		return new BoundingBox(center.getX() - reach, bottom, center.getZ() - reach, center.getX() + reach, center.getY() + TALLEST, center.getZ() + reach);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		Nbt.store(tag, "Kind", IslandKind.CODEC, this.kind);
		Nbt.store(tag, "Center", BlockPos.CODEC, this.center);
		tag.putInt("Radius", this.radius);
		tag.putLong("Seed", this.seed);
		Nbt.store(tag, "Cache", BlockPos.CODEC, this.cache);
	}

	public IslandKind kind() {
		return this.kind;
	}

	public BlockPos center() {
		return this.center;
	}

	public BlockPos cache() {
		return this.cache;
	}

	/** True on the island itself or in the shallows just off it. */
	public boolean isAshore(BlockPos pos) {
		return pos.getY() > this.center.getY() - 4 && this.shape.fromCenter(pos.getX(), pos.getZ()) < 1.25;
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		this.raiseGround(level, chunkBB);
		Brush brush = new Brush(level, chunkBB);
		Random dice = new Random(this.seed);
		switch (this.kind) {
			case CASTAWAY -> this.castaway(brush, dice);
			case LANTERN -> this.lantern(brush, dice);
			case STONES -> this.stones(brush, dice);
		}
	}

	private void raiseGround(WorldGenLevel level, BoundingBox chunkBB) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = Math.max(chunkBB.minX(), this.boundingBox.minX());
		int maxX = Math.min(chunkBB.maxX(), this.boundingBox.maxX());
		int minZ = Math.max(chunkBB.minZ(), this.boundingBox.minZ());
		int maxZ = Math.min(chunkBB.maxZ(), this.boundingBox.maxZ());
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
				int top = this.shape.top(x, z, this.center.getY());
				double t = this.shape.fromCenter(x, z);
				for (int y = top; y > floor && y > level.getMinBuildHeight(); y--) {
					level.setBlock(pos.set(x, y, z), this.ground(x, y, z, top - y, t), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	private BlockState ground(int x, int y, int z, int below, double t) {
		int mix = (int) Math.floorMod(x * 31L + z * 17L + y * 7L + ((long) x * z) / 3 + this.seed, 10L);
		boolean dry = y >= this.center.getY();
		return switch (this.kind) {
			case CASTAWAY -> {
				if (t < 0.55 && below < 3) {
					yield (below == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState();
				}
				yield (below < 3 ? Blocks.SAND : below < 6 ? Blocks.SANDSTONE : Blocks.STONE).defaultBlockState();
			}
			case LANTERN -> {
				if (t < 0.9 && dry && below < 4) {
					yield (below > 0 ? Blocks.DIRT : mix < 6 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState();
				}
				yield (below < 2 ? (mix < 4 ? Blocks.SAND : Blocks.GRAVEL) : mix < 2 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE).defaultBlockState();
			}
			case STONES -> {
				if (t > 0.92 && below < 2) {
					yield (mix < 7 ? Blocks.GRAVEL : Blocks.STONE).defaultBlockState();
				}
				yield (mix < 4 ? Blocks.STONE : mix < 7 ? Blocks.ANDESITE : mix < 9 ? Blocks.TUFF : below == 0 ? Blocks.MOSS_BLOCK : Blocks.COBBLESTONE).defaultBlockState();
			}
		};
	}

	// ---- Castaway cay

	private void castaway(Brush brush, Random dice) {
		int x = this.center.getX();
		int z = this.center.getZ();
		int ground = this.topAt(x, z);

		// Hay under the fire makes the tall smoke column you can steer by from far off.
		brush.put(x, ground, z, Blocks.HAY_BLOCK.defaultBlockState());
		brush.put(x, ground + 1, z, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));

		BlockState post = ModContent.DRIFTWOOD.defaultBlockState();
		BlockState roof = ModContent.DRIFTWOOD_SLAB.defaultBlockState();
		for (int dx = -1; dx <= 1; dx++) {
			brush.put(x + dx, ground + 1, z - 4, ModContent.DRIFTWOOD_PLANKS.defaultBlockState());
			brush.put(x + dx, ground + 2, z - 4, roof.setValue(SlabBlock.TYPE, SlabType.TOP));
			brush.put(x + dx, ground + 3, z - 3, roof);
			brush.put(x + dx, ground + 3, z - 2, roof);
		}
		for (int side = -1; side <= 1; side += 2) {
			brush.put(x + side, ground + 1, z - 2, post);
			brush.put(x + side, ground + 2, z - 2, post);
		}
		brush.barrel(new BlockPos(x - 1, ground + 1, z - 3), Direction.UP, "castaway_camp", dice.nextLong());
		brush.put(x, ground + 1, z - 3, Blocks.WHITE_CARPET.defaultBlockState());
		this.logbook(brush, new BlockPos(x + 3, ground + 1, z), Direction.WEST);

		for (int i = 0; i < 5; i++) {
			double angle = (i + dice.nextDouble() * 0.7) * Math.PI * 2 / 5;
			this.palm(brush, dice, angle, this.radius * (0.55 + dice.nextDouble() * 0.2));
		}
		this.strandedLogs(brush, dice, 8);
		this.scatter(brush, dice, 14, 0.5, Blocks.SHORT_GRASS.defaultBlockState());
	}

	private void palm(Brush brush, Random dice, double angle, double distance) {
		int x = this.center.getX() + (int) Math.round(Math.cos(angle) * distance);
		int z = this.center.getZ() + (int) Math.round(Math.sin(angle) * distance);
		int height = 5 + dice.nextInt(3);
		int y = this.topAt(x, z);
		// Palms lean out over the water, along one axis so the trunk never breaks at a corner.
		boolean alongX = Math.abs(Math.cos(angle)) > Math.abs(Math.sin(angle));
		double lean = 0.25 + dice.nextDouble() * 0.2;
		int topX = x;
		int topZ = z;
		for (int i = 1; i <= height; i++) {
			double out = lean * i * i / height;
			topX = x + (alongX ? (int) Math.round(Math.signum(Math.cos(angle)) * out) : 0);
			topZ = z + (alongX ? 0 : (int) Math.round(Math.signum(Math.sin(angle)) * out));
			brush.put(topX, y + i, topZ, Blocks.JUNGLE_LOG.defaultBlockState());
		}

		BlockState leaf = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		int crown = y + height + 1;
		brush.put(topX, crown, topZ, leaf);
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			int dx = direction.getStepX();
			int dz = direction.getStepZ();
			brush.put(topX + dx, crown, topZ + dz, leaf);
			brush.put(topX + dx * 2, crown, topZ + dz * 2, leaf);
			brush.put(topX + dx * 3, crown - 1, topZ + dz * 3, leaf);
			// The diagonal between this frond and the next.
			brush.put(topX + dx - dz, crown - 1, topZ + dz + dx, leaf);
			brush.put(topX + (dx - dz) * 2, crown - 1, topZ + (dz + dx) * 2, leaf);
		}
	}

	private void strandedLogs(Brush brush, Random dice, int count) {
		for (int i = 0; i < count; i++) {
			double angle = (i + dice.nextDouble()) * Math.PI * 2 / count;
			boolean alongX = dice.nextBoolean();
			int length = 2 + dice.nextInt(3);
			int[] shore = this.shoreline(angle);
			BlockState log = ModContent.DRIFTWOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z);
			for (int step = 0; step < length; step++) {
				int x = shore[0] + (alongX ? step : 0);
				int z = shore[1] + (alongX ? 0 : step);
				brush.put(x, Math.max(this.topAt(x, z) + 1, this.center.getY()), z, log);
			}
		}
	}

	private int[] shoreline(double angle) {
		int distance = this.radius / 2;
		int x;
		int z;
		do {
			distance++;
			x = this.center.getX() + (int) Math.round(Math.cos(angle) * distance);
			z = this.center.getZ() + (int) Math.round(Math.sin(angle) * distance);
		} while (this.shape.fromCenter(x, z) < 0.97);
		return new int[] {x, z};
	}

	// ---- Lantern isle

	private void lantern(Brush brush, Random dice) {
		int x = this.center.getX();
		int z = this.center.getZ();
		int ground = this.topAt(x, z);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				brush.put(x + dx, ground, z + dz, (dice.nextBoolean() ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState());
			}
		}
		// Tall enough for the lamp to clear the trees and be seen from the sea.
		int lamp = 10;
		for (int i = 1; i < lamp; i++) {
			brush.put(x, ground + i, z, (i == 3 || i == lamp - 1 ? Blocks.CHISELED_STONE_BRICKS : dice.nextBoolean() ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS).defaultBlockState());
		}
		brush.put(x, ground + lamp, z, Blocks.SEA_LANTERN.defaultBlockState());
		brush.put(x, ground + lamp + 1, z, Blocks.STONE_BRICK_SLAB.defaultBlockState());
		this.logbook(brush, new BlockPos(x, ground + 1, z + 2), Direction.SOUTH);
		brush.barrel(new BlockPos(x - 2, ground + 1, z), Direction.UP, "lantern_shrine", dice.nextLong());

		for (int i = 0; i < 9; i++) {
			double angle = (i + dice.nextDouble() * 0.6) * Math.PI * 2 / 9;
			this.willow(brush, dice, angle, this.radius * (i % 2 == 0 ? 0.72 : 0.5));
		}

		for (int patch = 0; patch < 22; patch++) {
			double angle = dice.nextDouble() * Math.PI * 2;
			double distance = this.radius * (0.25 + dice.nextDouble() * 0.55);
			int patchX = x + (int) (Math.cos(angle) * distance);
			int patchZ = z + (int) (Math.sin(angle) * distance);
			for (int flower = 0; flower < 7; flower++) {
				this.plant(brush, patchX + dice.nextInt(5) - 2, patchZ + dice.nextInt(5) - 2, ModContent.MOONBELL.defaultBlockState());
			}
		}
		this.scatter(brush, dice, 60, 0.85, Blocks.FERN.defaultBlockState());
		this.scatter(brush, dice, 40, 0.85, Blocks.MOSS_CARPET.defaultBlockState());
	}

	private void willow(Brush brush, Random dice, double angle, double distance) {
		int x = this.center.getX() + (int) Math.round(Math.cos(angle) * distance);
		int z = this.center.getZ() + (int) Math.round(Math.sin(angle) * distance);
		int y = this.topAt(x, z);
		int height = 5 + dice.nextInt(3);
		BlockState leaf = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		BlockState bloom = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				double across = dx * dx + dz * dz;
				boolean blooming = dice.nextInt(9) == 0;
				int trail = dice.nextInt(4);
				if (across > 11) {
					continue;
				}
				for (int dy = -1; dy <= 2; dy++) {
					if (across / 11 + dy * dy / 5.0 <= 1.1) {
						brush.fill(x + dx, y + height + dy, z + dz, blooming ? bloom : leaf);
					}
				}
				// Trailing branches around the rim.
				if (across > 6) {
					for (int hang = 0; hang < trail; hang++) {
						brush.fill(x + dx, y + height - 2 - hang, z + dz, leaf);
					}
				}
			}
		}
		for (int i = 1; i <= height; i++) {
			brush.put(x, y + i, z, Blocks.DARK_OAK_LOG.defaultBlockState());
		}
	}

	// ---- Choir stones

	private void stones(Brush brush, Random dice) {
		int x = this.center.getX();
		int z = this.center.getZ();
		int ground = this.topAt(x, z);
		int sea = this.center.getY();

		// A pool level with the sea, lit from under its glass floor.
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				int across = dx * dx + dz * dz;
				if (across > 10) {
					continue;
				}
				for (int y = ground + 1; y > sea; y--) {
					brush.put(x + dx, y, z + dz, Blocks.AIR.defaultBlockState());
				}
				brush.put(x + dx, sea, z + dz, Blocks.WATER.defaultBlockState());
				brush.put(x + dx, sea - 1, z + dz, Blocks.WATER.defaultBlockState());
				brush.put(x + dx, sea - 2, z + dz, ModContent.SEA_GLASS.defaultBlockState());
				brush.put(x + dx, sea - 3, z + dz, (across <= 5 ? Blocks.SEA_LANTERN : Blocks.DARK_PRISMARINE).defaultBlockState());
			}
		}

		int count = 9;
		for (int i = 0; i < count; i++) {
			double angle = i * Math.PI * 2 / count + dice.nextDouble() * 0.12;
			int stoneX = x + (int) Math.round(Math.cos(angle) * 7.5);
			int stoneZ = z + (int) Math.round(Math.sin(angle) * 7.5);
			int height = 4 + dice.nextInt(4);
			boolean alongX = Math.abs(Math.sin(angle)) > 0.7;
			this.standingStone(brush, dice, stoneX, stoneZ, height, true);
			this.standingStone(brush, dice, stoneX + (alongX ? 1 : 0), stoneZ + (alongX ? 0 : 1), height - 1 - dice.nextInt(2), false);
		}

		this.logbook(brush, new BlockPos(x, ground + 1, z + 5), Direction.SOUTH);
		brush.barrel(new BlockPos(x + 2, ground + 1, z + 5), Direction.UP, "choir_offering", dice.nextLong());
	}

	private void standingStone(Brush brush, Random dice, int x, int z, int height, boolean sings) {
		int ground = this.topAt(x, z);
		for (int i = 0; i <= height; i++) {
			int mix = dice.nextInt(6);
			Block block = sings && i == 2 ? Blocks.AMETHYST_BLOCK : mix < 3 ? Blocks.TUFF : mix < 5 ? Blocks.ANDESITE : Blocks.MOSSY_COBBLESTONE;
			brush.put(x, ground + i, z, block.defaultBlockState());
		}
	}

	// ---- Shared

	private int topAt(int x, int z) {
		return this.shape.top(x, z, this.center.getY());
	}

	private void logbook(Brush brush, BlockPos pos, Direction facing) {
		if (brush.put(pos.getX(), pos.getY(), pos.getZ(), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true))
			&& brush.level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
			lectern.setBook(Logbook.write(this.kind, pos, this.cache));
		}
	}

	private void scatter(Brush brush, Random dice, int tries, double reach, BlockState plant) {
		for (int i = 0; i < tries; i++) {
			double angle = dice.nextDouble() * Math.PI * 2;
			double distance = Math.sqrt(dice.nextDouble()) * this.radius * reach;
			this.plant(brush, this.center.getX() + (int) (Math.cos(angle) * distance), this.center.getZ() + (int) (Math.sin(angle) * distance), plant);
		}
	}

	private void plant(Brush brush, int x, int z, BlockState plant) {
		BlockPos pos = new BlockPos(x, this.topAt(x, z) + 1, z);
		if (brush.box.isInside(pos) && brush.level.isEmptyBlock(pos) && plant.canSurvive(brush.level, pos)) {
			brush.level.setBlock(pos, plant, Block.UPDATE_CLIENTS);
		}
	}

	/** Writes blocks, ignoring any that belong to a chunk other than the one being built. */
	record Brush(WorldGenLevel level, BoundingBox box) {
		boolean put(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			return this.box.isInside(pos) && this.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
		}

		void fill(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (this.box.isInside(pos) && this.level.isEmptyBlock(pos)) {
				this.level.setBlock(pos, state, Block.UPDATE_CLIENTS);
			}
		}

		void barrel(BlockPos pos, Direction facing, String loot, long lootSeed) {
			if (this.put(pos.getX(), pos.getY(), pos.getZ(), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing))
				&& this.level.getBlockEntity(pos) instanceof RandomizableContainer container) {
				container.setLootTable(lootTable(loot), lootSeed);
			}
		}
	}

	static ResourceKey<LootTable> lootTable(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, FarShores.id("chests/" + name));
	}
}
