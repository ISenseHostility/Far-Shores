package io.farshores.fabric;

import io.farshores.client.platform.ClientPlatform;
import io.farshores.platform.Message;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class FabricClientPlatform implements ClientPlatform {
	@Override
	public void send(Message message) {
		if (ClientPlayNetworking.canSend(message.id())) {
			ClientPlayNetworking.send(message.id(), FabricPlatform.pack(message));
		}
	}
}
