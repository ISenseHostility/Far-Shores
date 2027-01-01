package io.farshores.test;

import io.farshores.ModContent;
import io.farshores.client.StormSky;
import io.farshores.current.CurrentRider;
import io.farshores.harbor.Harbormaster;
import io.farshores.harbor.Harbors;
import io.farshores.storm.Gales;
import io.farshores.storm.GreatWave;
import io.farshores.storm.Hushwhale;
import io.farshores.storm.SeaClock;
import io.farshores.storm.Storm;
import io.farshores.storm.Storms;
import io.farshores.test.stage.Stage;
import io.farshores.test.stage.StageWorld;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static io.farshores.test.VoyageTest.at;
import static io.farshores.test.VoyageTest.check;
import static io.farshores.test.VoyageTest.player;
import static io.farshores.test.VoyageTest.report;

/** Goes looking for weather: what a storm looks like from every side, and whether it treats a boat as it should. */
final class StormTest {
	private final VoyageTest test;
	private final Stage context;
	private final StageWorld game;
	Storm storm;

	StormTest(VoyageTest test, Stage context, StageWorld game) {
		this.test = test;
		this.context = context;
		this.game = game;
	}

	private static BlockPos deepSea(ServerLevel level) {
		for (int radius = 400; radius < 9000; radius += 90) {
			int steps = radius / 40;
			for (int step = 0; step < steps; step++) {
				double angle = step * Math.PI * 2 / steps;
				int x = (int) (Math.cos(angle) * radius);
				int z = (int) (Math.sin(angle) * radius);
				boolean deep = true;
				for (int i = 0; i < 25 && deep; i++) {
					deep = level.getUncachedBiome(x + (i % 5 - 2) * 80, 62, z + (i / 5 - 2) * 80).is(BiomeTags.IS_DEEP_OCEAN);
				}
				if (deep) {
					return new BlockPos(x, 63, z);
				}
			}
		}
		throw new AssertionError("no deep sea found");
	}

	void raise() {
		this.test.command("gamerule farshores:storms false");
		this.storm = this.game.getServer().computeOnServer(server -> {
			BlockPos sea = deepSea(server.overworld());
			Storm called = Storms.get(server.overworld()).call(server.overworld(), sea.getX(), sea.getZ());
			// Runs on past its first minute, so that it is as strong as it gets.
			return called;
		});
		report("storm at %.0f %.0f, strength in its band %.2f", this.storm.fromX(), this.storm.fromZ(), this.storm.strength(this.time(), this.x() + 90, this.z()));
	}

	long time() {
		return this.game.getServer().computeOnServer(server -> server.overworld().getGameTime());
	}

	double x() {
		return this.storm.x(this.time());
	}

	double z() {
		return this.storm.z(this.time());
	}

	/** Waits for the client to be told, and for the weather to come on. */
	private void settle() {
		this.context.waitTicks(110);
	}

	// ---- Looks

	void pictures() {
		this.raise();
		this.test.command("difficulty peaceful");
		this.test.command("gamemode spectator @p");
		for (int far : new int[] {800, 420}) {
			this.test.view(this.x() - far * 0.8, 67, this.z() - far * 0.6, this.x(), 90 + 12000 / far, this.z());
			this.settle();
			this.test.shot("storm-far-" + far);
		}
		this.test.command("time set 14500");
		this.settle();
		this.untilFlash(1000);
		this.test.shot("storm-far-night");
		this.test.command("time set 2000");

		this.test.view(this.x() + 90, 66, this.z(), this.x() + 90, 65, this.z() + 30);
		this.settle();
		this.test.shot("storm-harbor");
		Vec3 inside = this.openWater();
		this.test.view(inside.x, 66, inside.z, inside.x + (inside.z - this.z()), 64, inside.z - (inside.x - this.x()));
		this.settle();
		this.test.shot("storm-inside");
		this.wavePictures();
		this.eyePictures();
	}

	private void untilFlash(int longest) {
		for (int i = 0; i < longest; i++) {
			boolean flash = this.context.computeOnClient(client -> io.farshores.client.StormProbe.flaring(this.storm, client.level.getGameTime()));
			if (flash) {
				return;
			}
			this.context.waitTick();
		}
		report("no flash in time");
	}

