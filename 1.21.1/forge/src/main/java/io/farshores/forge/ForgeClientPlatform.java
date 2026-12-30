package io.farshores.forge;

import io.farshores.client.platform.ClientPlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public class ForgeClientPlatform implements ClientPlatform {
	@Override
	public void send(CustomPacketPayload message) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection != null && Messages.CHANNEL.isRemotePresent(connection.getConnection())) {
			Messages.CHANNEL.send(message, connection.getConnection());
		}
	}
}
