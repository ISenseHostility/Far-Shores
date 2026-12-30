package io.farshores.harbor;

import io.farshores.FarShores;
import io.farshores.voyage.IslandFinder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import org.jspecify.annotations.Nullable;

public final class Harbors {
	public static final StructureType<HarborStructure> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, FarShores.id("harbor"), () -> HarborStructure.CODEC);
	public static final StructurePieceType PIECE = Registry.register(
		BuiltInRegistries.STRUCTURE_PIECE, FarShores.id("harbor"), (StructurePieceType.ContextlessType) HarborPiece::new
	);
	public static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET, FarShores.id("harbors"));
	public static final TagKey<Structure> TAG = TagKey.create(Registries.STRUCTURE, FarShores.id("harbors"));

	/** Harbors a crate may be addressed to, nearest first. */
	static final int NEIGHBOURS = 4;
	/** Grid cells to search for other harbors. */
	private static final int REACH = 6;
	private static final int NAMES = 24;
	private static final int PATTERNS = 3;

	private Harbors() {
	}

	public static void init() {
	}

	/** A harbor somewhere in the world. It need not have been built yet: where it will stand is already settled. */
	public record Harbor(ChunkPos chunk, BlockPos dock) {
		public Component name(ServerLevel level) {
			return Harbors.name(level.getSeed(), this.chunk);
		}

		public double distance(BlockPos from) {
			return Math.hypot(this.dock.getX() - from.getX(), this.dock.getZ() - from.getZ());
		}
	}

	/** The harbor this position is part of. */
	public static @Nullable Harbor at(ServerLevel level, BlockPos pos) {
		return of(level.structureManager().getStructureWithPieceAt(pos, TAG));
	}

	/** The nearest harbors, closest first, leaving out {@code except}. */
	public static List<Harbor> nearest(ServerLevel level, BlockPos from, Set<Long> except, int count) {
		Set<Long> skip = new HashSet<>(except);
		List<Harbor> found = new ArrayList<>();
		while (found.size() < count) {
			IslandFinder.Island next = IslandFinder.nearest(level, from, skip, REACH, SET, Double.MAX_VALUE);
			if (next == null) {
				break;
			}

			skip.add(next.chunk().pack());
			Harbor harbor = of(next.plan(level));
			if (harbor != null) {
				found.add(harbor);
			}
		}

		return found;
	}

	/**
	 * Works out the next of this harbor's neighbours, so that the harbormaster does not have to find all of them at once.
	 *
	 * @return how many are known after this
	 */
	public static int scout(ServerLevel level, Harbor here, int known) {
		if (known < NEIGHBOURS) {
			nearest(level, here.dock(), Set.of(here.chunk().pack()), known + 1);
			return known + 1;
		}

		return known;
	}

	private static @Nullable Harbor of(@Nullable StructureStart start) {
		return start != null && !start.getPieces().isEmpty() && start.getPieces().getFirst() instanceof HarborPiece piece ? new Harbor(start.getChunkPos(), piece.dock()) : null;
	}

	/** Every harbor has a name of its own, the same for everyone, worked out from where it is. */
	public static Component name(long seed, ChunkPos pos) {
		long h = seed ^ pos.x() * 132897987541L ^ pos.z() * 341873128712L;
		h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
		h ^= h >>> 33;
		return Component.translatable(
			"harbor.farshores.name." + Long.remainderUnsigned(h >>> 20, PATTERNS), Component.translatable("harbor.farshores.word." + Long.remainderUnsigned(h, NAMES))
		);
	}
}
