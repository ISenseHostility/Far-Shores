package io.farshores.ship;

import io.farshores.FarShores;
import io.farshores.platform.Message;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** "Whoever this is stands there, on that ship." A ship of -1 means on none any more. */
public record DeckStep(int who, int ship, Vec3 at) implements Message {
	public static final ResourceLocation ID = FarShores.id("deck_step");

	public static DeckStep read(FriendlyByteBuf from) {
		return new DeckStep(from.readVarInt(), from.readInt(), new Vec3(from.readDouble(), from.readDouble(), from.readDouble()));
	}

	@Override
	public void write(FriendlyByteBuf to) {
		to.writeVarInt(this.who).writeInt(this.ship).writeDouble(this.at.x).writeDouble(this.at.y).writeDouble(this.at.z);
	}

	@Override
	public ResourceLocation id() {
		return ID;
	}
}
