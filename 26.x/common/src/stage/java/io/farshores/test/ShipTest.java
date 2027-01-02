package io.farshores.test;

import io.farshores.ModContent;
import io.farshores.current.CurrentRider;
import io.farshores.harbor.Harbors;
import io.farshores.ship.Breeze;
import io.farshores.ship.Deck;
import io.farshores.ship.Hull;
import io.farshores.ship.Seat;
import io.farshores.ship.Ship;
import io.farshores.ship.ShipPlans;
import io.farshores.ship.ShipPose;
import io.farshores.test.stage.Stage;
import io.farshores.test.stage.StageWorld;
import io.farshores.voyage.IslandFinder;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static io.farshores.test.VoyageTest.at;
import static io.farshores.test.VoyageTest.check;
import static io.farshores.test.VoyageTest.player;
import static io.farshores.test.VoyageTest.report;

/** Builds a ship, sails her, walks about on her, and looks at her from every side. */
final class ShipTest {
	private static final Function<Options, KeyMapping> FORWARD = options -> options.keyUp;
	private static final Function<Options, KeyMapping> BACK = options -> options.keyDown;
	private static final Function<Options, KeyMapping> RIGHT = options -> options.keyRight;
	private static final Function<Options, KeyMapping> JUMP = options -> options.keyJump;
	private final VoyageTest test;
	private final Stage context;
	private final StageWorld game;
	private BlockPos sea;

	ShipTest(VoyageTest test, Stage context, StageWorld game) {
		this.test = test;
		this.context = context;
		this.game = game;
	}

	/** A long way of open water, with no current in it and no harbor near. */
	private static BlockPos quietSea(ServerLevel level) {
		for (int radius = 600; radius < 9000; radius += 110) {
			int steps = radius / 50;
			for (int step = 0; step < steps; step++) {
				double angle = step * Math.PI * 2 / steps;
				int x = (int) (Math.cos(angle) * radius);
				int z = (int) (Math.sin(angle) * radius);
				boolean good = true;
				for (int i = 0; i < 81 && good; i++) {
					int px = x + (i % 9 - 4) * 40;
					int pz = z + (i / 9 - 4) * 40;
					good = level.getUncachedBiome(px, 62, pz).is(BiomeTags.IS_OCEAN) && !CurrentRider.flowAt(level, px, 62, pz).isPresent();
				}
				IslandFinder.Island island = good ? IslandFinder.nearest(level, new BlockPos(x, 62, z), Set.of(), 1) : null;
				if (good && (island == null || Math.hypot(island.chunk().getMiddleBlockX() - x, island.chunk().getMiddleBlockZ() - z) > 220) && Harbors.nearest(level, new BlockPos(x, 62, z), Set.of(), 1).stream().noneMatch(harbor -> harbor.dock().distSqr(new BlockPos(x, 62, z)) < 300 * 300)) {
					return new BlockPos(x, 63, z);
				}
			}
		}
		throw new AssertionError("no quiet sea found");
	}

	private void begin() {
		this.test.command("gamerule farshores:storms false");
		this.test.command("difficulty peaceful");
		this.sea = this.onServer(ShipTest::quietSea);
		report("quiet sea at %s, wind %s", this.sea.toShortString(), this.onServer(level -> Breeze.at(level, this.sea.getX(), this.sea.getZ())));
	}

	private <T> T onServer(Function<ServerLevel, T> ask) {
		return this.game.getServer().computeOnServer(server -> ask.apply(server.overworld()));
	}

	private <T> T ship(Function<Ship, T> ask) {
		return this.onServer(level -> ask.apply(Ship.about(level).getLast()));
	}

	private <T> T shown(Function<Ship, T> ask) {
		return this.context.computeOnClient(client -> ask.apply(Ship.about(client.level).getLast()));
	}

	private boolean anyShip() {
		return this.onServer(level -> !Ship.about(level).isEmpty());
	}

	/** Where this game's player stands on board, by their own reckoning; null if not aboard. */
	private Vec3 mine() {
		return this.context.computeOnClient(client -> Seat.of(client.player) == null ? null : Seat.of(client.player).at);
	}

	private void hold(ItemStack stack) {
		this.game.getServer().runOnServer(server -> {
			ServerPlayer sailor = player(server.overworld());
			sailor.getInventory().clearContent();
			sailor.getInventory().setItem(0, stack);
			sailor.getInventory().setSelectedSlot(0);
		});
		this.context.waitTicks(4);
	}

