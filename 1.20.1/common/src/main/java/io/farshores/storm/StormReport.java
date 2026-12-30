package io.farshores.storm;

import io.farshores.FarShores;
import io.farshores.platform.Message;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Every storm within sight of one player. Sent when the list changes; the rest follows from the time. */
public record StormReport(List<Storm> storms) implements Message {
	public static final ResourceLocation ID = FarShores.id("storms");

	public static StormReport read(FriendlyByteBuf from) {
		return new StormReport(from.readList(Storm::read));
	}

	@Override
	public void write(FriendlyByteBuf to) {
		to.writeCollection(this.storms, (buffer, storm) -> storm.write(buffer));
	}

	@Override
	public ResourceLocation id() {
		return ID;
	}
}
