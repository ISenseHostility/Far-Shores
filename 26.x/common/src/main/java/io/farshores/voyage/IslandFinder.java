package io.farshores.voyage;

import io.farshores.island.Islands;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import org.jspecify.annotations.Nullable;

/** Finds islands, including ones in ocean that has not been generated yet. */
public final class IslandFinder {
	/** Plans already worked out, for each world, by what they are of and where. A place never changes its mind. */
	private static final Map<ServerLevel, Map<Place, StructureStart>> PLANS = new WeakHashMap<>();

	private record Place(Structure structure, long chunk) {
	}

	private IslandFinder() {
	}

	public record Island(ChunkPos chunk, Structure structure) {
		/** The plan of it. Only loads the chunk if there is one, and only the first time. */
		public @Nullable StructureStart plan(ServerLevel level) {
			Map<Place, StructureStart> plans = PLANS.computeIfAbsent(level, l -> new HashMap<>());
			Place place = new Place(this.structure, this.chunk.pack());
			StructureStart plan = plans.get(place);
			if (plan == null) {
				plan = level.structureManager().getStartForStructure(this.structure, level.getChunk(this.chunk.x(), this.chunk.z(), ChunkStatus.STRUCTURE_STARTS));
				if (plan != null) {
					plans.put(place, plan);
				}
			}

			return plan;
		}

		public BlockPos center(ServerLevel level) {
			return new BlockPos(this.chunk.getMiddleBlockX(), level.getSeaLevel(), this.chunk.getMiddleBlockZ());
		}
	}

	/** The nearest island whose start chunk is not in {@code skip}, or null if there is none within {@code cells} grid cells. */
	public static @Nullable Island nearest(ServerLevel level, BlockPos from, Set<Long> skip, int cells) {
		return nearest(level, from, skip, cells, Islands.SET, Double.MAX_VALUE);
	}

	/** The same search over another of this mod's structure sets, looking no farther than {@code within} blocks. */
	public static @Nullable Island nearest(ServerLevel level, BlockPos from, Set<Long> skip, int cells, ResourceKey<StructureSet> set, double within) {
		StructureSet islands = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getValue(set);
		if (islands == null || !level.structureManager().shouldGenerateStructures() || !(islands.placement() instanceof RandomSpreadStructurePlacement placement)) {
			return null;
		}

		int chunkX = from.getX() >> 4;
		int chunkZ = from.getZ() >> 4;
		long seed = level.getChunkSource().getGeneratorState().getLevelSeed();
		// Working out whether a place really has an island is the slow part, so look at the nearest places first and stop at the first that does.
		List<ChunkPos> places = new ArrayList<>();
		for (int x = -cells; x <= cells; x++) {
			for (int z = -cells; z <= cells; z++) {
				ChunkPos chunk = placement.getPotentialStructureChunk(seed, chunkX + x * placement.spacing(), chunkZ + z * placement.spacing());
				if (distance(chunk, from) < within && !skip.contains(chunk.pack())) {
					places.add(chunk);
				}
			}
		}
		places.sort(Comparator.comparingDouble(chunk -> distance(chunk, from)));
		for (ChunkPos chunk : places) {
			Island island = islandAt(level, chunk, islands, placement);
			if (island != null) {
				return island;
			}
		}

		return null;
	}

	private static double distance(ChunkPos chunk, BlockPos from) {
		return Math.hypot(chunk.getMiddleBlockX() - from.getX(), chunk.getMiddleBlockZ() - from.getZ());
	}

	private static @Nullable Island islandAt(ServerLevel level, ChunkPos chunk, StructureSet islands, RandomSpreadStructurePlacement placement) {
		ServerChunkCache chunks = level.getChunkSource();
		if (!placement.isStructureChunk(chunks.getGeneratorState(), chunk.x(), chunk.z())) {
			// Too close to something it keeps clear of.
			return null;
		}

		for (StructureSet.StructureSelectionEntry entry : islands.structures()) {
			Structure island = entry.structure().value();
			Map<Place, StructureStart> plans = PLANS.computeIfAbsent(level, l -> new HashMap<>());
			Place place = new Place(island, chunk.pack());
			if (plans.containsKey(place)) {
				return new Island(chunk, island);
			}

			StructureCheckResult check = level.structureManager().checkStructurePresence(chunk, island, placement, false);
			if (check == StructureCheckResult.START_NOT_PRESENT) {
				continue;
			}

			if (check == StructureCheckResult.START_PRESENT) {
				return new Island(chunk, island);
			}

			if (islands.structures().size() == 1) {
				// Nobody has been there, and with nothing to choose between, the seed alone says what it will be.
				ChunkGenerator generator = chunks.getGenerator();
				StructureStart start = island.generate(
					entry.structure(), level.dimension(), level.registryAccess(), generator, generator.getBiomeSource(), chunks.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build()), chunks.randomState(),
					level.getStructureTemplateManager(), level.getSeed(), chunk, level, island.biomes()::contains
				);
				if (start != null) {
					plans.put(place, start);
				}
				return start == null ? null : new Island(chunk, island);
			}

			ChunkAccess access = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS);
			StructureStart start = level.structureManager().getStartForStructure(island, access);
			if (start != null) {
				return new Island(chunk, island);
			}
		}

		return null;
	}
}
