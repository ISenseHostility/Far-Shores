package io.farshores.ship;

import io.farshores.FarShores;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** "Whoever this is stands there, on that ship." A ship of -1 means on none any more. */
public record DeckStep(int who, int ship, Vec3 at) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DeckStep> TYPE = new CustomPacketPayload.Type<>(FarShores.id("deck_step"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DeckStep> CODEC = StreamCodec.of(
		(to, step) -> to.writeVarInt(step.who).writeInt(step.ship).writeDouble(step.at.x).writeDouble(step.at.y).writeDouble(step.at.z),
		from -> new DeckStep(from.readVarInt(), from.readInt(), new Vec3(from.readDouble(), from.readDouble(), from.readDouble()))
	);

	@Override
	public CustomPacketPayload.Type<DeckStep> type() {
		return TYPE;
	}
}
