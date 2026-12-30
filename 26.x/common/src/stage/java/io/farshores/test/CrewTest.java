package io.farshores.test;

import io.farshores.ship.Hull;
import io.farshores.ship.Seat;
import io.farshores.ship.Ship;
import io.farshores.test.stage.Stage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import static io.farshores.test.VoyageTest.at;
import static io.farshores.test.VoyageTest.check;
import static io.farshores.test.VoyageTest.report;

/**
 * Two games on one real server, each run by its own copy of this: a skipper who sails and a mate who comes
 * along. They keep in step by way of small files in a folder they share.
 */
final class CrewTest {
	private static final Path SHARED = Path.of(System.getProperty("farshores.shared", "."));
	private static final String ADDRESS = System.getProperty("farshores.address", "localhost:25565");
	private static final int X = -861;
	private static final int Z = 6593;
	private static final Function<Options, KeyMapping> FORWARD = options -> options.keyUp;
	private final VoyageTest test;
	private final Stage context;
	private final boolean skipper;
	private long last;
	private int ticks;
	private long slow;

	CrewTest(VoyageTest test, Stage context, boolean skipper) {
		this.test = test;
		this.context = context;
		this.skipper = skipper;
	}

	void run() {
		this.connect();
		if (this.skipper) {
			this.sailHer();
		} else {
			this.comeAlong();
		}
		report("%d ticks, %d of them late", this.ticks, this.slow);
		this.disconnect();
	}

	// ---- The skipper

	private void sailHer() {
		this.await("mate-in");
		this.say("gamerule farshores:storms false");
		this.say("gamerule advance_time false");
		this.say("time set 2000");
		this.say("weather clear");
		this.say("difficulty peaceful");
		this.say("gamemode spectator @a");
		this.say("tp @a " + X + " 72 " + Z);
		this.pass(60);
		this.say(at("fill %d 62 %d %d 62 %d oak_planks", X - 7, Z - 1, X + 7, Z + 1));
		this.say("gamemode survival @a");
		this.say(at("tp @a %d 63 %d 0 0", X, Z));
		this.pass(20);
		this.say("clear @a");
		this.say("give @s farshores:ship_in_a_bottle[farshores:ship_plans={planks:\"minecraft:oak_planks\",logs:\"minecraft:spruce_log\",sail:\"red\",hold:true,lamp:true,name:\"Petrel\"}]");
		this.pass(20);
		this.context.getInput().lookAt(0, 40);
		this.pass(2);
		this.click();
		this.pass(20);
		check(this.see(client -> !Ship.about(client.level).isEmpty()), "the skipper lets her out of the bottle");
		this.done("afloat");

		this.goAboard(-4.0);
		this.await("mate-aboard");
		this.walkTo(new Vec3(0, Hull.DECK, -4.35));
		this.lookAt(new Vec3(0, Hull.DECK + 0.9, Hull.WHEEL));
		this.click();
		this.pass(20);
		check(this.see(client -> client.player.getVehicle() instanceof Ship), "the skipper has the wheel");
		this.press(FORWARD, 3);
		this.pass(5);
		this.press(FORWARD, 3);
		this.pass(100);
		this.done("sailing");
		this.await("mate-stood");

		// The mate has walked, and stands still now.
		this.press(options -> options.keyDown, 3);
		this.await("mate-walked");
		this.pass(25);
		Vec3 theirs = this.read("mate-walked");
		Vec3 seen = this.other();
		check(seen != null && seen.distanceTo(theirs) < 0.05, "the skipper sees the mate where they are: " + seen + " and " + theirs);
		this.lookAt(new Vec3(0.3, 1.6, 4));
		this.pass(2);
		this.test.shot("crew-skipper");

		this.done("turning");
		this.press(options -> options.keyRight, 70);
		this.pass(20);
		this.done("turned");

		this.context.getInput().holdShift();
		this.pass(4);
		this.context.getInput().releaseShift();
		this.pass(10);
		Vec3 stood = this.mine();
		check(stood != null && stood.distanceTo(Hull.HELM) < 0.4, "the skipper lets go, and stands at the wheel: " + stood);
		this.walkTo(new Vec3(-1.1, Hull.DECK, -2.2));
		this.lookAt(new Vec3(1, 2.2, 3));
		this.pass(15);
		this.write("skipper-stands", this.mine());
		this.await("mate-left");
		this.pass(10);
		check(this.other() == null, "the mate has gone");
		Vec3 before = this.see(client -> Ship.about(client.level).getLast().position());
		this.await("mate-back");
		this.pass(25);
		Vec3 back = this.other();
		check(back != null && back.distanceTo(this.read("mate-back")) < 0.1, "and is back on deck: " + back);
		report("she went %.0f blocks meanwhile", this.see(client -> Ship.about(client.level).getLast().position()).distanceTo(before));
		this.test.shot("crew-skipper-again");
		String lies = this.see(client -> Ship.about(client.level).getLast().blockPosition().toShortString());
		report("ship lies at %s", lies);
		this.done("over");
	}

	// ---- The mate

