package io.farshores.forge;

import io.farshores.FarShores;
import io.farshores.current.CurrentSeed;
import io.farshores.ship.Deck;
import io.farshores.ship.DeckStep;
import io.farshores.storm.StormReport;
import java.util.function.Consumer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkProtocol;

/** What the server and the players tell each other. */
final class Messages {
	/** Set on the player's side. A server never hears these. */
	static Consumer<CurrentSeed> seed = message -> {
	};
	static Consumer<StormReport> storms = message -> {
	};
	static Consumer<DeckStep> step = message -> {
	};

	static final Channel<CustomPacketPayload> CHANNEL = ChannelBuilder.named(FarShores.id("main"))
		.networkProtocolVersion(1)
		.optional()
		.payloadChannel()
		.protocol(NetworkProtocol.PLAY)
		.clientbound(flow -> flow
			.addMain(CurrentSeed.TYPE, CurrentSeed.CODEC, (message, context) -> seed.accept(message))
			.addMain(StormReport.TYPE, StormReport.CODEC, (message, context) -> storms.accept(message)))
		.bidirectional()
		.addMain(DeckStep.TYPE, DeckStep.CODEC, (message, context) -> {
			if (context.isServerSide()) {
				Deck.heard(context.getSender(), message);
			} else {
				step.accept(message);
			}
		})
		.build();

	private Messages() {
	}

	static void open() {
		// Loading the class did it.
	}
}
