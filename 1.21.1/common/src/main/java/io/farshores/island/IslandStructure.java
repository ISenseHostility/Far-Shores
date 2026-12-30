package io.farshores.island;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * An island raised from the sea floor, with a sunken cache some way offshore. Being a structure, not
 * terrain, it also turns up in existing worlds, in ocean nobody has visited yet.
 */
public class IslandStructure extends Structure {
	public static final MapCodec<IslandStructure> CODEC = RecordCodecBuilder.mapCodec(
		i -> i.group(settingsCodec(i), IslandKind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, IslandStructure::new)
	);
	/** Open sea is required this far out in every direction. */
	private static final int OPEN_SEA = 80;
	private static final int MIN_DEPTH = 9;
	private static final int CACHE_MIN_DEPTH = 11;

	private final IslandKind kind;

	public IslandStructure(Structure.StructureSettings settings, IslandKind kind) {
		super(settings);
		this.kind = kind;
	}

	public IslandKind kind() {
		return this.kind;
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		int x = context.chunkPos().getMiddleBlockX();
		int z = context.chunkPos().getMiddleBlockZ();
		int sea = context.chunkGenerator().getSeaLevel();
		for (int step = 0; step < 8; step++) {
			double angle = step * Math.PI / 4;
			int ringX = x + (int) (Math.cos(angle) * OPEN_SEA);
			int ringZ = z + (int) (Math.sin(angle) * OPEN_SEA);
			if (!context.biomeSource().getNoiseBiome(ringX >> 2, sea >> 2, ringZ >> 2, context.randomState().sampler()).is(BiomeTags.IS_OCEAN)) {
				return Optional.empty();
			}
		}

		if (sea - floorAt(context, x, z) < MIN_DEPTH) {
			return Optional.empty();
		}

		return Optional.of(new Structure.GenerationStub(new BlockPos(x, sea, z), builder -> {
			WorldgenRandom random = context.random();
			int radius = random.nextIntBetweenInclusive(this.kind.minRadius, this.kind.maxRadius);
			long seed = random.nextLong();
			IslandShape shape = new IslandShape(x, z, radius, this.kind, seed);
			BlockPos cache = findCache(context, random, shape, x, z, sea - 1, radius);
			builder.addPiece(new IslandPiece(this.kind, new BlockPos(x, sea - 1, z), radius, seed, floorAt(context, x, z), cache));
			builder.addPiece(new SunkenCachePiece(cache, seed));
		}));
	}

	/** Deep enough to need a bell, close enough to find from the logbook, clear of the island's own slope. */
	private static BlockPos findCache(Structure.GenerationContext context, WorldgenRandom random, IslandShape shape, int x, int z, int seaTop, int radius) {
		double start = random.nextDouble() * Math.PI * 2;
		int distance = radius + 24 + random.nextInt(10);
		BlockPos best = null;
		for (int step = 0; step < 8; step++) {
			double angle = start + step * Math.PI / 4;
			int cacheX = x + (int) Math.round(Math.cos(angle) * distance);
			int cacheZ = z + (int) Math.round(Math.sin(angle) * distance);
			BlockPos candidate = new BlockPos(cacheX, Math.max(floorAt(context, cacheX, cacheZ), shape.top(cacheX, cacheZ, seaTop)), cacheZ);
			if (seaTop - candidate.getY() >= CACHE_MIN_DEPTH) {
				return candidate;
			}

			if (best == null || candidate.getY() < best.getY()) {
				best = candidate;
			}
		}

		return best;
	}

	private static int floorAt(Structure.GenerationContext context, int x, int z) {
		return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
	}

	@Override
	public StructureType<?> type() {
		return Islands.TYPE;
	}
}
