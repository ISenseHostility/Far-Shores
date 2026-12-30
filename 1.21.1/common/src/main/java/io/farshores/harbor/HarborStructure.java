package io.farshores.harbor;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.Util;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** A hamlet on stilts, wherever there is a wide enough stretch of shallow sea to stand in. */
public class HarborStructure extends Structure {
	public static final MapCodec<HarborStructure> CODEC = simpleCodec(HarborStructure::new);
	/** Water at least this deep everywhere, so boats can come and go. */
	private static final int MIN_DEPTH = 4;
	/** And no deeper than this, or the stilts look absurd. */
	private static final int MAX_DEPTH = 27;
	/** Tried in turn around the chosen chunk. */
	private static final int[][] SHIFTS = {{0, 0}, {32, 0}, {-32, 0}, {0, 32}, {0, -32}};

	public HarborStructure(Structure.StructureSettings settings) {
		super(settings);
	}

	@Override
	public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
		int sea = context.chunkGenerator().getSeaLevel();
		Direction facing = Util.getRandom(Direction.Plane.HORIZONTAL.stream().toArray(Direction[]::new), context.random());
		for (int[] shift : SHIFTS) {
			int x = context.chunkPos().getMiddleBlockX() + shift[0];
			int z = context.chunkPos().getMiddleBlockZ() + shift[1];
			if (isOpenShallows(context, x, z, sea, facing)) {
				long seed = context.random().nextLong();
				return Optional.of(new Structure.GenerationStub(new BlockPos(x, sea, z), builder -> builder.addPiece(new HarborPiece(x, sea, z, facing, seed))));
			}
		}

		return Optional.empty();
	}

	private static boolean isOpenShallows(Structure.GenerationContext context, int x, int z, int sea, Direction facing) {
		int halfX = (facing.getAxis() == Direction.Axis.Z ? HarborPiece.WIDTH : HarborPiece.LENGTH) / 2;
		int halfZ = (facing.getAxis() == Direction.Axis.Z ? HarborPiece.LENGTH : HarborPiece.WIDTH) / 2;
		// Asking about the biome costs little and asking about the sea floor costs a lot, and most places fail in the middle.
		if (!isOcean(context, x, z, sea) || !isShallow(context, x, z, sea)) {
			return false;
		}
		for (int i = -2; i <= 2; i++) {
			for (int j = -2; j <= 2; j++) {
				if (!isOcean(context, x + i * halfX / 2, z + j * halfZ / 2, sea)) {
					return false;
				}
			}
		}
		for (int i = -2; i <= 2; i++) {
			for (int j = -2; j <= 2; j++) {
				if ((i != 0 || j != 0) && !isShallow(context, x + i * halfX / 2, z + j * halfZ / 2, sea)) {
					return false;
				}
			}
		}

		return true;
	}

	private static boolean isOcean(Structure.GenerationContext context, int x, int z, int sea) {
		return context.biomeSource().getNoiseBiome(x >> 2, sea >> 2, z >> 2, context.randomState().sampler()).is(BiomeTags.IS_OCEAN);
	}

	private static boolean isShallow(Structure.GenerationContext context, int x, int z, int sea) {
		int depth = sea - 1 - context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
		return depth >= MIN_DEPTH && depth <= MAX_DEPTH;
	}

	@Override
	public StructureType<?> type() {
		return Harbors.TYPE;
	}
}