	private void wavePictures() {
		// A boat of its own, bow to the wind, with the camera off to one side.
		Vec3 spot = this.openWater();
		Vec3 wind = this.storm.wind(this.time(), spot.x, spot.z);
		Vec3 side = new Vec3(-wind.z, 0, wind.x);
		this.test.command("gamemode survival @p");
		this.board(spot, (float) Math.toDegrees(Math.atan2(wind.x, -wind.z)));
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		this.raiseWave(spot.subtract(wind.scale(40)), wind);
		this.context.waitTicks(56);
		this.test.shot("wave-coming");
		this.context.waitTicks(9);
		float yaw = this.context.computeOnClient(client -> client.player.getYRot());
		for (int i = 0; i < 5; i++) {
			this.context.getInput().lookAt(yaw + 62, 14);
			this.context.waitTicks(3);
			this.test.shot("wave-climbing-" + i);
		}
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		this.leave();

		this.test.command("gamemode spectator @p");
		Vec3 camera = spot.add(side.scale(30)).add(wind.scale(22)).add(0, 9, 0);
		this.test.view(camera.x, camera.y, camera.z, spot.x, 64, spot.z);
		this.settle();
		this.raiseWave(spot.subtract(wind.scale(35)), wind);
		this.context.waitTicks(74);
		this.test.shot("wave-from-the-side");
	}

	private void eyePictures() {
		this.test.command("gamemode survival @p");
		this.test.command("time set 13200");
		this.test.command(at("tp @p %.1f 64 %.1f 0 0", this.x(), this.z()));
		this.test.waitForChunks();
		this.board(new Vec3(this.x(), 62.6, this.z()), 0);
		this.settle();
		this.look(0, -14);
		this.test.shot("eye-dusk");
		this.test.command("time set 4000");
		this.settle();
		this.look(60, -20);
		this.test.shot("eye-day");
		this.look(60, -58);
		this.test.shot("eye-up");
		this.lookAtWhale();
		this.context.waitTicks(2);
		this.lookAtWhale();
		this.test.shot("whale-below");
		boolean up = this.waitForWhale();
		Vec3 sat = this.context.computeOnClient(client -> client.player.position());
		check(up, at("the whale should come up: the boat lies %.0f blocks from the middle of the eye", Math.hypot(sat.x - this.x(), sat.z - this.z())));
		this.context.waitTicks(20);
		this.lookAtWhale();
		this.test.shot("whale-resting");
		// From above and to one side, with the boat in the picture.
		this.whaleFromAbove();
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		this.context.waitTicks(2);
		this.test.shot("whale-alongside");
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		this.test.command("time set 16000");
		this.settle();
		this.lookAtWhale();
		this.test.shot("whale-night");
		this.leave();
		this.test.command("gamemode survival @p");
		this.test.command("clear @p");
		this.test.command(at("tp @p %.1f 64 %.1f 0 0", this.x(), this.z() + 200));
		this.board(new Vec3(this.x(), 62.6, this.z() + 330), 180);
		this.test.command("time set 2000");
		this.test.command("item replace entity @p weapon.mainhand with farshores:storm_glass");
		this.test.command("item replace entity @p hotbar.1 with farshores:storm_pearl 3");
		this.settle();
		this.look(180, -8);
		this.test.shotWithGui("glass-in-hand");
		this.leave();
	}

	private void look(float yaw, float pitch) {
		this.context.getInput().lookAt(yaw, pitch);
		this.context.waitTicks(3);
	}

	// ---- Mechanics

	private void board(Vec3 at, float yaw) {
		this.test.command(at("tp @p %.1f %.1f %.1f %.1f 10", at.x, at.y + 1, at.z, yaw));
		this.test.waitForChunks();
		this.test.command("kill @e[tag=test]");
		this.test.command(at("summon minecraft:oak_boat %.1f %.1f %.1f {Rotation:[%.1ff,0f],Tags:[\"test\"]}", at.x, at.y, at.z, yaw));
		this.test.command("ride @p mount @e[tag=test,limit=1]");
		this.context.waitTicks(4);
		this.context.getInput().lookAt(yaw, 10);
		check(this.aboard(), "should be in the boat");
	}

