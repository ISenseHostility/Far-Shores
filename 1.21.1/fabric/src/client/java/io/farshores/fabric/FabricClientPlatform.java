package io.farshores.fabric;

import io.farshores.client.platform.ClientPlatform;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public class FabricClientPlatform implements ClientPlatform {
	@Override
	public void send(CustomPacketPayload message) {
		if (ClientPlayNetworking.canSend(message.type())) {
			ClientPlayNetworking.send(message);
		}
	}
}
