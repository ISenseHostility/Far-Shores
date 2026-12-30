package io.farshores.client.platform;

import io.farshores.platform.Message;
import java.util.ServiceLoader;

/** The little that the loaders do differently on the player's side. */
public interface ClientPlatform {
	ClientPlatform HERE = ServiceLoader.load(ClientPlatform.class, ClientPlatform.class.getClassLoader()).findFirst().orElseThrow();

	/** Sends a message to the server, if it knows what to do with it. */
	void send(Message message);
}
