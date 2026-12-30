package io.farshores.forge;

import io.farshores.FarShores;
import io.farshores.current.CurrentSeed;
import io.farshores.platform.Message;
import io.farshores.ship.Deck;
import io.farshores.ship.DeckStep;
import io.farshores.storm.StormReport;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** What the server and the players tell each other. */
final class Messages {
	private static final String VERSION = "1";
	/** Set on the player's side. A server never hears these. */
	static Consumer<CurrentSeed> seed = message -> {
	};
	static Consumer<StormReport> storms = message -> {
	};
	static Consumer<DeckStep> step = message -> {
	};

	/** Whoever does not have the mod is left alone. */
	static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(FarShores.id("main"), () -> VERSION, NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));

	private Messages() {
	}

	static void open() {
		add(0, CurrentSeed.class, CurrentSeed::read, Optional.of(NetworkDirection.PLAY_TO_CLIENT), (message, sender) -> seed.accept(message));
		add(1, StormReport.class, StormReport::read, Optional.of(NetworkDirection.PLAY_TO_CLIENT), (message, sender) -> storms.accept(message));
		add(2, DeckStep.class, DeckStep::read, Optional.empty(), (message, sender) -> {
			if (sender != null) {
				Deck.heard(sender, message);
			} else {
				step.accept(message);
			}
		});
	}

	private static <M extends Message> void add(int id, Class<M> type, Function<FriendlyByteBuf, M> reader, Optional<NetworkDirection> way, BiConsumer<M, ServerPlayer> listener) {
		CHANNEL.registerMessage(id, type, Message::write, reader, (message, context) -> {
			context.get().enqueueWork(() -> listener.accept(message, context.get().getSender()));
			context.get().setPacketHandled(true);
		}, way);
	}
}