	private void comeAlong() {
		this.done("mate-in");
		this.await("afloat");
		this.pass(20);
		check(this.see(client -> !Ship.about(client.level).isEmpty() && Ship.about(client.level).getLast().hasHold()), "the mate sees her too");
		this.goAboard(1.5);
		check(this.mine() != null, "the mate is aboard: " + this.mine());
		this.write("mate-aboard", this.mine());

		this.await("sailing");
		Vec3 stood = this.mine();
		this.lookAt(new Vec3(0, 1.9, -4.2));
		Vec3 way = this.see(client -> Ship.about(client.level).getLast().position());
		double slid = 0;
		double apart = 0;
		double jolt = 0;
		double hers = 0;
		double fastest = 0;
		double slowest = 9;
		for (int i = 0; i < 80; i++) {
			this.pass(1);
			Vec3 at = this.mine();
			slid = Math.max(slid, at == null ? 99 : at.distanceTo(stood));
			double[] seen = this.see(client -> {
				Ship ship = Ship.about(client.level).getLast();
				double speed = ship.position().distanceTo(new Vec3(ship.xo, ship.yo, ship.zo));
				for (Player player : client.level.players()) {
					if (player != client.player) {
						double worst = 0;
						for (float part = 0; part <= 1; part += 0.25F) {
							worst = Math.max(worst, ship.pose(part).toWorld(Hull.HELM).distanceTo(player.getPosition(part)));
						}
						return new double[] {worst, speed};
					}
				}
				return new double[] {99, speed};
			});
			apart = Math.max(apart, seen[0]);
			fastest = Math.max(fastest, seen[1]);
			slowest = Math.min(slowest, seen[1]);
			hers = Math.max(hers, this.unsteady());
		}
		double went = this.see(client -> Ship.about(client.level).getLast().position()).distanceTo(way);
		// How far depends on the wind, which comes round as a world gets older. Against it she makes 13.
		check(went > 12 && slid < 0.02, at("standing still for four seconds while she goes %.0f blocks, the mate slides %.4f", went, slid));
		check(hers < 0.02, at("the planks and the mate's feet stay together between ticks: %.4f", hers));
		check(apart < 0.05, at("the skipper is at the wheel on the mate's screen, off by %.3f", apart));
		report("on the mate's screen she moves %.3f to %.3f blocks a tick", slowest, fastest);
		this.test.shot("crew-mate-looks-aft");
		this.done("mate-stood");

		this.lookAt(new Vec3(-0.8, 1.5, -2.6));
		Vec3 from = this.mine();
		this.press(FORWARD, 14);
		this.context.getInput().holdKeyFor((Options options) -> options.keyJump, 2);
		this.pass(25);
		Vec3 to = this.mine();
		check(to != null && to.distanceTo(from) > 1.5 && Math.abs(to.y - Hull.DECK) < 0.35, "the mate walks aft and jumps: " + from + " -> " + to);
		this.write("mate-walked", to);

		this.await("turning");
		float yaw = this.see(client -> client.player.getYRot() - Ship.about(client.level).getLast().pose().yaw);
		slid = 0;
		while (!Files.exists(SHARED.resolve("turned"))) {
			this.pass(1);
			Vec3 at = this.mine();
			slid = Math.max(slid, at == null ? 99 : at.distanceTo(to));
		}
		double looked = Math.abs(Mth.wrapDegrees(this.see(client -> client.player.getYRot() - Ship.about(client.level).getLast().pose().yaw) - yaw));
		check(slid < 0.05, at("through a turn the mate slides %.4f", slid));
		check(looked < 0.5, at("and goes on facing the same part of her, to within %.2f degrees", looked));

		this.await("skipper-stands");
		this.pass(30);
		Vec3 theirs = this.read("skipper-stands");
		Vec3 seen = this.other();
		check(seen != null && seen.distanceTo(theirs) < 0.05, "the mate sees the skipper where they are: " + seen + " and " + theirs);
		check(this.see(client -> client.level.players().stream().noneMatch(Player::isPassenger)), "not at the wheel any more");
		this.lookAt(new Vec3(-1.1, 2, -2.2));
		this.pass(2);
		this.test.shot("crew-mate-looks-again");

		Vec3 was = this.mine();
		this.disconnect();
		this.done("mate-left");
		for (int i = 0; i < 60; i++) {
			this.context.waitTick();
			this.nap(50);
		}
		this.last = 0;
		this.connect();
		int waited = 0;
		while (this.mine() == null && waited++ < 200) {
			this.pass(1);
		}
		this.pass(20);
		Vec3 now = this.mine();
		check(now != null && now.distanceTo(was) < 0.1, "leaving the game and coming back, the mate is where they were on deck: " + was + " and " + now + " after " + waited + " ticks");
		this.write("mate-back", now == null ? Vec3.ZERO : now);
		this.await("over");
	}

	// ---- What both do

