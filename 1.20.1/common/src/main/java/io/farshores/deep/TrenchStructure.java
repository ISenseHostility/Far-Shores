package io.farshores.deep;

import com.mojang.serialization.Codec;
import io.farshores.island.Islands;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** A rift in the floor of the deep ocean, going down about a hundred blocks from the surface. */
public class TrenchStructure extends Structure {
	public static final Codec<TrenchStructure> CODEC = simpleCodec(TrenchStructure::new);
	private static final int DEPTH = 99;
	private static final int MIN_SEA_DEPTH = 20;
	/** Keeps the dig clear of bedrock in worlds with an unusually shallow bottom. */
	private static final int ABOVE_BEDROCK = 14;
	/** From the middle line of the trench. A monument is 29 blocks from middle to edge, and an island's sunken cache can lie well out from its shore. */
	private static final int MONUMENT_CLEARANCE = 76;
	private static final int ISLAND_CLEARANCE = 92;

	public TrenchStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		int x = context.chunkPos().getMiddleBlockX();
		int z = context.chunkPos().getMiddleBlockZ();
		int sea = context.chunkGenerator().getSeaLevel();
		int rim = floorAt(context, x, z);
		int bottom = Math.max(sea - DEPTH, context.heightAccessor().getMinBuildHeight() + ABOVE_BEDROCK);
		if (sea - rim < MIN_SEA_DEPTH || rim - bottom < 40) {
			return Optional.empty();
		}

		List<Obstacle> obstacles = new ArrayList<>();
		addObstacles(context, BuiltinStructureSets.OCEAN_MONUMENTS, MONUMENT_CLEARANCE, obstacles);
		addObstacles(context, Islands.SET, ISLAND_CLEARANCE, obstacles);
		// Turn the rift until its whole length lies under deep water, with nothing in the way.
		int turn = context.random().nextInt(6);
		for (int i = 0; i < 6; i++) {
			double angle = (turn + i) * Math.PI / 6;
			if (obstacles.stream().noneMatch(obstacle -> obstacle.blocks(x, z, angle)) && liesInDeepWater(context, x, z, sea, angle)) {
				long seed = context.random().nextLong();
				return Optional.of(new Structure.GenerationStub(
					new BlockPos(x, rim, z), builder -> builder.addPiece(new TrenchPiece(new BlockPos(x, bottom, z), rim, sea - 1, angle, seed))
				));
			}
		}

		return Optional.empty();
	}

	private static boolean liesInDeepWater(Structure.GenerationContext context, int x, int z, int sea, double angle) {
		for (int along = -TrenchShape.HALF_LENGTH; along <= TrenchShape.HALF_LENGTH; along += 25) {
			int atX = x + (int) (Math.cos(angle) * along);
			int atZ = z + (int) (Math.sin(angle) * along);
			if (!context.biomeSource().getNoiseBiome(atX >> 2, sea >> 2, atZ >> 2, context.randomState().sampler()).is(BiomeTags.IS_DEEP_OCEAN) || sea - floorAt(context, atX, atZ) < MIN_SEA_DEPTH - 6) {
				return false;
			}
		}

		return true;
	}

	/** Somewhere another structure may stand. */
	private record Obstacle(int x, int z, int clearance) {
		private boolean blocks(int trenchX, int trenchZ, double angle) {
			double dx = this.x - trenchX;
			double dz = this.z - trenchZ;
			double along = Mth.clamp(dx * Math.cos(angle) + dz * Math.sin(angle), -TrenchShape.HALF_LENGTH, TrenchShape.HALF_LENGTH);
			return Math.hypot(dx - along * Math.cos(angle), dz - along * Math.sin(angle)) < this.clearance;
		}
	}

	/** The game's own way of keeping structures apart forbids whole squares around each, which leaves hardly any sea to dig in. */
	private static void addObstacles(Structure.GenerationContext context, ResourceKey<StructureSet> set, int clearance, List<Obstacle> into) {
		StructureSet others = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).get(set).map(Holder::value).orElse(null);
		if (others == null || !(others.placement() instanceof RandomSpreadStructurePlacement placement)) {
			return;
		}

		ChunkPos here = context.chunkPos();
		for (int cellX = -1; cellX <= 1; cellX++) {
			for (int cellZ = -1; cellZ <= 1; cellZ++) {
				ChunkPos other = placement.getPotentialStructureChunk(context.seed(), here.x + cellX * placement.spacing(), here.z + cellZ * placement.spacing());
				into.add(new Obstacle(other.getMiddleBlockX(), other.getMiddleBlockZ(), clearance));
			}
		}
	}

	private static int floorAt(Structure.GenerationContext context, int x, int z) {
		return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
	}

	@Override
	public StructureType<?> type() {
		return Trenches.TYPE;
	}
}
