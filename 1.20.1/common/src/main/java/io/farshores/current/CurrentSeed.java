package io.farshores.current;

import com.google.common.hash.Hashing;
import io.farshores.FarShores;
import io.farshores.platform.Message;
import io.farshores.platform.Platform;
import java.util.OptionalLong;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * The number the current map is drawn from. It is a one-way hash of the world seed, sent to each player
 * as they join: enough to steer by, useless for working out the seed itself.
 */
public record CurrentSeed(long value) implements Message {
	public static final ResourceLocation ID = FarShores.id("current_seed");

	/** Null until the server says otherwise, so there are no phantom currents on servers without the mod. */
	private static volatile CurrentSeed received;

	public static void tell(ServerPlayer player) {
		Platform.HERE.send(player, new CurrentSeed(hash(player.level().getServer().overworld().getSeed())));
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

	public static CurrentSeed read(FriendlyByteBuf from) {
		return new CurrentSeed(from.readVarLong());
	}

	@Override
	public void write(FriendlyByteBuf to) {
		to.writeVarLong(this.value);
	}

	@Override
	public ResourceLocation id() {
		return ID;
	}
}
