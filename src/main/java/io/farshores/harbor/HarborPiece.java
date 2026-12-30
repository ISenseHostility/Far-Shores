package io.farshores.harbor;

import io.farshores.FarShores;
import io.farshores.ModContent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Lays out and builds a harbor. Worked out in its own coordinates: x runs across, z runs in from the pier at
 * the seaward end, and y counts up from the deck, which stands one block clear of the water. In blocks that face
 * somewhere, "north" is therefore inland and "south" is out to sea; the game turns them round to suit the harbor.
 */
public class HarborPiece extends StructurePiece {
	static final int WIDTH = 37;
	static final int LENGTH = 54;
	private static final int BELOW = 40;
	private static final int ABOVE = 30;
	/** The middle of the boardwalk. */
	private static final int WALK = 23;
	private static final int PLOT = 11;
	private static final int TOWER_X = 6;
	private static final int TOWER_Z = 6;
	private static final int TOWER_HEIGHT = 18;

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState PLANKS = ModContent.DRIFTWOOD_PLANKS.defaultBlockState();
	private static final BlockState LOG = ModContent.DRIFTWOOD.defaultBlockState();
	private static final BlockState FENCE = Blocks.SPRUCE_FENCE.defaultBlockState();
	private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState();
	private static final BlockState HANGING = LANTERN.setValue(LanternBlock.HANGING, true);

	private enum Building {
		OFFICE, DWELLING, FISH_HOUSE, CHANDLERY, GARDEN, NOTHING
	}

	private final long seed;
	private final Building[] plots = new Building[6];

	/** @param sea the first layer of air above the water, which is where the deck goes */
	public HarborPiece(int centerX, int sea, int centerZ, Direction facing, long seed) {
		super(Harbors.PIECE, 0, bounds(centerX, sea, centerZ, facing));
		this.setOrientation(facing);
		this.seed = seed;
		this.plan();
	}

	public HarborPiece(CompoundTag tag) {
		super(Harbors.PIECE, tag);
		this.seed = tag.getLongOr("Seed", 0);
		this.plan();
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Seed", this.seed);
	}

	private static BoundingBox bounds(int x, int sea, int z, Direction facing) {
		boolean along = facing.getAxis() == Direction.Axis.Z;
		int w = along ? WIDTH : LENGTH;
		int l = along ? LENGTH : WIDTH;
		return new BoundingBox(x - w / 2, sea - BELOW, z - l / 2, x - w / 2 + w - 1, sea + ABOVE, z - l / 2 + l - 1);
	}

	/** The office always stands by the pier. What fills the other plots, and in what order, differs from one harbor to the next. */
	private void plan() {
		Random dice = new Random(this.seed);
		List<Building> others = new ArrayList<>(List.of(Building.DWELLING, Building.DWELLING, Building.FISH_HOUSE, Building.CHANDLERY, Building.GARDEN));
		if (dice.nextInt(3) == 0) {
			others.set(dice.nextBoolean() ? 3 : 4, Building.NOTHING);
		}
		Collections.shuffle(others, dice);
		int office = dice.nextInt(2);
		for (int i = 0, next = 0; i < this.plots.length; i++) {
			this.plots[i] = i == office ? Building.OFFICE : others.get(next++);
		}
	}

	/** Plots 0, 2 and 4 run up one side of the boardwalk; 1, 3 and 5 up the other, a little further along. */
	private static int plotZ(int plot) {
		return 11 + plot / 2 * 14 + plot % 2 * 3;
	}

	private int officePlot() {
		return this.plots[0] == Building.OFFICE ? 0 : 1;
	}

	private BlockPos world(int x, int y, int z) {
		return this.getWorldPos(x, y + BELOW, z).immutable();
	}

	/** The end of the pier, where a boat comes in. */
	public BlockPos dock() {
		return this.world(WALK, 1, 2);
	}

	/** Where the harbormaster stands. */
	public BlockPos desk() {
		return this.onPlot(this.officePlot(), 5, 1, 5);
	}

	/** Where to stand to speak to them. */
	public BlockPos counter() {
		return this.onPlot(this.officePlot(), 3, 1, 5);
	}