	/** The most the player and the deck are apart, over the parts of a tick in between. */
	private double unsteady() {
		return this.see(client -> {
			Ship ship = Ship.about(client.level).getLast();
			Seat seat = Seat.of(client.player);
			double worst = seat == null ? 99 : 0;
			for (float part = 0; seat != null && part <= 1; part += 0.25F) {
				worst = Math.max(worst, ship.pose(part).toWorld(seat.at).distanceTo(client.player.getPosition(part)));
			}
			return worst;
		});
	}

	private void goAboard(double along) {
		// Onto the pier beside that part of her
		Vec3 beside = this.see(client -> {
			var pose = Ship.about(client.level).getLast().pose();
			return pose.toWorld(new Vec3(pose.toLocal(client.player.position()).x > 0 ? 2.4 : -2.4, 0, along));
		});
		this.say(at("tp @s %.2f 63 %.2f", beside.x, Z + 1.0));
		this.pass(15);
		this.lookAt(new Vec3(0, 0.9, along));
		this.click();
		this.pass(20);
		check(this.mine() != null, "aboard: " + this.mine());
	}

	private void walkTo(Vec3 there) {
		for (int i = 0; i < 80; i++) {
			Vec3 at = this.mine();
			if (at == null || at.subtract(there).horizontalDistance() < 0.3) {
				break;
			}
			this.lookAt(there.add(0, 0.4, 0));
			this.context.getInput().holdKey(FORWARD);
			this.pass(1);
		}
		this.context.getInput().releaseKey(FORWARD);
		this.pass(5);
	}

	private Vec3 mine() {
		return this.see(client -> Seat.of(client.player) == null ? null : Seat.of(client.player).at);
	}

	/** Where the other one stands on this one's screen. */
	private Vec3 other() {
		return this.see(client -> {
			for (Player player : client.level.players()) {
				if (player != client.player) {
					Ship ship = Ship.under(player);
					return ship == null ? null : ship.pose().toLocal(player.position());
				}
			}
			return null;
		});
	}

	private void lookAt(Vec3 onBoard) {
		Vec3 to = this.see(client -> Ship.about(client.level).getLast().pose().toWorld(onBoard).subtract(client.player.getEyePosition()));
		this.context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance())));
		this.pass(1);
	}

	private <T> T see(Function<Minecraft, T> what) {
		return this.context.computeOnClient(what::apply);
	}

	private void press(Function<Options, KeyMapping> key, int ticks) {
		this.context.getInput().holdKey(key);
		this.pass(ticks);
		this.context.getInput().releaseKey(key);
		this.pass(1);
	}

	private void click() {
		this.press(options -> options.keyUse, 1);
	}

	private void say(String command) {
		this.context.runOnClient(client -> client.player.connection.sendCommand(command));
		this.pass(3);
	}

	/** Twenty ticks to the second, as in a game that is played, since the server will not wait for us. */
	private void pass(int count) {
		for (int i = 0; i < count; i++) {
			this.context.waitTick();
			long now = System.nanoTime();
			if (this.last != 0) {
				long left = 50_000_000L - (now - this.last);
				this.ticks++;
				if (left > 0) {
					this.nap(left / 1_000_000);
					this.last += 50_000_000L;
				} else {
					this.slow += left < -20_000_000L ? 1 : 0;
					this.last = left < -200_000_000L ? now : this.last + 50_000_000L;
				}
			} else {
				this.last = now;
			}
		}
	}

	private void nap(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	private void waitUntil(Predicate<Minecraft> ready, String what) {
		for (int i = 0; i < 2400; i++) {
			if (this.see(ready::test)) {
				return;
			}
			if (this.see(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen)) {
				throw new AssertionError("turned away by " + what);
			}
			this.pass(1);
		}
		throw new AssertionError("waited too long for " + what);
	}

	private void connect() {
		this.context.runOnClient(client -> ConnectScreen.startConnecting(
			new TitleScreen(), client, ServerAddress.parseString(ADDRESS), new ServerData("crew", ADDRESS, ServerData.Type.OTHER), false, null
		));
		this.waitUntil(client -> client.level != null && client.player != null && !(client.gui.screen() instanceof LevelLoadingScreen) && !(client.gui.screen() instanceof ConnectScreen), "the server");
		this.pass(20);
	}

	private void disconnect() {
		this.context.runOnClient(client -> {
			client.level.disconnect(Component.literal("Done"));
			client.disconnectWithSavingScreen();
		});
		this.context.waitFor(client -> client.level == null);
		this.context.waitTicks(2);
		this.context.setScreen(TitleScreen::new);
	}

	private void done(String what) {
		this.write(what, Vec3.ZERO);
	}

	private void write(String what, Vec3 where) {
		try {
			Path part = SHARED.resolve(what + ".part");
			Files.writeString(part, where == null ? "0 0 0" : where.x + " " + where.y + " " + where.z);
			Files.move(part, SHARED.resolve(what));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private Vec3 read(String what) {
		try {
			String[] parts = Files.readString(SHARED.resolve(what)).split(" ");
			return new Vec3(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private void await(String what) {
		for (int i = 0; i < 2400; i++) {
			if (Files.exists(SHARED.resolve(what))) {
				return;
			}
			this.pass(1);
		}
		throw new AssertionError("waited too long for " + what);
	}
}
