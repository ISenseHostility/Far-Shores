package io.farshores.fabric;

import io.farshores.platform.Message;
import io.farshores.platform.Platform;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class FabricPlatform implements Platform {
	static FriendlyByteBuf pack(Message message) {
		FriendlyByteBuf packed = PacketByteBufs.create();
		message.write(packed);
		return packed;
	}

	@Override
	public boolean send(ServerPlayer player, Message message) {
		if (!ServerPlayNetworking.canSend(player, message.id())) {
			return false;
		}
		ServerPlayNetworking.send(player, message.id(), pack(message));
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
		return FabricItemGroup.builder();
	}

	@Override
	public GameRules.Key<GameRules.BooleanValue> gameRule(String name, boolean usually) {
		return GameRuleRegistry.register(name, GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(usually));
	}
}
