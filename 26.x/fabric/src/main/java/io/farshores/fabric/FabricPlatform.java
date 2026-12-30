package io.farshores.fabric;

import io.farshores.platform.Platform;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class FabricPlatform implements Platform {
	@Override
	public boolean send(ServerPlayer player, CustomPacketPayload message) {
		if (!ServerPlayNetworking.canSend(player, message.type())) {
			return false;
		}
		ServerPlayNetworking.send(player, message);
		return true;
	}

	@Override
	public Iterable<ServerPlayer> watching(Entity entity) {
		return PlayerLookup.tracking(entity);
	}

	@Override
	public <T extends BlockEntity> BlockEntityType<T> blockEntity(BiFunction<BlockPos, BlockState, T> factory, Block block) {
		return FabricBlockEntityTypeBuilder.create(factory::apply, block).build();
	}

	@Override
	public CreativeModeTab.Builder tab() {
		return FabricCreativeModeTab.builder();
	}
}