	public BlockPos lamp() {
		return this.world(TOWER_X, TOWER_HEIGHT + 3, TOWER_Z);
	}

	/** Looking at the harbor from here shows most of it, for the pictures. */
	public BlockPos seen(int across, int up, int out) {
		return this.world(WALK + across, up, -out);
	}

	private BlockPos onPlot(int plot, int u, int y, int v) {
		return this.world(plotX(plot, u), y, plotZ(plot) + v);
	}

	private static int plotX(int plot, int u) {
		return plot % 2 == 0 ? WALK - 2 - u : WALK + 2 + u;
	}

	// ---- Building

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		Site site = new Site(level, chunkBB, new Random(this.seed * 31 + 7));
		this.pier(site);
		this.lighthouse(site);
		for (int plot = 0; plot < this.plots.length; plot++) {
			Building building = this.plots[plot];
			if (building != Building.NOTHING) {
				this.platform(site, plot);
				if (building == Building.GARDEN) {
					this.garden(site, plot);
				} else {
					this.house(site, plot, building);
				}
			}
		}
		this.lights(site);
		this.people(level, chunkBB);
	}

	/** Puts blocks down in harbor coordinates, and only those that fall in the chunk being built. */
	private final class Site {
		private final WorldGenLevel level;
		private final BoundingBox box;
		private final Random dice;

		private Site(WorldGenLevel level, BoundingBox box, Random dice) {
			this.level = level;
			this.box = box;
			this.dice = dice;
		}

		private void put(int x, int y, int z, BlockState state) {
			HarborPiece.this.placeBlock(this.level, state, x, y + BELOW, z, this.box);
			BlockPos pos = HarborPiece.this.world(x, y, z);
			if (state.getBlock() instanceof CrossCollisionBlock && this.box.isInside(pos)) {
				// Panes, bars and railings join up with their neighbours once the chunk is finished.
				this.level.getChunk(pos).markPosForPostProcessing(pos);
			}
		}

		/** Mostly driftwood, with a darker board here and there where something was mended. */
		private void deck(int x, int z) {
			this.put(x, 0, z, this.dice.nextInt(7) == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : PLANKS);
			for (int y = 1; y < 5; y++) {
				this.clear(x, y, z);
			}
		}

		/** Takes away anything that was sticking out of the water, such as a wreck. */
		private void clear(int x, int y, int z) {
			BlockPos pos = HarborPiece.this.world(x, y, z);
			if (this.box.isInside(pos) && !this.level.isEmptyBlock(pos)) {
				this.level.setBlock(pos, AIR, Block.UPDATE_CLIENTS);
			}
		}

		/** A stilt, from just under the deck to the sea floor. */
		private void stilt(int x, int z, BlockState state) {
			for (int y = -1; y > -BELOW + 2; y--) {
				BlockPos pos = HarborPiece.this.world(x, y, z);
				if (!this.box.isInside(pos)) {
					return;
				}

				BlockState there = this.level.getBlockState(pos);
				boolean soft = there.isAir() || there.liquid() || there.canBeReplaced() || there.is(Blocks.KELP) || there.is(Blocks.KELP_PLANT) || there.is(Blocks.SEA_PICKLE);
				if (!soft) {
					return;
				}
				this.put(x, y, z, state);
			}
		}

		private void container(int x, int y, int z, BlockState state, String loot, long lootSeed) {
			this.put(x, y, z, state);
			BlockPos pos = HarborPiece.this.world(x, y, z);
			if (this.box.isInside(pos) && this.level.getBlockEntity(pos) instanceof RandomizableContainer container) {
				container.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, FarShores.id("chests/" + loot)), lootSeed);
			}
		}
	}

	private void pier(Site site) {
		for (int z = 0; z < LENGTH - 2; z++) {
			for (int x = WALK - 1; x <= WALK + 1; x++) {
				site.deck(x, z);
			}
			if (z % 5 == 2) {
				site.stilt(WALK - 1, z, LOG);
				site.stilt(WALK + 1, z, LOG);
			}
		}
		// The head of the pier, crossing the end of the boardwalk.
		for (int x = WALK - 11; x <= WALK + 11; x++) {
			for (int z = 0; z <= 2; z++) {
				site.deck(x, z);
			}
			if ((x - WALK) % 5 == 0 && x != WALK) {
				site.stilt(x, 0, LOG);
				site.stilt(x, 2, LOG);
				site.put(x, 1, 0, LOG);
			}
		}
		// Two low landing stages, level with the water, with steps up from each.
		for (int side = -1; side <= 1; side += 2) {
			for (int out = 2; out <= 5; out++) {
				for (int z = 4; z <= 8; z++) {
					int x = WALK + side * out;
					boolean step = out == 2 && z >= 5 && z <= 7;
					if (step) {
						site.put(x, 0, z, stairs(ModContent.DRIFTWOOD_STAIRS, side < 0 ? Direction.EAST : Direction.WEST));
						site.put(x, -1, z, PLANKS);
					} else {
						site.put(x, -1, z, ModContent.DRIFTWOOD_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP).setValue(SlabBlock.WATERLOGGED, true));
						site.clear(x, 0, z);
					}
				}
			}
			site.stilt(WALK + side * 5, 4, LOG);
			site.stilt(WALK + side * 5, 8, LOG);
			site.put(WALK + side * 5, 0, 4, LOG);
			site.put(WALK + side * 5, 0, 8, LOG);
		}
		this.crates(site, WALK - 9, 1, 1);
		this.crates(site, WALK + 7, 1, 1);
	}

	/** Freight waiting on the quay. */
	private void crates(Site site, int x, int y, int z) {
		BlockState crate = ModContent.CRATE.defaultBlockState();
		site.put(x, y, z, crate);
		site.put(x + 1, y, z, site.dice.nextBoolean() ? crate : Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		if (site.dice.nextBoolean()) {
			site.put(x, y + 1, z, crate);
		}
		if (site.dice.nextInt(3) > 0) {
			site.put(x + 1, y, z + 1, crate);
		}
	}

	private void platform(Site site, int plot) {
		int z0 = plotZ(plot);
		for (int u = 0; u < PLOT; u++) {
			for (int v = 0; v < PLOT; v++) {
				site.deck(plotX(plot, u), z0 + v);
				if (u % 5 == 0 && v % 5 == 0) {
					site.stilt(plotX(plot, u), z0 + v, LOG);
				}
				boolean outer = u == PLOT - 1 || (v == 0 || v == PLOT - 1) && u > 0;
				if (outer) {
					site.put(plotX(plot, u), 1, z0 + v, FENCE);
				}
				// The far corners would be dark otherwise.
				if (u == PLOT - 1 && (v == 0 || v == PLOT - 1)) {
					site.put(plotX(plot, u), 2, z0 + v, LANTERN);
				}
			}
		}
	}

	private void house(Site site, int plot, Building kind) {
		int z0 = plotZ(plot);
		// Which way "away from the boardwalk" and "towards it" are on this side.
		Direction away = plot % 2 == 0 ? Direction.WEST : Direction.EAST;
		Direction towards = away.getOpposite();
		boolean open = kind == Building.OFFICE;
		for (int u = 2; u <= 9; u++) {
			for (int v = 1; v <= 9; v++) {
				int x = plotX(plot, u);
				int z = z0 + v;
				boolean wallU = u == 2 || u == 9;
				boolean wallV = v == 1 || v == 9;
				boolean corner = wallU && wallV;
				for (int y = 1; y <= 9; y++) {
					// Gable ends follow the roof up.
					int eaves = 4 + Math.min(v, 10 - v);
					boolean wall = corner ? y <= 5 : wallU && y < eaves || wallV && y <= 4;
					boolean window = !corner && y >= 2 && y <= 3 && (wallU && (v == 3 || v == 7) && !(u == 2 && open) || wallV && (u == 4 || u == 7));
					boolean doorway = u == 2 && (open ? v >= 3 && v <= 7 && y <= 3 : v == 5 && y <= 2);
					if (doorway) {
						site.put(x, y, z, AIR);
					} else if (window) {
						site.put(x, y, z, Blocks.GLASS_PANE.defaultBlockState());
					} else if (wall) {
						site.put(x, y, z, corner ? LOG : y == 1 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : PLANKS);
					} else if (y < eaves) {
						site.put(x, y, z, AIR);
					}
				}
				site.put(x, 0, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
			}
		}
		this.roof(site, plot);
		if (!open) {
			int x = plotX(plot, 2);
			BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, away);
			site.put(x, 1, z0 + 5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			site.put(x, 2, z0 + 5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		}
		for (int v = 2; v <= 8; v++) {
			site.put(plotX(plot, 5), 5, z0 + v, beam(Direction.Axis.Z));
		}
		site.put(plotX(plot, 5), 4, z0 + 5, HANGING);
		// And another outside, over the door.
		site.put(plotX(plot, 1), 4, z0 + 5, beam(Direction.Axis.X));
		site.put(plotX(plot, 1), 3, z0 + 5, HANGING);

		switch (kind) {
			case OFFICE -> this.office(site, plot, away, towards);
			case DWELLING -> this.dwelling(site, plot, away, towards);
			case FISH_HOUSE -> this.fishHouse(site, plot, away, towards);
			case CHANDLERY -> this.chandlery(site, plot, away, towards);
			default -> {
			}
		}
	}

	/** Copper, long since gone green, with the ridge running away from the boardwalk. */
	private void roof(Site site, int plot) {
		int z0 = plotZ(plot);
		Block stairs = Blocks.CUT_COPPER_STAIRS.waxed().weathered();
		Block mended = Blocks.CUT_COPPER_STAIRS.waxed().oxidized();
		for (int u = 1; u <= 10; u++) {
			int x = plotX(plot, u);
			for (int v = 0; v <= 10; v++) {
				int up = Math.min(v, 10 - v);
				if (v == 5) {
					site.put(x, 9, z0 + v, Blocks.CUT_COPPER_SLAB.waxed().weathered().defaultBlockState());
					site.put(x, 8, z0 + v, beam(Direction.Axis.X));
				} else {
					site.put(x, 4 + up, z0 + v, stairs(site.dice.nextInt(5) == 0 ? mended : stairs, v < 5 ? Direction.NORTH : Direction.SOUTH));
				}
			}
		}
	}

	private void office(Site site, int plot, Direction away, Direction towards) {
		int z0 = plotZ(plot);
		// The counter, with the harbormaster behind it.
		for (int v = 3; v <= 7; v++) {
			site.put(plotX(plot, 4), 1, z0 + v, v == 5 ? PLANKS : ModContent.DRIFTWOOD_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
		}
		site.put(plotX(plot, 4), 2, z0 + 3, LANTERN);
		site.put(plotX(plot, 8), 1, z0 + 5, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
		site.put(plotX(plot, 8), 1, z0 + 6, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, towards));
		site.put(plotX(plot, 8), 2, z0 + 6, Blocks.CANDLE.defaultBlockState());
		site.container(plotX(plot, 8), 1, z0 + 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), "harbor_stores", site.dice.nextLong());
		site.put(plotX(plot, 8), 1, z0 + 8, ModContent.CRATE.defaultBlockState());
		site.put(plotX(plot, 7), 1, z0 + 8, ModContent.CRATE.defaultBlockState());
		site.put(plotX(plot, 8), 2, z0 + 8, ModContent.CRATE.defaultBlockState());
		site.put(plotX(plot, 1), 1, z0 + 1, ModContent.CRATE.defaultBlockState());
		// The harbor bell, out on the boardwalk side.
		site.put(plotX(plot, 1), 1, z0 + 9, Blocks.BELL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, towards));
	}

	private void dwelling(Site site, int plot, Direction away, Direction towards) {
		int z0 = plotZ(plot);
		Block bed = site.dice.nextBoolean() ? Blocks.BED.cyan() : Blocks.BED.lightBlue();
		this.bed(site, plot, 7, 2, bed, away);
		this.bed(site, plot, 7, 8, bed, away);
		site.put(plotX(plot, 8), 1, z0 + 5, Blocks.CRAFTING_TABLE.defaultBlockState());
		site.put(plotX(plot, 8), 1, z0 + 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		site.put(plotX(plot, 3), 1, z0 + 2, Blocks.DECORATED_POT.defaultBlockState());
		for (int u = 4; u <= 6; u++) {
			for (int v = 4; v <= 6; v++) {
				site.put(plotX(plot, u), 1, z0 + v, Blocks.CARPET.white().defaultBlockState());
			}
		}
		this.chimney(site, plot);
	}

	private void bed(Site site, int plot, int u, int v, Block bed, Direction away) {
		int z = plotZ(plot) + v;
		BlockState foot = bed.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, away);
		site.put(plotX(plot, u), 1, z, foot.setValue(BedBlock.PART, BedPart.FOOT));
		site.put(plotX(plot, u + 1), 1, z, foot.setValue(BedBlock.PART, BedPart.HEAD));
	}

	private void chimney(Site site, int plot) {
		int x = plotX(plot, 9);
		int z = plotZ(plot) + 4;
		for (int y = 1; y <= 9; y++) {
			site.put(x, y, z, Blocks.TUFF_BRICKS.defaultBlockState());
		}
		site.put(x, 10, z, Blocks.CAMPFIRE.defaultBlockState());
	}

	private void fishHouse(Site site, int plot, Direction away, Direction towards) {
		int z0 = plotZ(plot);
		BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, towards);
		site.container(plotX(plot, 8), 1, z0 + 2, barrel, "harbor_stores", site.dice.nextLong());
		site.put(plotX(plot, 8), 2, z0 + 2, barrel);
		site.put(plotX(plot, 8), 1, z0 + 3, barrel);
		site.put(plotX(plot, 8), 1, z0 + 5, Blocks.SMOKER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, towards));
		site.put(plotX(plot, 8), 1, z0 + 6, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
		site.put(plotX(plot, 3), 1, z0 + 2, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
		site.put(plotX(plot, 4), 1, z0 + 2, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
		site.put(plotX(plot, 3), 2, z0 + 2, Blocks.DRIED_KELP_BLOCK.defaultBlockState());
		this.bed(site, plot, 7, 8, Blocks.BED.gray(), away);
		this.chimney(site, plot);
	}

	private void chandlery(Site site, int plot, Direction away, Direction towards) {
		int z0 = plotZ(plot);
		site.put(plotX(plot, 8), 1, z0 + 2, Blocks.LOOM.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, towards));
		site.put(plotX(plot, 8), 1, z0 + 3, Blocks.WOOL.white().defaultBlockState());
		site.put(plotX(plot, 8), 2, z0 + 3, Blocks.WOOL.lightGray().defaultBlockState());
		site.put(plotX(plot, 8), 1, z0 + 4, Blocks.WOOL.lightGray().defaultBlockState());
		site.put(plotX(plot, 8), 1, z0 + 6, Blocks.FLETCHING_TABLE.defaultBlockState());
		site.container(plotX(plot, 3), 1, z0 + 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), "harbor_stores", site.dice.nextLong());
		site.put(plotX(plot, 4), 1, z0 + 2, ModContent.CRATE.defaultBlockState());
		this.bed(site, plot, 7, 8, Blocks.BED.gray(), away);
	}

	/** Soil in long boxes, brought here by boat, and flowers that only open at night. */
	private void garden(Site site, int plot) {
		int z0 = plotZ(plot);
		for (int u = 2; u <= 8; u++) {
			for (int v = 2; v <= 8; v++) {
				int x = plotX(plot, u);
				int z = z0 + v;
				if (v == 5) {
					continue;
				}
				boolean channel = v == 3 || v == 7;
				if (channel) {
					site.put(x, 0, z, Blocks.WATER.defaultBlockState());
					site.put(x, -1, z, PLANKS);
				} else {
					boolean flowers = v == 2 || v == 8;
					site.put(x, 0, z, flowers ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
					site.put(x, 1, z, flowers ? ModContent.MOONBELL.defaultBlockState() : Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, 2 + site.dice.nextInt(6)));
				}
			}
		}
		site.put(plotX(plot, 9), 1, z0 + 5, Blocks.COMPOSTER.defaultBlockState());
	}

	private void lights(Site site) {
		// Lamp posts along the boardwalk, on whichever side is open there, and railings between them.
		for (int z = 10; z < LENGTH - 2; z++) {
			for (int side = -1; side <= 1; side += 2) {
				int x = WALK + side;
				if (this.besidePlatform(side, z)) {
					continue;
				}
				site.put(x, 1, z, FENCE);
				if (this.besidePlatform(side, z + 1) || z == LENGTH - 3) {
					site.put(x, 2, z, FENCE);
					site.put(x, 3, z, LANTERN);
				}
			}
		}
		for (int x = WALK - 1; x <= WALK + 1; x++) {
			site.put(x, 1, LENGTH - 3, FENCE);
		}
		site.put(WALK - 11, 1, 2, FENCE);
		site.put(WALK - 11, 2, 2, LANTERN);
		site.put(WALK + 11, 1, 2, FENCE);
		site.put(WALK + 11, 2, 2, LANTERN);
		site.put(WALK - 5, 2, 0, LANTERN);
		site.put(WALK + 5, 2, 0, LANTERN);
	}

	private boolean besidePlatform(int side, int z) {
		for (int plot = side < 0 ? 0 : 1; plot < this.plots.length; plot += 2) {
			if (this.plots[plot] != Building.NOTHING && z >= plotZ(plot) && z < plotZ(plot) + PLOT) {
				return true;
			}
		}

		return false;
	}

	/** A white tower on a heap of rock, off to one side of the pier. */
	private void lighthouse(Site site) {
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				double across = Math.hypot(dx, dz);
				int x = TOWER_X + dx;
				int z = TOWER_Z + dz;
				if (across > 6.2 || x < 0) {
					continue;
				}
				// The rock spreads out as it goes down.
				BlockState rock = (site.dice.nextInt(3) == 0 ? Blocks.MOSSY_COBBLESTONE : site.dice.nextInt(3) == 0 ? Blocks.ANDESITE : Blocks.COBBLESTONE).defaultBlockState();
				if (across <= 4.4) {
					site.put(x, 0, z, rock);
					site.stilt(x, z, rock);
				} else if (across <= 5.3) {
					site.put(x, -1, z, rock);
					this.sinkFrom(site, x, -2, z, rock);
				} else {
					this.sinkFrom(site, x, -3, z, rock);
				}
			}
		}
		for (int x = TOWER_X + 4; x < WALK - 1; x++) {
			for (int z = TOWER_Z - 1; z <= TOWER_Z + 1; z++) {
				if (x < WALK - 5) {
					site.deck(x, z);
				}
			}
			if (x % 5 == 0 && x < WALK - 5) {
				site.stilt(x, TOWER_Z - 1, LOG);
				site.stilt(x, TOWER_Z + 1, LOG);
			}
		}
		// Up from the landing stage to the walkway.
		for (int z = TOWER_Z - 1; z <= TOWER_Z + 1; z++) {
			site.put(WALK - 5, 0, z, stairs(ModContent.DRIFTWOOD_STAIRS, Direction.WEST));
			site.put(WALK - 5, -1, z, PLANKS);
		}

		for (int y = 1; y <= TOWER_HEIGHT; y++) {
			boolean band = y >= 6 && y <= 8 || y >= 13 && y <= 15;
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					double across = Math.hypot(dx, dz);
					if (across > 3.3) {
						continue;
					}
					boolean wall = across > 2.4;
					boolean slit = wall && (dx == 0 || dz == 0) && y % 6 == 4;
					BlockState state = !wall ? AIR : slit ? Blocks.GLASS.defaultBlockState() : band ? Blocks.CUT_COPPER.waxed().exposed().defaultBlockState() : Blocks.CALCITE.defaultBlockState();
					site.put(TOWER_X + dx, y, TOWER_Z + dz, state);
				}
			}
		}
		// The door, and a ladder up the far wall.
		BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST);
		site.put(TOWER_X + 3, 1, TOWER_Z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		site.put(TOWER_X + 3, 2, TOWER_Z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		site.put(TOWER_X, 1, TOWER_Z + 2, ModContent.CRATE.defaultBlockState());
		site.put(TOWER_X, 2, TOWER_Z + 2, LANTERN);

		// The gallery around the lamp.
		int top = TOWER_HEIGHT + 1;
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				if (!onGallery(dx, dz)) {
					continue;
				}
				int x = TOWER_X + dx;
				int z = TOWER_Z + dz;
				boolean edge = false;
				for (int i = -1; i <= 1; i++) {
					edge |= !onGallery(dx + i, dz - 1) || !onGallery(dx + i, dz) || !onGallery(dx + i, dz + 1);
				}
				site.put(x, top, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
				site.put(x, top + 1, z, edge ? FENCE : AIR);
				site.put(x, top + 2, z, AIR);
				if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) {
					boolean eaves = Math.abs(dx) == 2 || Math.abs(dz) == 2;
					site.put(x, top + 4, z, (eaves ? Blocks.CUT_COPPER_SLAB : Blocks.CUT_COPPER).waxed().weathered().defaultBlockState());
				}
				// The lamp room: copper posts at the corners and clear glass between.
				if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
					BlockState side = (dx != 0 && dz != 0 ? Blocks.COPPER_BARS.waxed().weathered() : Blocks.GLASS_PANE).defaultBlockState();
					for (int y = top + 1; y <= top + 3; y++) {
						site.put(x, y, z, dx == 0 && dz == 0 ? AIR : side);
					}
				}
			}
		}
		site.put(TOWER_X, top + 5, TOWER_Z, Blocks.LIGHTNING_ROD.waxed().weathered().defaultBlockState());
		site.put(TOWER_X, top + 1, TOWER_Z, Blocks.CHISELED_COPPER.waxed().weathered().defaultBlockState());
		site.put(TOWER_X, top + 2, TOWER_Z, ModContent.LIGHTHOUSE_LAMP.defaultBlockState());
		for (int y = 1; y <= top; y++) {
			site.put(TOWER_X - 2, y, TOWER_Z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
		}
		site.put(TOWER_X - 2, top, TOWER_Z, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.HALF, Half.TOP));
	}

	private static boolean onGallery(int dx, int dz) {
		return Math.hypot(dx, dz) <= 4.4;
	}

	private void sinkFrom(Site site, int x, int top, int z, BlockState rock) {
		for (int y = top; y > -BELOW + 2; y--) {
			BlockPos pos = this.world(x, y, z);
			if (!site.box.isInside(pos) || site.level.getBlockState(pos).isFaceSturdy(site.level, pos, Direction.UP)) {
				return;
			}
			site.put(x, y, z, rock);
		}
	}

	private static BlockState beam(Direction.Axis axis) {
		return LOG.setValue(RotatedPillarBlock.AXIS, axis);
	}

	private static BlockState stairs(Block block, Direction up) {
		return block.defaultBlockState().setValue(StairBlock.FACING, up);
	}

	// ---- Who lives here

	private void people(WorldGenLevel level, BoundingBox box) {
		BlockPos desk = this.desk();
		this.spawn(level, box, ModContent.HARBORMASTER, desk);
		for (int plot = 0; plot < this.plots.length; plot++) {
			switch (this.plots[plot]) {
				case DWELLING -> {
					this.spawn(level, box, EntityTypes.VILLAGER, this.onPlot(plot, 5, 1, 3));
					this.spawn(level, box, plot % 2 == 0 ? EntityTypes.CAT : EntityTypes.VILLAGER, this.onPlot(plot, 5, 1, 7));
				}
				case FISH_HOUSE, CHANDLERY -> this.spawn(level, box, EntityTypes.VILLAGER, this.onPlot(plot, 5, 1, 5));
				default -> {
				}
			}
		}
		this.spawn(level, box, EntityTypes.CAT, this.world(WALK + 3, 1, 1));
		// A boat for whoever turns up without one.
		this.spawn(level, box, EntityTypes.SPRUCE_BOAT, this.world(WALK + 7, 0, 6));
	}

	private void spawn(WorldGenLevel level, BoundingBox box, EntityType<?> type, BlockPos pos) {
		if (!box.isInside(pos)) {
			return;
		}

		Entity entity = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
		if (entity != null) {
			entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
			if (entity instanceof Mob mob) {
				mob.setPersistenceRequired();
				mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			}
			if (entity instanceof Harbormaster harbormaster) {
				harbormaster.setHomeTo(pos, 3);
			}
			// Everything about it has to be settled by now: the chunk writes it down as it is added.
			level.addFreshEntityWithPassengers(entity);
		}
	}
}
