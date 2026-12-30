package io.farshores.storm;

import io.farshores.FarShores;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Every storm within sight of one player. Sent when the list changes; the rest follows from the time. */
public record StormReport(List<Storm> storms) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StormReport> TYPE = new CustomPacketPayload.Type<>(FarShores.id("storms"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StormReport> CODEC = Storm.STREAM_CODEC.apply(ByteBufCodecs.list()).map(StormReport::new, StormReport::storms);

	@Override
	public CustomPacketPayload.Type<StormReport> type() {
		return TYPE;
	}
}
