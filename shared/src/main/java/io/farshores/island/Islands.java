package io.farshores.island;

import io.farshores.FarShores;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

public final class Islands {
	public static final StructureType<IslandStructure> TYPE = () -> IslandStructure.CODEC;
	public static final StructurePieceType ISLAND_PIECE = (StructurePieceType.ContextlessType) IslandPiece::new;
	public static final StructurePieceType CACHE_PIECE = (StructurePieceType.ContextlessType) SunkenCachePiece::new;
	public static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET, FarShores.id("islands"));
	public static final TagKey<Structure> TAG = TagKey.create(Registries.STRUCTURE, FarShores.id("islands"));

	private Islands() {
	}
}
