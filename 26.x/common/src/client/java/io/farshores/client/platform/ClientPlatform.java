package io.farshores.client.platform;

import java.util.ServiceLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The little that the loaders do differently on the player's side. */
public interface ClientPlatform {
	ClientPlatform HERE = ServiceLoader.load(ClientPlatform.class, ClientPlatform.class.getClassLoader()).findFirst().orElseThrow();

	/** Sends a message to the server, if it knows what to do with it. */
	void send(CustomPacketPayload message);
}
