package io.farshores.neoforge;

import io.farshores.platform.Platform;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

public class NeoForgePlatform implements Platform {
	@Override
	public boolean send(ServerPlayer player, CustomPacketPayload message) {
		if (!player.connection.hasChannel(message.type())) {
			return false;
		}
		PacketDistributor.sendToPlayer(player, message);
		return true;
	}

	@Override
	public Iterable<ServerPlayer> watching(Entity entity) {
		return ((ServerLevel) entity.level()).getChunkSource().chunkMap.getPlayersWatching(entity);
	}

	@Override
	public <T extends BlockEntity> BlockEntityType<T> blockEntity(BiFunction<BlockPos, BlockState, T> factory, Block block) {
		return BlockEntityType.Builder.of(factory::apply, block).build(null);
	}

	@Override
	public CreativeModeTab.Builder tab() {
		return CreativeModeTab.builder();
	}

	@Override
	public GameRules.Key<GameRules.BooleanValue> gameRule(String name, boolean usually) {
		return GameRules.register(name, GameRules.Category.UPDATES, GameRules.BooleanValue.create(usually));
	}
}
