package io.farshores.platform;

import java.util.ServiceLoader;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** What Fabric, Forge and NeoForge each do in their own way. Everything else in the mod is the same on all three. */
public interface Platform {
	Platform HERE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst().orElseThrow();

	/** Sends a message to a player whose game knows what to do with it. Returns whether it did. */
	boolean send(ServerPlayer player, CustomPacketPayload message);

	/** Everyone whose game shows this entity. */
	Iterable<ServerPlayer> watching(Entity entity);

	<T extends BlockEntity> BlockEntityType<T> blockEntity(BiFunction<BlockPos, BlockState, T> factory, Block block);

	CreativeModeTab.Builder tab();

	/** A yes or no that can be set with /gamerule. */
	GameRules.Key<GameRules.BooleanValue> gameRule(String name, boolean usually);
}
