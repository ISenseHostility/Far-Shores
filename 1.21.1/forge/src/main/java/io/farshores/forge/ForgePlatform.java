package io.farshores.forge;

import io.farshores.platform.Platform;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.network.PacketDistributor;

public class ForgePlatform implements Platform {
	@Override
	public boolean send(ServerPlayer player, CustomPacketPayload message) {
		if (!Messages.CHANNEL.isRemotePresent(player.connection.getConnection())) {
			return false;
		}
		Messages.CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
		return true;
	}

	@Override
	public Iterable<ServerPlayer> watching(Entity entity) {
		return ((ServerLevel) entity.level()).getChunkSource().chunkMap.getPlayers(entity.chunkPosition(), false);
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
	public Item spawnEgg(Supplier<? extends EntityType<? extends Mob>> creature, Item.Properties properties) {
		return new ForgeSpawnEggItem(creature, 0xFFFFFF, 0xFFFFFF, properties);
	}

	@Override
	public GameRules.Key<GameRules.BooleanValue> gameRule(String name, boolean usually) {
		return GameRules.register(name, GameRules.Category.UPDATES, GameRules.BooleanValue.create(usually));
	}
}
