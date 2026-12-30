package io.farshores.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Something the server and the players' games tell each other. */
public interface Message {
	ResourceLocation id();

	void write(FriendlyByteBuf to);
}
