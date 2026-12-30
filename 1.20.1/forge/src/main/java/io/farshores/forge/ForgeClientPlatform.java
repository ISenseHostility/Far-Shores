package io.farshores.forge;

import io.farshores.client.platform.ClientPlatform;
import io.farshores.platform.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

public class ForgeClientPlatform implements ClientPlatform {
	@Override
	public void send(Message message) {
		ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection != null && Messages.CHANNEL.isRemotePresent(connection.getConnection())) {
			Messages.CHANNEL.sendToServer(message);
		}
	}
}
