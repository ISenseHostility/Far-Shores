package io.farshores.neoforge;

import io.farshores.client.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class NeoForgeClientPlatform implements ClientPlatform {
	@Override
	public void send(CustomPacketPayload message) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection != null && connection.hasChannel(message.type())) {
			ClientPacketDistributor.sendToServer(message);
		}
	}
}