	private void leave() {
		this.test.command("ride @p dismount");
		this.test.command("kill @e[tag=test]");
	}

	private boolean aboard() {
		return this.context.computeOnClient(client -> client.player.getVehicle() instanceof AbstractBoat);
	}

	void raiseWave(Vec3 from, Vec3 way) {
		this.game.getServer().runOnServer(server -> GreatWave.raise(server.overworld(), from.x, from.z, way));
	}

	Vec3 whale() {
		return this.game.getServer().computeOnServer(server -> {
			for (Entity entity : server.overworld().getAllEntities()) {
				if (entity instanceof Hushwhale) {
					return entity.position();
				}
			}
			return null;
		});
	}

	void lookAtWhale() {
		Vec3 whale = this.whale();
		Vec3 eye = this.context.computeOnClient(client -> client.player.getEyePosition());
		if (whale == null) {
			report("no whale to look at");
			return;
		}
		Vec3 to = whale.add(0, 1.6, 0).subtract(eye);
		this.context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance())));
		this.context.waitTick();
	}

	private void whaleFromAbove() {
		Vec3 whale = this.whale();
		Vec3 boat = this.context.computeOnClient(client -> client.player.position());
		if (whale == null) {
			return;
		}
		Vec3 middle = whale.add(boat).scale(0.5);
		Vec3 between = whale.subtract(boat).multiply(1, 0, 1).normalize();
		Vec3 from = middle.add(-between.z * 15, 0, between.x * 15);
		this.test.command(at("summon minecraft:block_display %.2f 71 %.2f {Tags:[\"lookout\"]}", from.x, from.z));
		this.context.waitTicks(5);
		this.context.runOnClient(client -> {
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity.getType() == net.minecraft.world.entity.EntityTypes.BLOCK_DISPLAY) {
					Vec3 to = middle.subtract(entity.position());
					entity.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
					entity.setXRot((float) Math.toDegrees(-Math.atan2(to.y + 1, to.horizontalDistance())));
					entity.yRotO = entity.getYRot();
					entity.xRotO = entity.getXRot();
					client.setCameraEntity(entity);
				}
			}
		});
		this.context.waitTicks(2);
		this.test.shot("whale-from-above");
		this.context.runOnClient(client -> client.setCameraEntity(client.player));
		this.test.command("kill @e[tag=lookout]");
		this.context.waitTicks(2);
	}

	boolean waitForWhale() {
		for (int i = 0; i < 1100; i++) {
			if (this.game.getServer().computeOnServer(server -> {
				for (Entity entity : server.overworld().getAllEntities()) {
					if (entity instanceof Hushwhale whale && whale.isResting()) {
						return true;
					}
				}
				return false;
			})) {
				return true;
			}
			this.context.waitTick();
		}
		return false;
	}

	/** Blocks a second made good over four seconds, and how much of that was downwind. */
	private double[] drift(boolean row, boolean upwind) {
		Vec3 spot = this.openWater();
		Vec3 wind = this.storm.wind(this.time(), spot.x, spot.z);
		Vec3 heading = upwind ? wind.scale(-1) : wind;
		this.board(spot, (float) Math.toDegrees(Math.atan2(-heading.x, heading.z)));
		this.settleInBoat();
		if (row) {
			this.context.getInput().holdKey((Options options) -> options.keyUp);
		}
		this.flatSea(50);
		Vec3 from = this.context.computeOnClient(client -> client.player.position());
		Vec3 windThere = this.storm.wind(this.time(), from.x, from.z);
		this.flatSea(40);
		Vec3 made = this.context.computeOnClient(client -> client.player.position()).subtract(from);
		if (row) {
			this.context.getInput().releaseKey((Options options) -> options.keyUp);
		}
		boolean still = this.aboard();
		this.leave();
		return new double[] {made.horizontalDistance() / 2, made.dot(windThere) / 2, still ? 1 : 0};
	}

	/** Waits without a great wave: the wind does not push a boat that is riding one. */
	private void flatSea(int ticks) {
		for (int i = 0; i < ticks; i++) {
			this.context.waitTick();
			this.stillWaves();
		}
	}

	private void stillWaves() {
		this.game.getServer().runOnServer(server -> {
			List<Entity> waves = new java.util.ArrayList<>();
			server.overworld().getAllEntities().forEach(entity -> {
				if (entity instanceof GreatWave) {
					waves.add(entity);
				}
			});
			waves.forEach(Entity::discard);
		});
	}

	private void settleInBoat() {
		this.context.waitFor(client -> client.level.getGameTime() > 0 && !Gales.known(client.level).isEmpty(), 200);
	}

	void mechanics() {
		this.raise();
		this.test.command("gamemode survival @p");
		this.test.command("effect give @p minecraft:resistance infinite 4 true");
		this.weather();
		this.wind();
		this.waves();
		this.eye();
		this.shelter();
		this.glassAndCommands();
		this.naturalStorm();
		this.harborWarning();
		this.howOften();
	}

	private void weather() {
		Vec3 band = new Vec3(this.x() + 90, 62.6, this.z());
		this.board(band, 0);
		this.settle();
		float[] sky = this.context.computeOnClient(client -> new float[] {client.level.getRainLevel(1), client.level.getThunderLevel(1), StormSky.strength(1), client.level.getSkyDarken()});
		report("in the band: rain %.2f, thunder %.2f, strength %.2f, sky darkened by %.0f", sky[0], sky[1], sky[2], sky[3]);
		check(sky[0] > 0.95 && sky[1] > 0.8, "it should be pouring in the storm");
		boolean[] wet = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			BlockPos deck = player(level).blockPosition().above();
			return new boolean[] {level.isRainingAt(deck), level.isRaining()};
		});
		check(wet[0] && !wet[1], "the server should agree that it rains here, and nowhere else");
		check(this.test.hasGoal("storm"), "sailing into a storm should count as a goal");
		this.leave();
		this.board(new Vec3(this.x() + 300, 62.6, this.z()), 0);
		this.settle();
		float dry = this.context.computeOnClient(client -> client.level.getRainLevel(1));
		boolean wetThere = this.game.getServer().computeOnServer(server -> server.overworld().isRainingAt(player(server.overworld()).blockPosition().above()));
		check(dry == 0 && !wetThere, "it should be dry outside: " + dry);
		this.leave();
	}

	private void wind() {
		double[] idle = this.drift(false, false);
		double[] with = this.drift(true, false);
		double[] against = this.drift(true, true);
		report("blocks/s in the wind: idle %.1f (downwind %.1f), rowing with it %.1f, against it %.1f", idle[0], idle[1], with[0], against[0]);
		check(idle[1] > 2 && idle[1] < 6, "the wind should carry an idle boat");
		check(with[0] > 10 && with[0] < 15, "rowing downwind should be quicker");
		check(against[0] > 3.5 && against[0] < 8, "rowing upwind should be slower, but possible");
	}

	/** Sits still and lets one wave come. Returns how high the boat rose, or -1 if it was turned over. */
	private double meet(double degreesOffBow, double fetch) {
		Vec3 spot = this.openWater();
		Vec3 wind = this.storm.wind(this.time(), spot.x, spot.z);
		float into = (float) Math.toDegrees(Math.atan2(wind.x, -wind.z));
		this.board(spot, (float) (into + degreesOffBow));
		this.raiseWave(spot.subtract(wind.scale(fetch)), wind);
		double highest = 0;
		double deepest = 0;
		boolean aboard = true;
		this.context.waitTicks(2);
		for (int i = 0; i < fetch * 2 + 60 && aboard; i++) {
			this.context.waitTick();
			aboard = this.aboard();
			highest = Math.max(highest, this.context.computeOnClient(client -> client.player.getVehicle() == null ? 0 : client.player.getVehicle().getY()));
			deepest = Math.max(deepest, this.context.computeOnClient(client -> {
				Entity boat = client.player.getVehicle();
				double height = boat == null ? 0 : GreatWave.heightAt(client.level, SeaClock.now(client.level) + 1, boat.getX(), boat.getZ());
				return height < 1 ? 0 : 62 + GreatWave.SURFACE + height - boat.getY();
			}));
		}
		// The boards of a boat are three pixels thick.
		check(deepest < 0.19, at("the wave should stay out of the boat: %.2f over its keel at most", deepest));
		double rest = this.context.computeOnClient(client -> client.player.getVehicle() == null ? 0 : client.player.getVehicle().getY());
		if (aboard && !this.waveAbout()) {
			check(Math.abs(rest - 62.52) < 0.25, "the boat should settle back on the water: " + rest);
		}
		this.context.waitTicks(10);
		this.leave();
		return aboard ? highest - 62.52 : -1;
	}

	/** Somewhere in the band with no harbor, and no current that would carry the boat off. */
	Vec3 openWater() {
		// Worked out afresh each time, because the storm moves.
		double clear = this.game.getServer().computeOnServer(server -> {
			List<BlockPos> docks = Harbors.nearest(server.overworld(), BlockPos.containing(this.x(), 62, this.z()), Set.of(), 2).stream().map(harbor -> harbor.dock()).toList();
			double best = 0;
			int fewest = Integer.MAX_VALUE;
			for (int way = 0; way < 360; way += 10) {
				double angle = Math.toRadians(way);
				int streams = 0;
				for (int dx = -40; dx <= 40; dx += 10) {
					for (int dz = -40; dz <= 40; dz += 10) {
						double x = this.x() + Math.cos(angle) * 90 + dx;
						double z = this.z() + Math.sin(angle) * 90 + dz;
						// A harbor that has not been loaded yet does not show a light.
						boolean harbor = docks.stream().anyMatch(dock -> Math.hypot(x - dock.getX(), z - dock.getZ()) < 140);
						streams += harbor || CurrentRider.flowAt(server.overworld(), x, 62, z).isPresent() ? 1 : 0;
					}
				}
				if (streams < fewest) {
					fewest = streams;
					best = angle;
				}
			}
			return best;
		});
		return new Vec3(this.x() + Math.cos(clear) * 90, 62.6, this.z() + Math.sin(clear) * 90);
	}

	private String ahead(Vec3 from, Vec3 way) {
		return this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			StringBuilder seen = new StringBuilder();
			for (int along = 0; along <= 45; along += 15) {
				for (int side = -14; side <= 14; side += 14) {
					BlockPos pos = BlockPos.containing(from.x + way.x * along - way.z * side, 62, from.z + way.z * along + way.x * side);
					seen.append(at("%d/%d %s %s %.2f; ", along, side, level.getBlockState(pos).getBlock().getName().getString(), level.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath()).orElse("?"), Gales.at(level, pos.getX(), pos.getZ()).strength()));
				}
			}
			return seen.toString();
		});
	}

	boolean waveAbout() {
		return this.game.getServer().computeOnServer(server -> {
			for (Entity entity : server.overworld().getAllEntities()) {
				if (entity instanceof GreatWave) {
					return true;
				}
			}
			return false;
		});
	}

	private void waves() {
		Vec3 clear = this.openWater();
		Vec3 blows = this.storm.wind(this.time(), clear.x, clear.z);
		report("in open water: %s", this.ahead(clear.subtract(blows.scale(30)), blows));
		double bow = this.meet(0, 40);
		check(bow > 2.5 && bow < 4.2, at("bow on, the boat should ride up over it: rose %.2f", bow));
		check(this.test.hasGoal("bow_on"), "riding a great wave should count as a goal");
		double slant = this.meet(35, 40);
		check(slant > 2, at("35 degrees off should still be good enough: rose %.2f", slant));
		double stern = this.meet(180, 40);
		check(stern > 2, at("running before it should be too: rose %.2f", stern));
		double broadside = this.meet(90, 40);
		check(broadside < 0, "broadside, it should turn the boat over");

		// Left alone in the band, one should come by itself.
		Vec3 spot = this.openWater();
		// Not waited for: one that has left the part of the sea that is awake never ends.
		this.stillWaves();
		this.board(spot, 0);
		int waited = 0;
		boolean came = false;
		while (!came && waited < 700) {
			this.context.waitTicks(5);
			waited += 5;
			came = this.waveAbout();
		}
		check(came, "a great wave should come by itself: after " + waited + " ticks");
		this.leave();
	}

	private void eye() {
		this.test.command("clear @p");
		this.board(new Vec3(this.x(), 62.6, this.z()), 0);
		this.settle();
		float rain = this.context.computeOnClient(client -> client.level.getRainLevel(1));
		check(rain == 0, "it should be still in the eye: " + rain);
		check(this.test.hasGoal("eye"), "reaching the eye should count as a goal");
		check(this.whale() != null, "the hushwhale should be there");
		check(this.waitForWhale(), "and it should come up");

		// Row over to it, as a player would, and put out a hand.
		this.context.getInput().holdKey((Options options) -> options.keyUp);
		int rowed = 0;
		while (rowed++ < 160) {
			Vec3 whale = this.whale();
			double left = this.context.computeOnClient(client -> {
				Entity boat = client.player.getVehicle();
				if (boat == null || whale == null) {
					return -1.0;
				}
				Vec3 to = whale.subtract(boat.position());
				boat.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
				return to.horizontalDistance();
			});
			if (left < 5.2) {
				break;
			}
			this.context.waitTick();
		}
		this.context.getInput().releaseKey((Options options) -> options.keyUp);
		this.context.waitTicks(12);
		check(this.aboard(), "should still be in the boat beside it");
		this.lookAtWhale();
		this.test.click();
		this.context.waitTicks(10);
		int pearls = this.test.count(new ItemStack(ModContent.STORM_PEARL));
		check(pearls == 1, "touching the hushwhale should give a storm pearl: " + pearls);
		check(this.test.hasGoal("hushwhale"), "and count as a goal");
		this.lookAtWhale();
		this.test.click();
		this.context.waitTicks(10);
		int after = this.test.count(new ItemStack(ModContent.STORM_PEARL));
		check(after == 1, "but only once in each storm: " + after);
		String hurt = this.game.getServer().computeOnServer(server -> {
			for (Entity entity : server.overworld().getAllEntities()) {
				if (entity instanceof Hushwhale whale) {
					boolean harmed = whale.hurtServer(server.overworld(), server.overworld().damageSources().playerAttack(player(server.overworld())), 50);
					return harmed || whale.getHealth() < whale.getMaxHealth() ? "hurt" : "fine";
				}
			}
			return "gone";
		});
		check(hurt.equals("fine"), "it cannot be hurt: " + hurt);
		this.leave();

		this.game.getServer().runOnServer(server -> Storms.get(server.overworld()).clear(server.overworld(), this.storm.fromX(), this.storm.fromZ(), 600));
		int sinking = 0;
		while (this.whale() != null && sinking++ < 90) {
			this.context.waitTicks(5);
		}
		check(this.whale() == null, "when its storm is over the whale should go down and be gone: after " + sinking * 5 + " ticks");
		this.raise();

		// Out again into the weather, and use the pearl.
		this.board(this.openWater(), 0);
		this.settle();
		float before = this.context.computeOnClient(client -> client.level.getRainLevel(1));
		this.test.command("item replace entity @p weapon.mainhand with farshores:storm_pearl");
		this.context.waitTicks(3);
		this.look(0, -30);
		this.test.click();
		this.settle();
		float stilled = this.context.computeOnClient(client -> client.level.getRainLevel(1));
		check(before > 0.95 && stilled == 0, at("a storm pearl should still the storm: rain %.2f, then %.2f", before, stilled));
		int left = this.game.getServer().computeOnServer(server -> player(server.overworld()).getMainHandItem().getCount());
		check(left == 0, "and be used up");
		this.test.command("effect clear @p farshores:stillness");
		this.leave();
	}

	private void shelter() {
		Vec3 spot = this.openWater();
		this.board(spot, 0);
		this.settle();
		double open = this.strengthHere();
		int x = (int) spot.x + 30;
		this.test.command(at("setblock %d 64 %d farshores:lighthouse_lamp", x, (int) spot.z));
		this.settle();
		double lee = this.strengthHere();
		float rain = this.context.computeOnClient(client -> client.level.getRainLevel(1));
		check(open > 0.9 && lee == 0 && rain == 0, at("a lighthouse should hold the storm off: %.2f, then %.2f, rain %.2f", open, lee, rain));
		Vec3 lamp = new Vec3(x, 62, (int) spot.z);
		// From all sides, since there may be land on some of them.
		for (int way = 0; way < 4; way++) {
			Vec3 toward = new Vec3(Math.cos(way * Math.PI / 2), 0, Math.sin(way * Math.PI / 2));
			this.raiseWave(lamp.subtract(toward.scale(100)), toward);
		}
		double nearest = 1000;
		for (int i = 0; i < 300; i += 2) {
			nearest = Math.min(nearest, this.game.getServer().computeOnServer(server -> {
				double near = 1000;
				for (Entity entity : server.overworld().getAllEntities()) {
					if (entity instanceof GreatWave wave && wave.standing(server.overworld().getGameTime()) > 0.1) {
						near = Math.min(near, Math.hypot(wave.getX() - lamp.x, wave.getZ() - lamp.z));
					}
				}
				return near;
			}));
			this.context.waitTicks(2);
		}
		check(nearest > 72 && nearest < 99, at("great waves should die away before a lighthouse: came within %.0f blocks", nearest));
		this.test.command(at("setblock %d 64 %d minecraft:air", x, (int) spot.z));
		this.settle();
		check(this.strengthHere() > 0.9 && this.context.computeOnClient(client -> client.level.getRainLevel(1)) > 0.9, "and without it the storm should be back");
		this.leave();
	}

	private double strengthHere() {
		return this.game.getServer().computeOnServer(server -> Gales.around(player(server.overworld())).strength());
	}

	private void glassAndCommands() {
		boolean recipe = this.game.getServer().computeOnServer(server -> server.getRecipeManager().getRecipes().stream().anyMatch(r -> r.id().identifier().equals(Identifier.fromNamespaceAndPath("farshores", "storm_glass"))));
		check(recipe, "recipe storm_glass");
		this.test.command("clear @p");
		this.test.command("give @p farshores:storm_glass");
		float[] looks = new float[4];
		double[] distances = {0, 95, 500, 1300};
		for (int i = 0; i < distances.length; i++) {
			this.test.command(at("tp @p %.1f 90 %.1f", this.x() + distances[i], this.z()));
			this.context.waitTicks(50);
			looks[i] = this.game.getServer().computeOnServer(server -> player(server.overworld()).getMainHandItem().get(DataComponents.CUSTOM_MODEL_DATA).getFloat(0));
		}
		check(looks[0] == 0 && looks[1] == 3 && looks[2] == 2 && looks[3] == 1, at("the glass should cloud over as a storm comes near: %.0f %.0f %.0f %.0f", looks[0], looks[1], looks[2], looks[3]));
		int[] found = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			Vec3 at = player(level).position();
			int before = Storms.get(level).within(level, at.x, at.z, Storms.SIGHT).size();
			server.getCommands().performPrefixedCommand(player(level).createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER), "farshores storm");
			int called = Storms.get(level).within(level, at.x, at.z, Storms.SIGHT).size();
			server.getCommands().performPrefixedCommand(player(level).createCommandSourceStack().withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER), "farshores storm clear");
			return new int[] {before, called, Storms.get(level).within(level, at.x, at.z, Storms.SIGHT).size()};
		});
		check(found[0] == 1 && found[1] == 2 && found[2] == 0, at("commands should raise and still storms: %d, %d, %d", found[0], found[1], found[2]));
		this.context.waitTicks(50);
		check(this.context.computeOnClient(client -> Gales.known(client.level).isEmpty()), "and the client should hear of it");
	}

	private void naturalStorm() {
		this.test.command("gamerule farshores:storms true");
		Vec3 where = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			for (int ring = 0; ring < 6; ring++) {
				for (int side = 0; side < 8; side++) {
					double x = Math.cos(side * Math.PI / 4) * ring * 2500;
					double z = Math.sin(side * Math.PI / 4) * ring * 2500;
					for (Storm storm : Storms.get(level).within(level, x, z, 2000)) {
						if (storm.vigor(level.getGameTime()) > 0.9) {
							return new Vec3(storm.x(level.getGameTime()), 90, storm.z(level.getGameTime()));
						}
					}
				}
			}
			return null;
		});
		if (where == null) {
			check(false, "there should be a storm of its own somewhere");
			return;
		}
		this.test.command(at("tp @p %.1f 90 %.1f", where.x + 700, where.z));
		this.context.waitTicks(60);
		double off = this.context.computeOnClient(client -> {
			Storm near = Gales.nearest(client.level, client.player.getX(), client.player.getZ());
			return near == null ? -1 : near.distance(client.level.getGameTime(), client.player.getX(), client.player.getZ());
		});
		check(off > 0 && off < 720, at("a storm nobody called should be seen from afar: %.0f blocks off", off));
		this.test.command("gamerule farshores:storms false");
		this.context.waitTicks(60);
		check(this.context.computeOnClient(client -> Gales.known(client.level).isEmpty()), "and the game rule should put a stop to it");
	}

	private void harborWarning() {
		List<String> heard = Collections.synchronizedList(new ArrayList<>());
		Stage.LISTENERS.add((text, overlay) -> heard.add(text));
		BlockPos dock = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			BlockPos near = Harbors.nearest(level, player(level).blockPosition(), Set.of(), 1).getFirst().dock();
			Storms.get(level).call(level, near.getX() + 700, near.getZ());
			return near;
		});
		this.test.command(at("tp @p %d %d %d", dock.getX(), dock.getY() + 1, dock.getZ()));
		this.test.waitForChunks();
		this.context.waitTicks(60);
		String page = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			for (Harbormaster master : level.getEntitiesOfClass(Harbormaster.class, new AABB(dock).inflate(90))) {
				master.interact(player(level), InteractionHand.MAIN_HAND, Vec3.ZERO);
				StringBuilder offers = new StringBuilder();
				master.getOffers().forEach(offer -> offers.append(offer.getCostA().getCount()).append(' ').append(offer.getCostA().getItem()).append(" -> ").append(offer.getResult().getCount()).append(' ').append(offer.getResult().getItem()).append("; "));
				return offers.toString();
			}
			return "no harbormaster";
		});
		this.context.waitTicks(10);
		report("heard at the desk: %s", heard);
		check(heard.stream().anyMatch(line -> line.contains("weather to the")), "the harbormaster should warn of a storm");
		check(page.contains("4 minecraft:emerald -> 1 farshores:storm_glass") && page.contains("1 farshores:storm_pearl -> 10 minecraft:emerald"), "and sell storm glass, and buy pearls: " + page);
		this.context.setScreen(() -> null);
	}

	/** How far someone at sea has to go for one, over many places and times. */
	private void howOften() {
		this.test.command("gamerule farshores:storms true");
		String found = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			RandomSource random = RandomSource.create(4);
			List<Double> distances = new ArrayList<>();
			int none = 0;
			long slowest = 0;
			long all = 0;
			for (int i = 0; i < 150; ) {
				double x = random.nextDouble() * 24000 - 12000;
				double z = random.nextDouble() * 24000 - 12000;
				if (!level.getUncachedBiome((int) x, 62, (int) z).is(BiomeTags.IS_DEEP_OCEAN)) {
					continue;
				}
				i++;
				long began = System.nanoTime();
				List<Storm> storms = Storms.get(level).within(level, x, z, Storms.SIGHT);
				long took = System.nanoTime() - began;
				slowest = Math.max(slowest, took);
				all += took;
				double nearest = storms.stream().mapToDouble(s -> s.distance(level.getGameTime(), x, z)).min().orElse(-1);
				if (nearest < 0) {
					none++;
				} else {
					distances.add(nearest);
				}
			}
			Collections.sort(distances);
			return at(
				"from 150 places at sea: %d with no storm within 2000 blocks, %d inside one, %d within 600; median %.0f; looking took %.1f ms, at worst %.1f ms",
				none, distances.stream().filter(d -> d < Storm.EDGE).count(), distances.stream().filter(d -> d < 600).count(), distances.size() < 75 ? -1 : distances.get(75 - 1), all / 150e6, slowest / 1e6
			);
		});
		report("%s", found);
	}
}
