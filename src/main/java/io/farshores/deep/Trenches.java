package io.farshores.deep;

import io.farshores.FarShores;
import io.farshores.voyage.IslandFinder;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import org.jspecify.annotations.Nullable;

public final class Trenches {
	public static final StructureType<TrenchStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, FarShores.id("trench"), () -> TrenchStructure.CODEC);
	public static final StructurePieceType PIECE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE, FarShores.id("trench"), (StructurePieceType.ContextlessType) TrenchPiece::new
	);
	public static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET, FarShores.id("trenches"));
	public static final TagKey<Structure> TAG = TagKey.create(Registries.STRUCTURE, FarShores.id("trenches"));

	/** How far below the surface the dark begins. The same as the length of a diving bell's rope. */
	public static final int DARK = 72;

	private Trenches() {
	}

	public static void init() {
	}

	/** The nearest trench whose middle is within this many blocks. */
	public static @Nullable TrenchPiece near(ServerLevel level, BlockPos from, double within) {
		IslandFinder.Island found = IslandFinder.nearest(level, from, Set.of(), 1, SET, within);
		if (found == null) {
			return null;
		}

		StructureStart start = level.structureManager().getStartForStructure(found.structure(), level.getChunk(found.chunk().x(), found.chunk().z(), ChunkStatus.STRUCTURE_STARTS));
		return start != null && !start.getPieces().isEmpty() && start.getPieces().getFirst() instanceof TrenchPiece trench ? trench : null;
	}

	/** The trench at this position, if it is one, and only below the lip. */
	public static @Nullable TrenchPiece at(ServerLevel level, BlockPos pos) {
		StructureStart start = level.structureManager().getStructureWithPieceAt(pos, TAG);
		return start != null && start.getPieces().getFirst() instanceof TrenchPiece trench && trench.contains(pos) ? trench : null;
	}
}