	private void lookAt(Vec3 at) {
		Vec3 to = at.subtract(this.context.computeOnClient(client -> client.player.getEyePosition()));
		this.context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance())));
		this.context.waitTick();
	}

	private void lookAtPart(Vec3 onBoard) {
		this.lookAt(this.shown(ship -> ship.pose().toWorld(onBoard)));
	}

	private void press(Function<Options, KeyMapping> key, int ticks) {
		this.context.getInput().holdKeyFor(key, ticks);
		this.context.waitTick();
	}

	/** Puts a finished ship on the sea there. */
	private void launch(Vec3 where, float heading, ShipPlans plans) {
		this.launch(where, heading, plans, ship -> {
		});
	}

	private void launch(Vec3 where, float heading, ShipPlans plans, java.util.function.Consumer<Ship> then) {
		if (this.context.computeOnClient(client -> client.player.position().distanceTo(where)) > 45) {
			this.test.command(at("tp @p %.2f 66 %.2f", where.x, where.z));
			this.test.waitForChunks();
		}
		this.game.getServer().runOnServer(server -> {
			ServerLevel level = server.overworld();
			Ship ship = new Ship(ModContent.SHIP, level);
			ship.launch(plans);
			ship.setAfloat(where.x, 62.89, where.z, heading, player(level));
			level.addFreshEntity(ship);
			then.accept(ship);
		});
		this.context.waitTicks(6);
	}

	private void sink() {
		this.game.getServer().runOnServer(server -> List.copyOf(Ship.about(server.overworld())).forEach(Entity::discard));
		this.context.waitTicks(4);
	}

	private void goAboard(Vec3 onBoard) {
		this.game.getServer().runOnServer(server -> Deck.board(player(server.overworld()), Ship.about(server.overworld()).getLast(), onBoard));
		this.context.waitTicks(4);
	}

	private Vec3 spot(double dx, double dz) {
		return new Vec3(this.sea.getX() + dx + 0.5, 62.89, this.sea.getZ() + dz + 0.5);
	}

	/** The heading on which the wind comes from that many degrees off dead astern. */
	private float offWind(float degrees) {
		Vec3 wind = this.onServer(level -> Breeze.at(level, this.sea.getX(), this.sea.getZ()));
		return (float) Math.toDegrees(Math.atan2(-wind.x, wind.z)) + degrees;
	}

	private static ShipPlans plans(String planks, String logs, DyeColor sail, boolean hold, String name) {
		return new ShipPlans(Identifier.withDefaultNamespace(planks), Identifier.withDefaultNamespace(logs), sail, hold, hold, Optional.ofNullable(name).map(Component::literal));
	}

	// ---- What she can do

	/** Everything said above the hotbar, once each. */
	private final Set<String> said = java.util.Collections.synchronizedSet(new java.util.LinkedHashSet<>());

	private void listen() {
		Stage.LISTENERS.add((text, overlay) -> {
			if (overlay) {
				this.said.add(text);
			}
		});
	}

	private void allSaid() {
		this.said.forEach(line -> report("said: %s", line));
		check(this.said.stream().noneMatch(line -> line.contains("farshores.") || line.contains("%")), "every message has its words");
	}

	void mechanics() {
		this.listen();
		this.begin();
		this.build();
		this.aboard();
		this.underWay();
		this.goals("keel", "ship", "hands_off");
		this.allSaid();
	}

	void others() {
		this.listen();
		this.begin();
		this.smallThings();
		this.carried();
		this.alone();
		this.comesBack();
		this.packed();
		this.wayHome();
		this.goals("bottled_ship");
		this.allSaid();
	}

	private void goals(String... goals) {
		for (String goal : goals) {
			check(this.onServer(level -> {
				var advancement = level.getServer().getAdvancements().get(io.farshores.FarShores.id("voyage/" + goal));
				return advancement != null && player(level).getAdvancements().getOrStartProgress(advancement).isDone();
			}), "goal " + goal);
		}
	}

	private void pier() {
		Vec3 pier = this.spot(0, 0);
		this.test.command("gamemode spectator @p");
		this.test.command(at("tp @p %.2f 70 %.2f", pier.x, pier.z));
		this.test.waitForChunks();
		this.test.command("gamemode survival @p");
		this.test.command(at("fill %d 62 %d %d 62 %d oak_planks", this.sea.getX() - 1, this.sea.getZ() - 1, this.sea.getX() + 1, this.sea.getZ() + 1));
		this.test.command(at("tp @p %.2f 63 %.2f", pier.x, pier.z));
		this.context.waitTicks(3);
	}

	private void build() {
		Vec3 pier = this.spot(0, 0);
		this.pier();
		for (String recipe : new String[] {"keel", "bosuns_pipe"}) {
			check(this.onServer(level -> level.getServer().getRecipeManager().getRecipes().stream().anyMatch(holder -> holder.id().identifier().equals(io.farshores.FarShores.id(recipe)))), "recipe " + recipe);
		}

		this.hold(new ItemStack(ModContent.KEEL));
		this.context.getInput().lookAt(0, 40);
		this.context.waitTick();
		this.test.click();
		this.context.waitTicks(5);
		check(this.anyShip() && !this.ship(Ship::isDecked), "a keel on the water becomes a ship to build");
		check(this.test.count(new ItemStack(ModContent.KEEL)) == 0, "and is used up");
		if (!this.anyShip()) {
			this.test.shotWithGui("no-ship");
			report("player %s looks %s, ships fit: %s", this.context.computeOnClient(client -> client.player.position() + " " + client.player.getXRot() + " " + client.player.getMainHandItem() + " " + client.hitResult.getType()), this.context.computeOnClient(client -> client.player.pick(4.5, 1, true).getLocation()), this.onServer(level -> {
				StringBuilder all = new StringBuilder();
				for (double off = 0.5; off <= 7; off += 1.3) {
					all.append(Ship.fits(level, pier.x, 62.89, pier.z + 2 + off, 90)).append(' ').append(Ship.fits(level, pier.x, 62.89, pier.z + 2 + off, 0)).append(' ');
				}
				return all.toString();
			}));
			throw new AssertionError("no ship to go on with");
		}
		Vec3 there = this.ship(ship -> ship.pose().toLocal(pier));
		report("she lies %.1f %.1f from the pier's middle, in her own terms", there.x, there.z);

		this.hold(new ItemStack(Items.SPRUCE_PLANKS, 30));
		this.lookAtPart(new Vec3(0, 0.3, 0));
		this.test.click();
		this.context.waitTicks(3);
		check(this.ship(Ship::planks) == 30, "thirty planks go in at once: " + this.ship(Ship::planks));
		this.hold(new ItemStack(Items.OAK_PLANKS, 30));
		this.test.click();
		this.context.waitTicks(3);
		check(this.ship(Ship::isDecked) && this.test.count(new ItemStack(Items.OAK_PLANKS)) == 12, "eighteen more finish the deck, and the rest is kept: " + this.test.count(new ItemStack(Items.OAK_PLANKS)));
		check(this.shown(Ship::isDecked), "the client sees the deck");
		check(this.mine() == null, "nobody is aboard yet");
		this.hold(new ItemStack(Items.SPRUCE_LOG, 6));
		this.test.click();
		this.context.waitTicks(3);
		check(this.ship(Ship::hasMast), "six logs make a mast");
		this.hold(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("red_wool")), 16));
		this.test.click();
		this.context.waitTicks(3);
		check(this.ship(Ship::isBuilt) && this.ship(Ship::sailColor) == DyeColor.RED, "sixteen red wool make a red sail");
		this.hold(new ItemStack(Items.BARREL));
		this.test.click();
		this.context.waitTicks(3);
		this.hold(new ItemStack(Items.LANTERN));
		this.test.click();
		this.context.waitTicks(3);
		check(this.ship(Ship::hasHold) && this.ship(Ship::hasLamp), "a barrel and a lantern are fitted");
		ItemStack tag = new ItemStack(Items.NAME_TAG);
		tag.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Petrel"));
		this.hold(tag);
		this.test.click();
		this.context.waitTicks(3);
		check(this.ship(ship -> ship.getName().getString()).equals("Petrel"), "a name tag names her");
		check(this.shown(ship -> drawn(ship).contains(ship.pose().toWorld(new Vec3(0, 10, Hull.MAST))) && drawn(ship).contains(ship.pose().toWorld(new Vec3(0, 1, Hull.STEM)))), "mods that leave out what is hidden know how tall and how long she is");
	}

	/** The room she takes up on screen, as her renderer tells it to the game and to other mods. */
	private static AABB drawn(Ship ship) {
		try {
			var box = EntityRenderer.class.getDeclaredMethod("getBoundingBoxForCulling", Entity.class, float.class);
			box.setAccessible(true);
			return (AABB) box.invoke(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(ship), ship, 1F);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private void aboard() {
		this.hold(ItemStack.EMPTY);
		this.lookAtPart(new Vec3(0, 0.8, -2.5));
		this.test.click();
		this.context.waitTicks(6);
		Vec3 at = this.mine();
		check(at != null, "a click on her side brings you aboard at " + at);
		if (at == null) {
			this.goAboard(new Vec3(0, Hull.DECK, 2));
		}
		check(this.onServer(level -> Seat.of(player(level)) != null), "the server knows");
		this.context.waitTicks(10);
		at = this.mine();
		check(at != null && Math.abs(at.y - Hull.DECK) < 0.01 && Hull.isOn(at), "and leaves you standing on the deck: " + at);

		// Walking, with the ship lying still
		this.goAboard(new Vec3(0.9, Hull.DECK, 3));
		this.lookAtPart(new Vec3(0.9, Hull.DECK, -3));
		Vec3 from = this.mine();
		this.press(FORWARD, 12);
		this.context.waitTicks(5);
		Vec3 to = this.mine();
		check(to != null && from.z - to.z > 1.5 && Math.abs(to.y - Hull.DECK) < 0.01, "twelve ticks of walking aft: " + from + " -> " + to);
		this.press(FORWARD, 90);
		to = this.mine();
		check(to != null && to.z < -4.4 && to.z > Hull.STERN, "you walk up to the stern rail and no further: " + to);

		// Onto the hatch, by itself
		this.goAboard(new Vec3(0, Hull.DECK, 0.3));
		this.lookAtPart(new Vec3(0, Hull.DECK, -3));
		this.press(FORWARD, 6);
		this.context.waitTicks(3);
		to = this.mine();
		check(to != null && to.y > Hull.DECK + 0.05, "up onto the hatch: " + to);
	}

	/** How far off her place on deck this player is drawn, and how far the server thinks they are from there. */
	private double gap() {
		Vec3 here = this.mine();
		Vec3 there = this.onServer(level -> Seat.of(player(level)) == null ? null : Seat.of(player(level)).at);
		return here == null || there == null ? 99 : here.distanceTo(there);
	}

	private void takeWheel() {
		this.goAboard(new Vec3(0, Hull.DECK, -4.3));
		this.lookAtPart(new Vec3(0, Hull.DECK + 0.9, Hull.WHEEL));
		this.test.click();
		this.context.waitTicks(5);
	}

	private boolean steering() {
		return this.context.computeOnClient(client -> client.player.getVehicle() instanceof Ship);
	}

	private void underWay() {
		this.sink();
		this.hold(ItemStack.EMPTY);
		float heading = this.offWind(70);
		this.launch(this.spot(0, 45), heading, plans("oak_planks", "spruce_log", DyeColor.WHITE, true, "Petrel"));
		this.takeWheel();
		check(this.steering(), "a click on the wheel takes it");
		if (!this.steering()) {
			this.game.getServer().runOnServer(server -> player(server.overworld()).startRiding(Ship.about(server.overworld()).getLast()));
			this.context.waitTicks(3);
		}
		this.press(FORWARD, 2);
		this.context.waitTicks(3);
		check(this.ship(Ship::sail) == 1, "forward once: half sail");
		this.press(FORWARD, 2);
		this.context.waitTicks(3);
		check(this.ship(Ship::sail) == 2, "forward twice: full sail");
		this.context.waitTicks(160);
		double reaching = this.pace(40);
		float now = this.ship(ship -> ship.pose().yaw);
		check(reaching > 8 && reaching < 14, at("with the wind across her she makes %.2f blocks a second", reaching));
		check(Math.abs(net.minecraft.util.Mth.wrapDegrees(now - heading)) < 1, "and holds her course");
		check(this.shown(ship -> ship.hoisted) > 0.95, "her sail is up on screen");
		report("heel %.1f swing %.1f", this.shown(ship -> ship.pose().roll), this.shown(ship -> ship.swing));

		this.press(RIGHT, 60);
		this.context.waitTicks(30);
		float turned = net.minecraft.util.Mth.wrapDegrees(this.ship(ship -> ship.pose().yaw) - now);
		check(turned > 60 && turned < 140, at("three seconds of right wheel turn her %.0f degrees", turned));
		check(Math.abs(net.minecraft.util.Mth.wrapDegrees(this.shown(ship -> ship.pose().yaw) - this.ship(ship -> ship.pose().yaw))) < 1, "the client agrees on her heading");

		// How evenly she moves on screen, though the server only says now and then where she is. She may gather way or lose it, but not in jerks.
		StringBuilder steps = new StringBuilder();
		double last = -1;
		double jerk = 0;
		for (int i = 0; i < 40; i++) {
			this.context.waitTick();
			double step = this.shown(ship -> Math.hypot(ship.getX() - ship.xo, ship.getZ() - ship.zo));
			jerk = last < 0 ? 0 : Math.max(jerk, Math.abs(step - last));
			last = step;
			steps.append(at(" %.3f", step));
		}
		report("blocks a tick:%s", steps);
		check(last > 0.1 && jerk < 0.02, at("she glides: never more than %.3f blocks a tick faster or slower than the tick before", jerk));

		// Hands off
		this.context.getInput().holdShift();
		this.context.waitTicks(3);
		this.context.getInput().releaseShift();
		this.context.waitTicks(8);
		Vec3 stood = this.mine();
		check(!this.steering() && stood != null && stood.distanceTo(Hull.HELM) < 0.4, "letting go leaves you standing at the wheel: " + stood);
		double most = 0;
		Vec3 before = this.ship(Entity::position);
		for (int i = 0; i < 60; i++) {
			this.context.waitTick();
			Vec3 at = this.mine();
			most = Math.max(most, at == null ? 99 : at.subtract(stood).horizontalDistance());
		}
		double went = this.ship(Entity::position).distanceTo(before);
		check(went > 10 && most < 0.01, at("she goes %.1f blocks on by herself, and you do not slide: %.4f", went, most));
		check(this.gap() < 0.01, at("the server has you in the same place: %.4f", this.gap()));

		for (Vec3 to : new Vec3[] {new Vec3(0.8, Hull.DECK, 3.4), new Vec3(-1, Hull.DECK, -4), new Vec3(1, Hull.DECK, 2)}) {
			this.goAboard(to);
			Vec3 at = this.mine();
			check(at != null && at.distanceTo(to) < 0.1, "put down at " + to + " under way: " + this.where());
		}

		// Walking, jumping and looking about while she sails
		this.goAboard(new Vec3(-0.9, Hull.DECK, -2.5));
		this.lookAtPart(new Vec3(-0.9, Hull.DECK, 6));
		Vec3 from = this.mine();
		this.press(FORWARD, 14);
		this.context.waitTicks(4);
		Vec3 to = this.mine();
		check(to != null && to.z - from.z > 1.6 && Math.abs(to.x - from.x) < 0.35, "walking forward while she sails: " + from + " -> " + to);
		double top = 0;
		this.context.getInput().holdKey(JUMP);
		this.context.waitTicks(2);
		this.context.getInput().releaseKey(JUMP);
		Vec3 leapt = this.mine();
		for (int i = 0; i < 16; i++) {
			this.context.waitTick();
			Vec3 at = this.mine();
			top = Math.max(top, at == null ? 0 : at.y - Hull.DECK);
		}
		Vec3 landed = this.mine();
		check(top > 1 && top < 1.5 && landed != null && Math.abs(landed.y - Hull.DECK) < 0.02 && landed.subtract(leapt).horizontalDistance() < 0.1, at("a jump goes up %.2f and comes down where it began, off by %.3f", top, landed == null ? 99 : landed.subtract(leapt).horizontalDistance()));
		check(this.gap() < 0.05, at("the server kept up: %.4f", this.gap()));

		from = this.mine();
		this.context.getInput().holdShift();
		this.context.waitTicks(2);
		this.press(FORWARD, 12);
		this.context.getInput().releaseShift();
		this.context.waitTicks(4);
		to = this.mine();
		check(to != null && from != null && to.z - from.z > 0.4 && to.z - from.z < 1.4, "crouching you creep along: " + from + " -> " + to);

		// How smoothly the deck is drawn under your feet
		check(this.steady() < 0.005, at("your feet keep to the planks between ticks: %.5f", this.steady()));
		check(this.context.computeOnClient(client -> client.player.onGround()), "you count as standing");
		check(this.onServer(level -> player(level).getHealth()) == 20, "unhurt");
		this.context.waitTicks(90);
	}

	private String where() {
		return this.mine() + " (server " + this.onServer(level -> Seat.of(player(level)) == null ? null : Seat.of(player(level)).at) + ")";
	}

	/** The most the player and the deck are apart, over the parts of a tick in between. */
	private double steady() {
		return this.context.computeOnClient(client -> {
			Ship ship = Ship.about(client.level).getLast();
			Vec3 at = ship.pose().toLocal(client.player.position());
			double worst = 0;
			for (float part = 0; part <= 1; part += 0.25F) {
				worst = Math.max(worst, ship.pose(part).toWorld(at).distanceTo(client.player.getPosition(part)));
			}
			return worst;
		});
	}

	private double pace(int ticks) {
		Vec3 from = this.ship(Entity::position);
		this.context.waitTicks(ticks);
		return this.ship(Entity::position).subtract(from).horizontalDistance() / ticks * 20;
	}

	private void smallThings() {
		// Thinking better of it halfway through
		this.pier();
		this.launch(this.spot(0, 4.2), 90, ShipPlans.PLAIN, ship -> ship.unbuild(48, 6, 5));
		this.hold(ItemStack.EMPTY);
		this.lookAtPart(new Vec3(0, 0.4, 0));
		for (int i = 0; i < 4; i++) {
			this.context.getInput().holdKeyFor((Options options) -> options.keyAttack, 1);
			this.context.waitTicks(8);
		}
		check(!this.anyShip(), "four blows take an unfinished ship apart");
		String got = this.onServer(level -> {
			java.util.Map<String, Integer> all = new java.util.TreeMap<>();
			for (Entity entity : level.getAllEntities()) {
				// Not the kelp from where the pier went, nor what falls down in some cave
				if (entity instanceof net.minecraft.world.entity.item.ItemEntity item && !item.getItem().is(Items.KELP) && item.distanceTo(player(level)) < 16) {
					all.merge(item.getItem().getItem().toString(), item.getItem().getCount(), Integer::sum);
				}
			}
			for (int slot = 0; slot < 36; slot++) {
				ItemStack stack = player(level).getInventory().getItem(slot);
				if (!stack.isEmpty()) {
					all.merge(stack.getItem().toString(), stack.getCount(), Integer::sum);
				}
			}
			return all.toString();
		});
		check(got.equals("{farshores:keel=1, minecraft:oak_planks=48, minecraft:spruce_log=6, minecraft:white_wool=5}"), "and everything comes back: " + got);
		this.test.command("kill @e[type=item]");

		// A finished one takes no harm, and dye takes
		this.launch(this.spot(0, 4.2), 90, plans("oak_planks", "spruce_log", DyeColor.WHITE, true, null));
		this.lookAtPart(new Vec3(0, 0.4, 0));
		for (int i = 0; i < 6; i++) {
			this.context.getInput().holdKeyFor((Options options) -> options.keyAttack, 1);
			this.context.waitTicks(4);
		}
		check(this.anyShip(), "a finished one stands it");
		this.hold(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("cyan_dye")), 2));
		this.test.click();
		this.context.waitTicks(4);
		check(this.ship(Ship::sailColor) == DyeColor.CYAN, "dye changes her sail");

		// Someone else's
		String saved = this.onServer(level -> {
			Ship ship = Ship.about(level).getLast();
			var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
			ship.saveWithoutId(out);
			return out.buildResult().toString();
		});
		report("saved as %s", saved);
		this.test.command("data modify entity @e[type=farshores:ship,limit=1] Owner set value [I;1,2,3,4]");
		this.context.waitTicks(3);
		this.hold(new ItemStack(Items.GLASS_BOTTLE));
		this.context.getInput().holdShift();
		this.context.waitTicks(3);
		this.lookAtPart(new Vec3(0, 0.4, 0));
		this.test.click();
		this.context.getInput().releaseShift();
		this.context.waitTicks(4);
		check(this.anyShip() && this.said.contains("She belongs to someone else"), "another's ship does not go in your bottle");
		this.sink();

		// A keel laid from a rowing boat
		Vec3 boat = this.spot(20, 20);
		this.test.command(at("summon oak_boat %.1f 62.6 %.1f {Tags:[\"keel\"]}", boat.x, boat.z));
		this.test.command("ride @p mount @e[tag=keel,limit=1]");
		this.context.waitTicks(10);
		this.hold(new ItemStack(ModContent.KEEL));
		this.context.getInput().lookAt(0, 25);
		this.context.waitTicks(2);
		this.test.click();
		this.context.waitTicks(5);
		check(this.anyShip(), "a keel can be laid from a boat");
		this.test.command("ride @p dismount");
		this.test.command("kill @e[tag=keel]");
		this.sink();

		// Fishing over the side
		this.launch(this.spot(0, 30), this.offWind(60), plans("oak_planks", "spruce_log", DyeColor.WHITE, true, null));
		this.goAboard(new Vec3(1, Hull.DECK, -1));
		this.hold(new ItemStack(Items.FISHING_ROD));
		this.lookAtPart(new Vec3(9, 1.2, -1));
		this.test.click();
		int wet = 0;
		StringBuilder seen = new StringBuilder();
		for (int i = 0; i < 60; i++) {
			this.context.waitTick();
			String now = this.onServer(level -> {
				var hook = player(level).fishing;
				return hook == null ? "none" : (hook.isInWater() ? "wet " : "dry ") + at("%.2f", hook.getY()) + (hook.getHookedIn() == null ? "" : " holds " + hook.getHookedIn().getType().getDescription().getString());
			});
			wet += now.startsWith("wet") ? 1 : 0;
			if (i % 6 == 0 || now.equals("none")) {
				seen.append(now).append(", ");
			}
		}
		report("the hook: %s", seen);
		check(wet > 15 && this.onServer(level -> player(level).fishing != null), "a line cast from the deck lies in the water, " + wet + " of 60 ticks");
		this.test.click();
		this.context.waitTicks(5);
	}

	void fishing() {
		this.listen();
		this.begin();
		this.smallThings();
	}

	private void carried() {
		// Animals and things on deck
		this.sink();
		this.launch(this.spot(0, 45), this.offWind(0), plans("oak_planks", "spruce_log", DyeColor.WHITE, true, null));
		this.goAboard(Hull.HELM);
		Vec3 cow = this.ship(ship -> ship.pose().toWorld(new Vec3(0.8, 1.1, 2.6)));
		Vec3 thing = this.ship(ship -> ship.pose().toWorld(new Vec3(-0.8, 1.3, 2)));
		this.test.command(at("summon cow %.2f %.2f %.2f {NoAI:0b,Tags:[\"hand\"]}", cow.x, cow.y, cow.z));
		this.test.command(at("summon item %.2f %.2f %.2f {Item:{id:\"minecraft:apple\"},PickupDelay:32767,Tags:[\"hand\"]}", thing.x, thing.y, thing.z));
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(2));
		this.context.waitTicks(120);
		String where = this.onServer(level -> {
			StringBuilder all = new StringBuilder();
			for (Entity entity : level.getAllEntities()) {
				if (entity.entityTags().contains("hand")) {
					Seat seat = Seat.of(entity);
					all.append(entity.getType().getDescription().getString()).append(' ').append(seat == null ? "left behind" : "aboard").append(' ');
				}
			}
			return all.toString();
		});
		check(!where.contains("left") && where.contains("aboard"), "a cow and an apple come along: " + where);
		double apart = this.context.computeOnClient(client -> {
			double worst = 0;
			Ship ship = Ship.about(client.level).getLast();
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity.getType() == net.minecraft.world.entity.EntityTypes.COW) {
					Vec3 local = ship.pose().toLocal(entity.position());
					worst = Seat.of(entity) == null ? 99 : Math.abs(local.y - Hull.DECK);
				}
			}
			return worst;
		});
		check(apart < 0.05, at("on screen the cow stands on the deck too: %.3f", apart));
		report("sails %.2f blocks a second straight before the wind", this.pace(40));
		this.test.command("kill @e[tag=hand]");

		// And into it
		this.sink();
		this.launch(this.spot(0, 45), this.offWind(180), plans("oak_planks", "spruce_log", DyeColor.WHITE, true, null));
		this.goAboard(Hull.HELM);
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(2));
		this.context.waitTicks(200);
		double against = this.pace(40);
		check(against > 2 && against < 7, at("into the wind she only makes %.2f", against));
	}

	private void alone() {
		// Land ahead
		this.sink();
		float heading = this.offWind(60);
		this.launch(this.spot(0, 45), heading, plans("oak_planks", "spruce_log", DyeColor.WHITE, true, null));
		Vec3 way = Vec3.directionFromRotation(0, heading);
		Vec3 wall = this.spot(0, 45).add(way.scale(45));
		this.test.command(at("fill %d 60 %d %d 66 %d stone", (int) wall.x - 5, (int) wall.z - 5, (int) wall.x + 5, (int) wall.z + 5));
		this.goAboard(new Vec3(0.9, Hull.DECK, 0));
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(2));
		this.context.waitTicks(170);
		double off = this.ship(Entity::position).distanceTo(wall);
		check(this.ship(Ship::sail) == 0 && this.pace(10) < 0.3, at("with nobody at the wheel she stops short of land, %.1f from the middle of it", off));

		// Driven at it
		this.takeWheel();
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(2));
		this.context.waitTicks(160);
		Vec3 bow = this.ship(ship -> ship.pose().toWorld(new Vec3(0, 0.5, 5)));
		check(this.pace(20) < 1.5 && this.onServer(level -> level.getBlockState(BlockPos.containing(bow)).isAir() || !level.getFluidState(BlockPos.containing(bow)).isEmpty()), "sailed into it she stops, and does not go through: " + bow);
		check(this.steering(), "and you are still at the wheel");
		this.press(BACK, 2);
		this.context.waitTicks(2);
		this.press(BACK, 2);
		this.context.waitTicks(2);
		this.context.getInput().holdKey(BACK);
		this.context.waitTicks(80);
		double back = this.ship(Entity::position).distanceTo(wall);
		this.context.getInput().releaseKey(BACK);
		check(back > this.ship(Entity::position).distanceTo(wall) - 3 && back > 12.5, at("holding back with the sail down backs her off, to %.1f", back));

		// Overboard
		this.sink();
		this.launch(this.spot(-60, 30), this.offWind(-60), plans("oak_planks", "spruce_log", DyeColor.WHITE, true, null));
		this.goAboard(new Vec3(0.6, Hull.DECK, 2));
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(2));
		this.context.waitTicks(60);
		this.lookAtPart(new Vec3(9, Hull.DECK, 2));
		this.context.getInput().holdKey(FORWARD);
		this.context.waitTicks(10);
		Vec3 railed = this.mine();
		check(railed != null && railed.x > 1, "the rail keeps you on board: " + railed);
		this.context.getInput().holdKey(JUMP);
		this.context.waitTicks(16);
		this.context.getInput().releaseKey(JUMP);
		this.context.waitTicks(10);
		this.context.getInput().releaseKey(FORWARD);
		check(this.mine() == null && this.onServer(level -> Seat.of(player(level)) == null), "a jump over it does not: " + this.mine());
		this.context.waitTicks(110);
		check(this.ship(Ship::sail) == 0 && this.pace(10) < 0.4, "left alone she takes in her sail and waits");
		double away = this.onServer(level -> Ship.about(level).getLast().distanceTo(player(level)));
		report("she is %.1f blocks off, and you are in the water: %s", away, this.context.computeOnClient(client -> client.player.isInWater()));

		// Swimming into her side
		this.game.getServer().runOnServer(server -> {
			ServerPlayer sailor = player(server.overworld());
			Vec3 beside = Ship.about(server.overworld()).getLast().pose().toWorld(new Vec3(4, -0.9, 0));
			sailor.teleportTo(beside.x, beside.y, beside.z);
		});
		this.context.waitTicks(5);
		this.lookAtPart(new Vec3(0, 0, 0));
		this.press(FORWARD, 60);
		Vec3 stopped = this.context.computeOnClient(client -> Ship.about(client.level).getLast().pose().toLocal(client.player.position()));
		check(Hull.beam(stopped.z) <= Math.abs(stopped.x) + 0.05 || stopped.y < -2, "you cannot swim through her: " + stopped);
		this.lookAtPart(new Vec3(Hull.beam(stopped.z), 0.6, stopped.z));
		this.test.click();
		this.context.waitTicks(6);
		check(this.mine() != null, "a click from the water climbs aboard: " + this.mine());
	}

	/** Someone whose game is still loading when they come back misses it the first time they are put on deck. */
	private void comesBack() {
		Vec3 place = new Vec3(0.9, Hull.DECK, 3);
		this.goAboard(place);
		this.context.waitTicks(3);
		this.game.getServer().runOnServer(server -> Deck.left(player(server.overworld())));
		Vec3 away = this.ship(ship -> ship.position()).add(20, 1, 0);
		for (int time = 0; time < 2; time++) {
			this.test.command(at("tp @p %.2f %.2f %.2f", away.x, away.y, away.z));
			for (int i = 0; i < 60 && this.onServer(level -> Seat.of(player(level)) == null); i++) {
				this.context.waitTick();
			}
		}
		this.context.waitTicks(10);
		Vec3 at = this.mine();
		check(at != null && at.distanceTo(place) < 0.1 && this.gap() < 0.1, "coming back to her, you are where you were, also if it takes two tries: " + at);
		this.context.waitTicks(25);
		this.test.command(at("tp @p %.2f %.2f %.2f", away.x, away.y, away.z));
		this.context.waitTicks(50);
		check(this.onServer(level -> Seat.of(player(level)) == null), "and after that you may leave her again");
	}

	private void packed() {
		// The hold
		this.hold(new ItemStack(Items.GLASS_BOTTLE));
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setItem(0, new ItemStack(Items.DIAMOND, 3)));
		this.goAboard(new Vec3(0, Hull.DECK, 0.4));
		this.lookAtPart(new Vec3(0, Hull.HATCH_TOP, -0.8));
		this.test.click();
		this.context.waitTicks(5);
		boolean open = this.context.computeOnClient(client -> client.gui.screen() instanceof AbstractContainerScreen<?>);
		check(open, "a click on the hatch opens the hold");
		if (open) {
			int slots = this.context.computeOnClient(client -> client.player.containerMenu.slots.size());
			check(slots == 54 + 36, "fifty-four places in it: " + slots);
			this.context.runOnClient(client -> client.player.closeContainer());
			this.context.waitTicks(3);
		}

		this.crouchAndClick();
		check(this.anyShip(), "with cargo in her she will not go in a bottle");
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().clearContent());
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setCustomName(Component.literal("Petrel")));
		this.crouchAndClick();
		check(!this.anyShip() && this.test.count(new ItemStack(ModContent.BOTTLED_SHIP)) == 1 && this.test.count(new ItemStack(Items.GLASS_BOTTLE)) == 0, "empty, she does");
		check(this.mine() == null, "and you are in the water where she was");
		ItemStack bottled = this.onServer(level -> player(level).getMainHandItem().copy());
		report("in hand: %s", bottled.getHoverName().getString());

		this.pier();
		this.context.getInput().lookAt(0, 40);
		this.context.waitTick();
		this.test.click();
		this.context.waitTicks(5);
		check(this.anyShip() && this.ship(Ship::isBuilt) && this.ship(Ship::hasHold) && this.ship(ship -> ship.getName().getString()).equals("Petrel"), "let out on the water, she is all there");
		check(this.test.count(new ItemStack(Items.GLASS_BOTTLE)) == 1, "and the bottle comes back");
	}

	private void crouchAndClick() {
		this.context.getInput().holdShift();
		this.context.waitTicks(3);
		this.lookAtPart(new Vec3(0.3, Hull.DECK, 2.6));
		this.test.click();
		this.context.waitTicks(2);
		this.context.getInput().releaseShift();
		this.context.waitTicks(4);
	}

	private void wayHome() {
		check(this.onServer(level -> io.farshores.voyage.Voyages.get(level).of(player(level).getUUID()).ship() != null), "you have a ship to call");
		this.hold(new ItemStack(ModContent.BOSUNS_PIPE));
		this.context.getInput().lookAt(0, -80);
		this.context.waitTick();
		this.test.click();
		this.context.waitTicks(3);
		check(this.said.stream().anyMatch(line -> line.contains("Petrel") && line.contains("blocks")), "the pipe says where she lies");
		Predicate<ServerLevel> saved = level -> Ship.about(level).getLast().plans().name().isPresent();
		check(this.onServer(saved::test), "she keeps her name");
	}

	// ---- Storms

	void rough() {
		StormTest weather = new StormTest(this.test, this.context, this.game);
		weather.raise();
		this.test.command("difficulty peaceful");
		this.test.command("gamemode survival @p");
		this.test.command("effect give @p minecraft:night_vision infinite 0 true");
		ShipPlans plans = plans("oak_planks", "spruce_log", DyeColor.WHITE, true, "Petrel");
		String[] names = {"bow", "side"};
		for (int i = 0; i < 2; i++) {
			this.sink();
			Vec3 spot = weather.openWater();
			Vec3 wind = weather.storm.wind(weather.time(), spot.x, spot.z);
			float into = (float) Math.toDegrees(Math.atan2(wind.x, -wind.z));
			this.launch(spot, into + i * 90, plans);
			Vec3 stand = new Vec3(0.9, Hull.DECK, 2.6);
			this.goAboard(stand);
			this.context.waitTicks(40);
			if (i == 1) {
				this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(1));
			}
			weather.raiseWave(spot.subtract(wind.scale(38)), wind);
			double highest = 0;
			double steepest = 0;
			double slid = 0;
			double off = 0;
			boolean seated = true;
			Vec3 from = this.mine();
			for (int tick = 0; tick < 130; tick++) {
				this.context.waitTick();
				ShipPose pose = this.shown(Ship::pose);
				highest = Math.max(highest, pose.y - 62.89);
				steepest = Math.max(steepest, Math.max(Math.abs(pose.pitch), Math.abs(pose.roll)));
				Vec3 at = this.mine();
				seated &= at != null;
				if (at != null) {
					slid = Math.max(slid, at.subtract(from).horizontalDistance());
					off = Math.max(off, Math.abs(at.y - Hull.DECK));
				}
				if (tick == 58 || tick == 72) {
					this.lookAtPart(i == 0 ? new Vec3(0.2, 2.6, 9) : new Vec3(9, 2.6, 3));
					this.test.shot("rough-" + names[i] + "-" + tick);
				}
			}
			check(highest > 1.8 && highest < 4.6, at("%s on, she rides up over a great wave: %.1f high, leaning %.0f degrees", names[i], highest, steepest));
			check(seated && slid < 0.05 && off < 0.05, at("and you keep your place on deck: slid %.3f, lifted %.3f, aboard %s", slid, off, seated));
			check(this.onServer(level -> player(level).getHealth()) == 20, "unhurt");
			if (i == 0) {
				this.goals("bow_on", "storm");
			} else {
				check(this.ship(Ship::sail) == 0, "broadside brings her sail down");
			}
		}

		// Seen from the wheel
		this.sink();
		Vec3 spot = weather.openWater();
		Vec3 wind = weather.storm.wind(weather.time(), spot.x, spot.z);
		this.launch(spot, (float) Math.toDegrees(Math.atan2(wind.x, -wind.z)), plans);
		this.game.getServer().runOnServer(server -> player(server.overworld()).startRiding(Ship.about(server.overworld()).getLast()));
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		this.context.waitTicks(20);
		weather.raiseWave(spot.subtract(wind.scale(38)), wind);
		this.context.waitTicks(50);
		for (int i = 0; i < 4; i++) {
			this.context.waitTicks(5);
			this.context.getInput().lookAt(this.shown(ship -> ship.pose().yaw) + 65, 8);
			this.context.waitTick();
			this.test.shot("rough-over-" + i);
		}
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

		// The storm finds a ship by itself.
		while (weather.waveAbout()) {
			this.context.waitTicks(10);
		}
		int waited = 0;
		while (!weather.waveAbout() && waited < 700) {
			this.context.waitTicks(5);
			waited += 5;
		}
		check(waited < 700, "a wave comes at a ship by itself: after " + waited + " ticks");

		// And what helps against it helps at the wheel.
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(1));
		this.context.waitTicks(120);
		check(this.steering(), "still at the wheel");
	}

	/** In the eye of a storm, with company. */
	void calm() {
		StormTest weather = new StormTest(this.test, this.context, this.game);
		weather.raise();
		this.test.command("difficulty peaceful");
		this.test.command("gamemode survival @p");
		Vec3 eye = new Vec3(weather.x(), 62.89, weather.z());
		this.launch(eye, 30, plans("oak_planks", "spruce_log", DyeColor.WHITE, true, "Petrel"));
		this.goAboard(new Vec3(1, Hull.DECK, 0));
		boolean up = weather.waitForWhale();
		check(up, "the hushwhale comes up to a ship as it does to a boat");
		if (up) {
			Vec3 whale = weather.whale();
			Vec3 beside = this.ship(ship -> ship.pose().toLocal(whale));
			check(Math.abs(beside.x) > Hull.beam(Math.clamp(beside.z, Hull.STERN, Hull.STEM)) + 1.5 || Math.abs(beside.z) > 7, "beside her, not under her: " + beside);
			weather.lookAtWhale();
			this.test.shot("ship-and-whale");
		}

		// The conch, from the wheel
		this.sink();
		Vec3 out = eye.add(500, 0, 0);
		this.launch(out, 90, plans("oak_planks", "spruce_log", DyeColor.WHITE, true, "Petrel"));
		this.hold(new ItemStack(ModContent.CONCH));
		this.takeWheel();
		this.context.getInput().lookAt(this.shown(ship -> ship.pose().yaw), -60);
		this.context.waitTick();
		this.test.click();
		this.context.waitTicks(80);
		double pace = this.pace(20);
		check(this.steering() && pace > 5, at("the conch carries her along with her sail down: %.1f blocks a second", pace));
	}

	// ---- What she looks like

	void pictures() {
		this.begin();
		this.test.command("gamemode spectator @p");
		float heading = 0;
		// On the stocks
		int[][] stages = {{0, 0, 0}, {14, 0, 0}, {30, 0, 0}, {48, 3, 0}, {48, 6, 8}};
		this.test.view(this.spot(0, 0).x, 66, this.spot(0, -20).z, this.spot(0, 0).x, 63, this.spot(0, 0).z);
		for (int i = 0; i < stages.length; i++) {
			int[] stage = stages[i];
			this.launch(this.spot((2 - i) * 7.5, (i - 2) * 2.5), -60, ShipPlans.PLAIN, ship -> ship.unbuild(stage[0], stage[1], stage[2]));
		}
		this.from(-1, 73.5, -17, 0, 63.4, 0);
		this.test.shot("building");
		this.sink();

		float reach = this.offWind(75);
		this.underSail("full", reach, plans("oak_planks", "spruce_log", DyeColor.WHITE, true, "Petrel"), 2);
		this.underSail("furled", reach, plans("spruce_planks", "oak_log", DyeColor.RED, false, "Wild Goose"), 0);
		this.underSail("half", reach + 180, plans("dark_oak_planks", "dark_oak_log", DyeColor.BLUE, true, "Night Heron"), 1);

		// Evening, and home by the light on her stern
		this.test.command("time set 12600");
		this.test.command("gamemode survival @p");
		this.launch(this.spot(0, 0), reach, plans("spruce_planks", "spruce_log", DyeColor.RED, true, "Petrel"));
		this.goAboard(Hull.HELM);
		this.game.getServer().runOnServer(server -> {
			Ship ship = Ship.about(server.overworld()).getLast();
			ship.setSail(2);
			player(server.overworld()).startRiding(ship);
		});
		this.context.waitTicks(110);
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (int side : new int[] {1, -1}) {
			this.context.getInput().lookAt(90 + side * 22, 3);
			this.context.waitTicks(2);
			this.test.shot("evening-" + (side > 0 ? "a" : "b"));
		}
		this.test.command("time set 15500");
		this.context.waitTicks(20);
		this.context.getInput().lookAt(this.shown(ship -> ship.pose().yaw) + 30, 12);
		this.context.waitTicks(2);
		this.test.shot("night");
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		this.sink();
		this.test.command("time set 2000");

		// From on board
		this.test.command("gamemode survival @p");
		this.launch(this.spot(0, 0), reach, plans("oak_planks", "spruce_log", DyeColor.WHITE, true, "Petrel"));
		this.goAboard(new Vec3(0, Hull.DECK, -4.4));
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(2));
		this.context.waitTicks(120);
		this.lookAtPart(new Vec3(0, 2.1, 6));
		this.test.shot("deck-fore");
		this.goAboard(new Vec3(0.8, Hull.DECK, 3.4));
		this.lookAtPart(new Vec3(-0.2, 1.8, -5));
		report("looking aft from %s, server has %s, ship is %s, player %s", this.mine(), this.onServer(level -> Seat.of(player(level)) == null ? null : Seat.of(player(level)).at), this.shown(Entity::position), this.context.computeOnClient(client -> client.player.position()));
		this.test.shot("deck-aft");
		this.takeWheel();
		if (!this.steering()) {
			report("did not get the wheel");
		}
		this.context.getInput().lookAt(this.shown(ship -> ship.pose().yaw) + 0, 5);
		this.context.waitTick();
		this.test.shot("wheel");
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		this.context.getInput().lookAt(this.shown(ship -> ship.pose().yaw) + 25, 14);
		this.context.waitTicks(4);
		this.test.shot("wheel-outside");
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		this.context.getInput().lookAt(this.shown(ship -> ship.pose().yaw) + 30, 10);
		this.context.getInput().holdKey(RIGHT);
		this.context.waitTicks(14);
		this.test.shot("wheel-face");
		this.context.getInput().releaseKey(RIGHT);
		this.context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Her hull behind a wall, and the rest of her above it. Mods that leave out what is hidden must not leave out all of her. */
	void behindWall() {
		this.begin();
		this.test.command("gamemode spectator @p");
		this.launch(this.spot(0, 0), 90, plans("oak_planks", "spruce_log", DyeColor.RED, true, "Petrel"));
		ShipPose pose = this.ship(Ship::pose);
		this.test.command(at("fill %d 60 %d %d 66 %d stone", (int) pose.x - 14, (int) pose.z - 6, (int) pose.x + 14, (int) pose.z - 6));
		this.test.view(pose.x, 63.5, pose.z - 15, pose.x, 69, pose.z);
		this.context.waitTicks(60);
		this.test.shot("behind-wall");
		String leftOut = this.context.computeOnClient(client -> {
			try {
				Class<?> mod = Class.forName("dev.tr7zw.entityculling.access.Cullable");
				return mod.getMethod("isCulled").invoke(Ship.about(client.level).getLast()).toString();
			} catch (ReflectiveOperationException none) {
				return "no such mod";
			}
		});
		report("left out by another mod: %s", leftOut);
	}

	private void from(double dx, double y, double dz, double toX, double toY, double toZ) {
		this.test.view(this.spot(dx, 0).x, y, this.spot(0, dz).z, this.spot(toX, 0).x, toY, this.spot(0, toZ).z);
	}

	private void underSail(String name, float heading, ShipPlans plans, int sail) {
		this.test.command("gamemode survival @p");
		this.launch(this.spot(0, 0), heading, plans);
		this.goAboard(new Vec3(0, Hull.DECK, 2));
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().setSail(sail));
		this.context.waitTicks(100);
		// So that every picture has her in the same place.
		this.test.command("tick freeze");
		this.test.command("gamemode spectator @p");
		String[] sides = {"port", "bow", "starboard", "stern"};
		float[] angles = {80, 25, -70, 160};
		for (int i = 0; i < sides.length; i++) {
			ShipPose pose = this.ship(Ship::pose);
			Vec3 from = pose.toWorld(new Vec3(Math.sin(Math.toRadians(angles[i])) * 9, 4.2, Math.cos(Math.toRadians(angles[i])) * 10.5));
			this.test.view(from.x, from.y, from.z, pose.x, 65.8, pose.z);
			this.test.shot("ship-" + name + "-" + sides[i]);
		}
		this.test.command("tick unfreeze");
		this.sink();
	}
}
