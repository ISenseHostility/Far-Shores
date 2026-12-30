package io.farshores.current;

import com.google.common.hash.Hashing;
import io.farshores.FarShores;
import java.util.OptionalLong;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The number the current map is drawn from. It is a one-way hash of the world seed, sent to each player
 * as they join: enough to steer by, useless for working out the seed itself.
 */
public record CurrentSeed(long value) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CurrentSeed> TYPE = new CustomPacketPayload.Type<>(FarShores.id("current_seed"));
	private static final StreamCodec<RegistryFriendlyByteBuf, CurrentSeed> CODEC = StreamCodec.composite(ByteBufCodecs.LONG, CurrentSeed::value, CurrentSeed::new);

	/** Null until the server says otherwise, so there are no phantom currents on servers without the mod. */
	private static volatile CurrentSeed received;

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
			if (ServerPlayNetworking.canSend(listener.getPlayer(), TYPE)) {
				ServerPlayNetworking.send(listener.getPlayer(), new CurrentSeed(hash(server.overworld().getSeed())));
			}
		});
	}

	public static void receive(CurrentSeed seed) {
		received = seed;
	}

	public static OptionalLong of(Level level) {
		if (level instanceof ServerLevel serverLevel) {
			return OptionalLong.of(cachedHash(serverLevel.getSeed()));
		}

		CurrentSeed seed = received;
		return seed == null ? OptionalLong.empty() : OptionalLong.of(seed.value);
	}

	private static volatile long[] lastHash;

	private static long cachedHash(long worldSeed) {
		long[] last = lastHash;
		if (last == null || last[0] != worldSeed) {
			last = new long[] {worldSeed, hash(worldSeed)};
			lastHash = last;
		}

		return last[1];
	}

	private static long hash(long worldSeed) {
		return Hashing.sha256().newHasher().putString("farshores:currents", java.nio.charset.StandardCharsets.UTF_8).putLong(worldSeed).hash().asLong();
	}

	@Override
	public CustomPacketPayload.Type<CurrentSeed> type() {
		return TYPE;
	}
}
