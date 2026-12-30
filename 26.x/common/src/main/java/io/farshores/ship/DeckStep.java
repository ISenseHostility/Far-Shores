package io.farshores.ship;

import io.farshores.FarShores;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** "Whoever this is stands there, on that ship." A ship of -1 means on none any more. */
public record DeckStep(int who, int ship, Vec3 at) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<DeckStep> TYPE = new CustomPacketPayload.Type<>(FarShores.id("deck_step"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DeckStep> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, DeckStep::who, ByteBufCodecs.INT, DeckStep::ship, Vec3.STREAM_CODEC, DeckStep::at, DeckStep::new
	);

	@Override
	public CustomPacketPayload.Type<DeckStep> type() {
		return TYPE;
	}
}
