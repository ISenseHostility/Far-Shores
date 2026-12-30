package io.farshores.test;

import io.farshores.ModContent;
import io.farshores.current.CurrentSeed;
import io.farshores.current.SeaCurrents;
import io.farshores.deep.Lanternjaw;
import io.farshores.deep.TrenchPiece;
import io.farshores.deep.Trenches;
import io.farshores.island.IslandKind;
import io.farshores.island.IslandPiece;
import io.farshores.island.IslandStructure;
import io.farshores.voyage.IslandFinder;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

/** Plays through a voyage in a real world. -Dfarshores.part=sail or =look runs half of it. */
public class VoyageTest implements FabricClientGameTest {
	private static final String PART = System.getProperty("farshores.part", "");
	private ClientGameTestContext context;
	private TestSingleplayerContext game;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		context.runOnClient(client -> {
			client.options.renderDistance().set(PART.equals("look") || PART.equals("harbor") || PART.equals("gale") ? 7 : 5);
			client.options.simulationDistance().set(5);
			client.options.enableVsync().set(false);
		});
		// Keeps software rendering quick. Screenshots are taken at full size regardless.
		context.getInput().resizeWindow(320, 180);
		if (PART.equals("skipper") || PART.equals("mate")) {
			new CrewTest(this, context, PART.equals("skipper")).run();
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("farshores")).create()) {
			this.game = world;
			this.command("gamerule advance_time false");
			this.command("gamerule advance_weather false");
			this.command("gamerule spawn_mobs false");
			this.command("time set 2000");
			this.command("weather clear");
			if (PART.equals("harbor")) {
				new HarborTest(this, context, world).pictures();
				return;
			}
			if (PART.equals("cargo")) {
				new HarborTest(this, context, world).cargo();
				return;
			}
			if (PART.equals("gale")) {
				new StormTest(this, context, world).pictures();
				return;
			}
			if (PART.equals("storm")) {
				new StormTest(this, context, world).mechanics();
				return;
			}
			if (PART.equals("hull")) {
				new ShipTest(this, context, world).pictures();
				return;
			}
			if (PART.startsWith("small")) {
				new ShipTest(this, context, world).fishing();
				return;
			}
			if (PART.equals("calm")) {
				new ShipTest(this, context, world).calm();
				return;
			}
			if (PART.equals("rough")) {
				new ShipTest(this, context, world).rough();
				return;
			}
			if (PART.equals("crew")) {
				new ShipTest(this, context, world).others();
				return;
			}
			if (PART.equals("ship")) {
				new ShipTest(this, context, world).mechanics();
				return;
			}
			if (PART.equals("ships")) {
				this.ships();
				return;
			}
			if (PART.equals("views")) {
				this.views();
				return;
			}
			if (PART.equals("trench")) {
				this.trench();
				return;
			}
			if (PART.equals("jaw")) {
				this.lanternjaw();
				return;
			}
			if (PART.equals("deep")) {
				this.pressure();
				this.tenthStone();
				this.conch();
				this.blackBottle();
				return;
			}
			if (!PART.equals("look")) {
				this.sail();
				this.bell();
				this.bottleAndCompass();
			}
			if (!PART.equals("sail")) {
				this.look();
			}
		}
	}

	// ---- Mechanics

	private record Lane(Vec3 at, float yaw) {
	}

	private void sail() {
		Lane lane = this.game.getServer().computeOnServer(server -> findLane(server.overworld(), true));
		Lane still = this.game.getServer().computeOnServer(server -> findLane(server.overworld(), false));
		double paddled = this.timeBoat("oak_boat", still, true, false, null);
		double carried = this.timeBoat("oak_boat", lane, true, false, null);
		double drifted = this.timeBoat("oak_boat", lane, false, false, null);
		double against = this.timeBoat("oak_boat", new Lane(lane.at, lane.yaw + 180), true, true, null);
		double raft = this.timeBoat("bamboo_chest_raft", lane, true, false, null);
		report("boat speed in blocks/s: still water %.1f, with a current %.1f, just drifting %.1f, against it %.1f, chest raft with it %.1f", paddled, carried, drifted, against, raft);
		check(paddled > 7 && paddled < 8.5, "a boat in still water should be as in vanilla");
		check(carried > paddled * 1.6, "a current should be much faster");
		check(drifted > 4, "a current should carry an idle boat");
		check(against > 2 && against < paddled, "going against a current should be slower but possible");
		check(this.hasGoal("ride_current"), "riding a current should count as a goal");
		this.timeBoat("oak_boat", lane, true, false, "current");
		// By now this player has been at sea for well over a minute.
		int bottles = this.game.getServer().computeOnServer(server -> io.farshores.voyage.Voyages.get(server.overworld()).of(player(server.overworld()).getUUID()).bottles());
		check(bottles == 1, "a first bottle should have drifted by, and only one: " + bottles);
		for (String recipe : new String[] {"driftwood_planks", "driftwood_stairs", "driftwood_slab", "diving_bell", "heart_compass"}) {
			boolean known = this.game.getServer().computeOnServer(server -> server.getRecipeManager().getRecipes().stream().anyMatch(r -> r.id().identifier().equals(Identifier.fromNamespaceAndPath("farshores", recipe))));
			check(known, "recipe " + recipe);
		}
	}

	/** Other mods' vessels, named in the source of this method, should ride currents too. */
	private void ships() {
		Lane lane = this.game.getServer().computeOnServer(server -> findLane(server.overworld(), true));
		Lane still = this.game.getServer().computeOnServer(server -> findLane(server.overworld(), false));
		double before = this.timeBoat("shippy-ships:oak_sailboat", still, true, false, null);
		double after = this.timeBoat("shippy-ships:oak_sailboat", lane, true, false, "sailboat");
		report("sailboat from Shippy Ships in blocks/s: still water %.1f, with a current %.1f", before, after);
		check(after > before + 3, "a modded ship should be carried too");
	}

	/** Blocks per second made good, over the second half of twelve seconds. */
	private double timeBoat(String type, Lane lane, boolean paddle, boolean reversed, String screenshot) {
		this.command("gamemode survival @p");
		this.command(at("tp @p %.1f %.1f %.1f %.1f 12", lane.at.x, lane.at.y + 1, lane.at.z, lane.yaw));
		this.waitForChunks();
		this.command(at("summon " + (type.contains(":") ? type : "minecraft:" + type) + " %.1f %.1f %.1f {Rotation:[%.1ff,0f],Tags:[\"test\"]}", lane.at.x, lane.at.y, lane.at.z, lane.yaw));
		this.command("ride @p mount @e[tag=test,limit=1]");
		this.context.waitTicks(15);
		check(this.context.computeOnClient(client -> client.player.getVehicle() != null), "should be in the boat");
		this.context.getInput().lookAt(lane.yaw, 12);
		if (this.soundConch) {
			this.click();
		}
		if (paddle) {
			this.context.getInput().holdKey((Options options) -> options.keyUp);
		}

		Vec3 from = null;
		double travelled = 0;
		for (int tick = 0; tick < 240; tick++) {
			Vec3 now = this.context.computeOnClient(client -> {
				Entity boat = client.player.getVehicle();
				if (boat == null) {
					return null;
				}
				SeaCurrents.Flow flow = io.farshores.current.CurrentRider.flowAt(client.level, boat.getX(), boat.getY(), boat.getZ());
				if (flow.isPresent()) {
					// Steer along the lane, as a player would.
					double side = 0.25;
					double x = (reversed ? -flow.x() : flow.x()) + flow.inwardX() * side;
					double z = (reversed ? -flow.z() : flow.z()) + flow.inwardZ() * side;
					boat.setYRot((float) Math.toDegrees(Math.atan2(-x, z)));
					client.player.setYRot(boat.getYRot());
				}
				return boat.position();
			});
			if (now == null) {
				check(false, "should still be in the boat");
				break;
			}
			if (tick >= 120 && from != null) {
				travelled += now.subtract(from).horizontalDistance();
			}
			from = now;
			this.context.waitTick();
			if (screenshot != null && tick == 200) {
				this.shot(screenshot);
			}
		}

		if (paddle) {
			this.context.getInput().releaseKey((Options options) -> options.keyUp);
		}
		this.command("ride @p dismount");
		this.command("kill @e[tag=test]");
		return travelled / 6;
	}

	private static Lane findLane(ServerLevel level, boolean wanted) {
		long seed = CurrentSeed.of(level).getAsLong();
		int y = level.getSeaLevel() - 1;
		for (int radius = 300; radius < 6000; radius += 24) {
			for (int step = 0; step < radius / 8; step++) {
				double angle = step * Math.PI * 2 / (radius / 8);
				double x = Math.cos(angle) * radius;
				double z = Math.sin(angle) * radius;
				SeaCurrents.Flow flow = SeaCurrents.at(seed, x, z);
				if (wanted != flow.strength() > 0.95 || !wanted && flow.isPresent() || !openSea(level, x, z)) {
					continue;
				}

				double px = x;
				double pz = z;
				boolean good = true;
				for (int i = 0; i < 260 && good; i++) {
					SeaCurrents.Flow here = SeaCurrents.at(seed, px, pz);
					good = wanted ? here.strength() > 0.6 : !here.isPresent();
					px += wanted ? here.x() : 0;
					pz += wanted ? here.z() : 1;
					good &= i % 20 != 0 || openSea(level, px, pz);
				}
				if (good) {
					return new Lane(new Vec3(x, y + 0.6, z), wanted ? (float) Math.toDegrees(Math.atan2(-flow.x(), flow.z())) : 0);
				}
			}
		}
		throw new AssertionError("no lane found");
	}

	private static boolean openSea(ServerLevel level, double x, double z) {
		return level.getUncachedBiome((int) x, 62, (int) z).is(BiomeTags.IS_DEEP_OCEAN);
	}

	private void bell() {
		Vec3 spot = this.game.getServer().computeOnServer(server -> findLane(server.overworld(), false).at);
		int x = (int) Math.floor(spot.x);
		int z = (int) Math.floor(spot.z);
		this.command(at("tp @p %d 66 %d 0 90", x, z));
		this.command("effect give @p minecraft:levitation 1 255 true");
		this.waitForChunks();
		this.command("effect clear @p");
		this.command(at("summon minecraft:oak_boat %d 63 %d {Tags:[\"test\"]}", x, z));
		this.command("ride @p mount @e[tag=test,limit=1]");
		this.command("item replace entity @p weapon.mainhand with farshores:diving_bell");
		this.context.waitTicks(20);
		// Over the side, looking at the water a little way off.
		this.context.getInput().lookAt(0, 40);
		this.context.waitTicks(3);
		this.click();
		this.context.waitTicks(10);
		BlockPos bell = this.game.getServer().computeOnServer(server -> {
			for (BlockPos pos : BlockPos.betweenClosed(x - 6, 20, z - 6, x + 6, 64, z + 6)) {
				if (server.overworld().getBlockState(pos).is(ModContent.DIVING_BELL)) {
					return pos.immutable();
				}
			}
			return null;
		});
		check(bell != null, "using the bell from a boat should lower it");
		report("bell hangs %d blocks down", 62 - bell.getY());
		this.shot("bell-from-boat");
		this.command("ride @p dismount");
		this.command("kill @e[tag=test]");
		this.command(at("tp @p %.1f %d %.1f 0 0", bell.getX() + 0.5, bell.getY() - 2, bell.getZ() + 0.5));
		this.game.getServer().runOnServer(server -> player(server.overworld()).setAirSupply(40));
		this.context.waitTicks(30);
		int air = this.game.getServer().computeOnServer(server -> player(server.overworld()).getAirSupply());
		report("air after 1.5 s under the bell, from 40: %d", air);
		check(air > 200, "the bell should refill air");
		check(this.hasGoal("diving_bell"), "breathing from the bell should count as a goal");
		this.command("gamemode spectator @p");
		this.command(at("tp @p %.1f %.1f %.1f 135 -5", bell.getX() + 4.5, bell.getY() - 2.0, bell.getZ() + 4.5));
		this.context.waitTicks(20);
		this.game.getConnection().waitForChunksRender(false, 4000);
		this.shot("bell-under-water");

		// Hauled back up by hand, it should come back whole and leave no rope behind.
		this.command("gamemode survival @p");
		this.command("clear @p");
		this.command(at("tp @p %.1f %d %.1f 0 -80", bell.getX() + 0.5, bell.getY() - 2, bell.getZ() + 0.5));
		this.context.waitTicks(5);
		this.click();
		this.context.waitTicks(10);
		int left = this.game.getServer().computeOnServer(server -> {
			int blocks = 0;
			for (BlockPos pos : BlockPos.betweenClosed(bell.getX(), bell.getY(), bell.getZ(), bell.getX(), 70, bell.getZ())) {
				blocks += server.overworld().getFluidState(pos).isEmpty() && pos.getY() < 63 || server.overworld().getBlockState(pos).is(ModContent.BELL_ROPE) || server.overworld().getBlockState(pos).is(ModContent.DIVING_BELL) ? 1 : 0;
			}
			return blocks;
		});
		check(left == 0, "hauling up should leave only water, but found " + left);
		check(this.count(new ItemStack(ModContent.DIVING_BELL_ITEM)) == 1, "hauling up should return the bell");
	}

	private void bottleAndCompass() {
		this.command("clear @p");
		this.command("item replace entity @p weapon.mainhand with farshores:message_in_a_bottle 3");
		this.context.waitTicks(3);
		long start = System.nanoTime();
		for (int i = 0; i < 3; i++) {
			this.click();
			this.context.waitTicks(6);
		}
		report("opened three bottles in %d ms", (System.nanoTime() - start) / 1_000_000);
		Set<String> names = new HashSet<>();
		int[] harbors = {0};
		this.game.getServer().runOnServer(server -> {
			for (ItemStack stack : player(server.overworld()).getInventory()) {
				if (stack.is(Items.FILLED_MAP)) {
					var mark = stack.get(DataComponents.MAP_DECORATIONS).decorations().values().iterator().next();
					harbors[0] += mark.type().is(ModContent.HARBOR_MARK.unwrapKey().orElseThrow()) ? 1 : 0;
					names.add(stack.getHoverName().getString() + " x" + stack.getCount() + at(" (%.0f, %.0f)", mark.x(), mark.z()));
				}
			}
		});
		report("charts: %s", names);
		check(names.size() == 3, "three bottles should lead to three different places");
		check(harbors[0] == 1, "one of them, the second, should lead to a harbor: " + harbors[0]);
		check(this.count(new ItemStack(Items.GLASS_BOTTLE)) == 3, "empty bottles should come back");
		check(this.hasGoal("root"), "opening a bottle should start the goals");

		this.command("item replace entity @p weapon.mainhand with farshores:heart_compass");
		this.context.waitTicks(3);
		this.click();
		this.context.waitTicks(5);
		boolean points = this.game.getServer().computeOnServer(server -> player(server.overworld()).getMainHandItem().has(DataComponents.LODESTONE_TRACKER));
		check(points, "the compass should settle on an island");
	}

	// ---- Looks

	private void look() {
		for (IslandKind kind : IslandKind.values()) {
			String name = kind.getSerializedName();
			IslandPiece island = this.game.getServer().computeOnServer(server -> find(server.overworld(), kind));
			BlockPos center = island.center();
			this.command("gamemode survival @p");
			this.command(at("tp @p %d 74 %d", center.getX() + 4, center.getZ() + 4));
			this.waitForChunks();
			this.context.waitTicks(60);
			check(this.hasGoal(name), "stepping ashore should be noticed on " + name);
			this.view(center.getX() + 6, 68, center.getZ() + 7, center.getX(), 66.5, center.getZ() - 1);
			this.shot(name + "-ashore");
			this.command("gamemode spectator @p");
			this.view(center.getX() + 30, 78, center.getZ() + 34, center.getX(), 66, center.getZ());
			this.shot(name + "-day");
			this.view(center.getX() + 66, 65.5, center.getZ() + 50, center.getX(), 68, center.getZ());
			this.context.waitTicks(120);
			this.shot(name + "-from-the-water");
			this.command("time set 16500");
			this.context.waitTicks(200);
			this.view(center.getX() + 14, 71, center.getZ() + 17, center.getX(), 66, center.getZ());
			this.shot(name + "-night");
			this.command("time set 2000");
			BlockPos cache = island.cache();
			this.view(cache.getX() + 7, cache.getY() + 6, cache.getZ() + 8, cache.getX(), cache.getY() + 1, cache.getZ());
			this.shot(name + "-cache");
			boolean chest = this.game.getServer().computeOnServer(server -> server.overworld().getBlockState(cache.above()).is(net.minecraft.world.level.block.Blocks.CHEST));
			check(chest, "the cache should hold a chest at " + cache);
			this.readLogbook(center, cache);
			boolean onward = this.game.getServer().computeOnServer(server -> {
				var container = (net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity) server.overworld().getBlockEntity(cache.above());
				container.unpackLootTable(player(server.overworld()));
				report("cache holds %s", java.util.stream.IntStream.range(0, container.getContainerSize()).mapToObj(container::getItem).filter(item -> !item.isEmpty()).toList());
				return container.countItem(ModContent.MESSAGE_BOTTLE) == 1;
			});
			check(onward, "every cache should hold a bottle leading onward");
			check(this.hasGoal("sunken_cache"), "opening a cache should count as a goal");
			report("%s at %s, cache %d blocks down and %d out", name, center.toShortString(), center.getY() - cache.getY(), (int) Math.hypot(cache.getX() - center.getX(), cache.getZ() - center.getZ()));
		}
	}

	private void readLogbook(BlockPos center, BlockPos cache) {
		this.game.getServer().runOnServer(server -> {
			for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, 0, -6), center.offset(6, 12, 6))) {
				if (server.overworld().getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
					var pages = lectern.getBook().get(DataComponents.WRITTEN_BOOK_CONTENT).pages();
					String last = pages.getLast().raw().getString();
					report("logbook says: %s", last.replace("\n", " "));
					int paces = Integer.parseInt(last.replaceAll("(?s)\\D*(\\d+) paces.*", "$1"));
					String[] winds = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};
					int wind = java.util.stream.IntStream.range(0, 8).boxed().filter(i -> last.matches("(?s).*the " + winds[i] + "\\b(?!-).*")).findFirst().orElseThrow();
					double x = pos.getX() + Math.cos(wind * Math.PI / 4) * paces;
					double z = pos.getZ() + Math.sin(wind * Math.PI / 4) * paces;
					double off = Math.hypot(x - cache.getX(), z - cache.getZ());
					check(off < 18, "following the logbook ends " + Math.round(off) + " blocks from the cache");
					return;
				}
			}
			check(false, "there should be a logbook");
		});
	}

	/** Pictures only, for the read-me. */
	private void views() {
		for (IslandKind kind : IslandKind.values()) {
			String name = kind.getSerializedName();
			BlockPos center = this.game.getServer().computeOnServer(server -> find(server.overworld(), kind)).center();
			this.command("gamemode spectator @p");
			this.view(center.getX() + 30, 78, center.getZ() + 34, center.getX(), 66, center.getZ());
			this.context.waitTicks(80);
			this.shot(name + "-day");
			this.view(center.getX() + 8, 68.5, center.getZ() + 10, center.getX(), 66.5, center.getZ() - 1);
			this.shot(name + "-ashore");
			this.command("time set 16500");
			this.context.waitTicks(200);
			this.view(center.getX() + 24, 70, center.getZ() + 28, center.getX(), 69, center.getZ());
			this.shot(name + "-night");
			this.command("time set 2000");
		}
	}

	// ---- The deep

	private static TrenchPiece findTrench(ServerLevel level) {
		IslandFinder.Island trench = IslandFinder.nearest(level, BlockPos.ZERO, Set.of(), 12, Trenches.SET, Double.MAX_VALUE);
		StructureStart start = level.structureManager().getStartForStructure(trench.structure(), level.getChunk(trench.chunk().x(), trench.chunk().z(), ChunkStatus.STRUCTURE_STARTS));
		return (TrenchPiece) start.getPieces().getFirst();
	}

	/** Pictures of the trench and what is in it. */
	private void trench() {
		TrenchPiece trench = this.game.getServer().computeOnServer(server -> findTrench(server.overworld()));
		BlockPos stone = trench.center();
		BlockPos vent = trench.vent(true);
		BlockPos bell = trench.bell(true);
		report("trench at %s, vent %s, bell %s", stone.toShortString(), vent.toShortString(), bell.toShortString());
		this.command("gamemode spectator @p");
		this.command("gamemode creative @p");
		this.command(at("summon minecraft:oak_boat %d 63 %d {Tags:[\"test\"]}", vent.getX() + 45, vent.getZ() + 20));
		this.view(vent.getX() + 45, 64, vent.getZ() + 20, vent.getX(), 70, vent.getZ());
		this.command("ride @p mount @e[tag=test,limit=1]");
		this.context.waitTicks(380);
		this.context.getInput().lookAt((float) Math.toDegrees(Math.atan2(45, -20)), -4);
		this.context.waitTicks(10);
		this.game.getConnection().waitForChunksRender(false, 4000);
		this.shot("deep-steam-from-a-boat");
		this.command("ride @p dismount");
		this.command("kill @e[tag=test]");
		this.command("gamemode spectator @p");
		int ax = (vent.getX() * 2 + bell.getX()) / 3;
		int az = (vent.getZ() * 2 + bell.getZ()) / 3;
		this.view(ax, vent.getY() + 4, az, vent.getX() + 1, vent.getY() + 4, vent.getZ() + 1);
		this.context.waitTicks(60);
		this.shot("deep-vent");
		this.view(stone.getX() + 9, stone.getY() + 8, stone.getZ() + 12, stone.getX(), stone.getY() + 6, stone.getZ());
		this.context.waitTicks(40);
		this.shot("deep-tenth-stone");
		this.view(bell.getX() + 7, bell.getY() - 1, bell.getZ() + 6, bell.getX(), bell.getY() - 1, bell.getZ());
		this.context.waitTicks(20);
		this.shot("deep-lost-bell");
		BlockPos jaw = stone.offset(0, 9, 9);
		this.command(at("summon farshores:lanternjaw %d %d %d {NoAI:1b,Rotation:[-60f,0f],Tags:[\"test\"]}", jaw.getX(), jaw.getY(), jaw.getZ()));
		this.view(jaw.getX() + 13, jaw.getY() + 1, jaw.getZ() + 5, jaw.getX(), jaw.getY() + 1.5, jaw.getZ());
		this.context.waitTicks(40);
		this.shot("deep-lure-far");
		this.view(jaw.getX() + 4.2, jaw.getY() - 0.9, jaw.getZ() + 1.2, jaw.getX(), jaw.getY() - 0.8, jaw.getZ());
		this.shot("deep-lure-near");
		this.mood(Lanternjaw.Mood.STRIKING);
		this.shot("deep-strike");
		this.command("effect give @p minecraft:night_vision 60 0 true");
		this.mood(Lanternjaw.Mood.LURKING);
		this.shot("deep-lanternjaw-lit-up");
		this.command("kill @e[tag=test]");
		this.view(stone.getX(), stone.getY() + 40, stone.getZ() + 30, stone.getX(), stone.getY(), stone.getZ());
		this.shot("deep-trench-night-vision");
		this.command("effect clear @p");
		this.command("item replace entity @p armor.head with farshores:divers_helmet");
		this.command(at("setblock %d %d %d farshores:cold_lantern[waterlogged=true]", stone.getX(), stone.getY() + 1, stone.getZ() + 6));
		this.command("gamemode creative @p");
		this.view(stone.getX() + 2, stone.getY() + 1, stone.getZ() + 5, stone.getX() + 6, stone.getY() + 2, stone.getZ() + 7);
		this.context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		this.context.waitTicks(10);
		this.shot("deep-helmet");
	}

	private void mood(Lanternjaw.Mood mood) {
		this.game.getServer().runOnServer(server -> server.overworld().getEntities(ModContent.LANTERNJAW, Entity::isAlive).forEach(jaw -> jaw.pose(mood)));
		this.context.waitTicks(14);
	}

	private int airAfter(int ticks) {
		this.command("effect give @p minecraft:instant_health 1 5 true");
		this.game.getServer().runOnServer(server -> player(server.overworld()).setAirSupply(300));
		this.context.waitTicks(ticks);
		return this.game.getServer().computeOnServer(server -> player(server.overworld()).getAirSupply());
	}

	private void pressure() {
		TrenchPiece trench = this.game.getServer().computeOnServer(server -> findTrench(server.overworld()));
		BlockPos stone = trench.center();
		BlockPos bell = trench.bell(true);
		BlockPos vent = trench.vent(true);
		this.command("gamemode survival @p");
		this.command("attribute @p minecraft:gravity base set 0");
		// The same swim just above the dark and just inside it.
		this.command(at("tp @p %d %d %d 0 0", stone.getX() + 5, 63 - Trenches.DARK + 12, stone.getZ() + 5));
		this.waitForChunks();
		this.command(at("tp @p %d %d %d 0 0", stone.getX() + 5, 63 - Trenches.DARK + 12, stone.getZ() + 5));
		int above = this.airAfter(80);
		boolean early = this.hasGoal("the_dark");
		this.command(at("tp @p %d %d %d 0 0", stone.getX() + 5, stone.getY() + 6, stone.getZ() + 5));
		this.context.waitTicks(12);
		this.shotWithGui("deep-pressure-message");
		int inside = this.airAfter(80);
		this.command("item replace entity @p armor.head with farshores:divers_helmet");
		int helmet = this.airAfter(80);
		this.command("item replace entity @p armor.head with minecraft:air");
		report("air after 4 s from 300: above the dark %d, in the dark %d, in the dark with a helmet %d", above, inside, helmet);
		check(above > 200, "ordinary depth should use ordinary air");
		check(inside < 90 && inside > 30, "the dark should use about three times as much");
		check(helmet > above, "a helmet should stop the pressure and stretch the breath");
		check(!early, "the dark should not count from above it");
		check(this.hasGoal("the_dark"), "the dark should count as a goal, once inside it");
		boolean bellStands = this.game.getServer().computeOnServer(server -> server.overworld().getBlockState(bell).is(ModContent.DIVING_BELL));
		check(bellStands, "a lost bell should hang at " + bell);
		this.command(at("tp @p %.1f %d %.1f 0 0", bell.getX() + 0.5, bell.getY() - 2, bell.getZ() + 0.5));
		this.context.waitTicks(20);
		this.game.getServer().runOnServer(server -> player(server.overworld()).setAirSupply(40));
		this.context.waitTicks(40);
		int refilled = this.game.getServer().computeOnServer(server -> player(server.overworld()).getAirSupply());
		check(refilled > 200, "a lost bell should still hold air: " + refilled);

		this.command("attribute @p minecraft:gravity base reset");
		this.command("effect give @p minecraft:instant_health 1 5 true");
		this.command(at("tp @p %d %d %d 0 -80", vent.getX() + 1, vent.getY() + 2, vent.getZ() + 1));
		int ticks = 0;
		while (ticks < 600 && this.context.computeOnClient(client -> client.player.getY() < 61)) {
			this.context.waitTicks(2);
			ticks += 2;
		}
		float health = this.game.getServer().computeOnServer(server -> player(server.overworld()).getHealth());
		report("the vent lifts a diver from %d to the surface in %.1f s, health %.0f", vent.getY() + 2, ticks / 20.0, health);
		check(ticks < 600 && health > 18, "a vent should be a way home");
	}

	private Lanternjaw.Mood moodNow() {
		return this.game.getServer().computeOnServer(server -> server.overworld().getEntities(ModContent.LANTERNJAW, Entity::isAlive).stream().findFirst().map(Lanternjaw::mood).orElse(null));
	}

	/** Puts a diver in front of a lanternjaw, and says what became of them. */
	private String meet(BlockPos where, boolean dodge) {
		this.command("kill @e[type=farshores:lanternjaw]");
		this.context.waitTicks(25);
		this.command("effect give @p minecraft:instant_health 1 5 true");
		this.command("effect give @p minecraft:water_breathing 60 0 true");
		this.command(at("tp @p %d %d %d 180 0", where.getX(), where.getY(), where.getZ()));
		this.command(at("summon farshores:lanternjaw %d %d %d", where.getX(), where.getY(), where.getZ() - 6));
		StringBuilder story = new StringBuilder();
		Lanternjaw.Mood last = null;
		for (int tick = 0; tick < 170; tick++) {
			Lanternjaw.Mood mood = this.moodNow();
			if (mood != last) {
				story.append(mood).append('@').append(tick).append(' ');
				if (mood == Lanternjaw.Mood.STRIKING && dodge) {
					// About what a swimmer covers in the time the light is out.
					this.command(at("tp @p %d %d %d 180 0", where.getX() + 4, where.getY(), where.getZ()));
				}
				last = mood;
			}
			this.context.waitTick();
		}
		float health = this.game.getServer().computeOnServer(server -> player(server.overworld()).getHealth());
		return story + (health < 19.5 ? "BITTEN " + health : "UNHURT");
	}

	private void lanternjaw() {
		TrenchPiece trench = this.game.getServer().computeOnServer(server -> findTrench(server.overworld()));
		BlockPos open = trench.center().offset(5, 9, 6);
		this.command("gamemode survival @p");
		this.command(at("tp @p %d %d %d 180 0", open.getX(), open.getY(), open.getZ()));
		this.waitForChunks();
		this.command("attribute @p minecraft:gravity base set 0");
		String still = this.meet(open, false);
		String dodged = this.meet(open, true);
		BlockPos bell = trench.bell(true);
		String atBell = this.meet(bell.below(2), false);
		this.command(at("setblock %d %d %d farshores:cold_lantern[waterlogged=true]", open.getX() + 1, open.getY() - 1, open.getZ()));
		String withLantern = this.meet(open, false);
		this.command(at("setblock %d %d %d minecraft:water", open.getX() + 1, open.getY() - 1, open.getZ()));
		report("standing still: %s", still);
		report("moving aside:   %s", dodged);
		report("under a bell:   %s", atBell);
		report("by a lantern:   %s", withLantern);
		check(still.contains("BITTEN") && still.contains("POISED"), "standing still should get you bitten, after a warning");
		check(dodged.contains("STRIKING") && dodged.endsWith("UNHURT"), "moving aside should save you");
		check(!atBell.contains("STRIKING") && atBell.endsWith("UNHURT"), "a bell should be safe");
		check(!withLantern.contains("STRIKING") && withLantern.endsWith("UNHURT"), "a cold lantern should be safe");

		this.command("give @p minecraft:iron_sword");
		this.game.getServer().runOnServer(server -> server.overworld().getEntities(ModContent.LANTERNJAW, Entity::isAlive).forEach(jaw -> jaw.hurtServer(server.overworld(), server.overworld().damageSources().playerAttack(player(server.overworld())), 100)));
		this.context.waitTicks(10);
		check(this.hasGoal("lanternjaw"), "killing one should count as a goal");
		int lures = this.game.getServer().computeOnServer(server -> server.overworld().getEntities(net.minecraft.world.entity.EntityTypes.ITEM, e -> e.getItem().is(ModContent.COLD_LURE)).size() + player(server.overworld()).getInventory().countItem(ModContent.COLD_LURE));
		check(lures == 1, "and drop its lure");

		// Left to itself, a trench should fill up with a few, all of them low down.
		this.command("kill @e[type=farshores:lanternjaw]");
		this.command("gamemode creative @p");
		this.command(at("tp @p %d 40 %d 0 0", open.getX(), open.getZ()));
		this.command("gamerule spawn_mobs true");
		for (int i = 0; i < 6; i++) {
			this.context.waitTicks(200);
			report("after %d s: %s", (i + 1) * 10, this.game.getServer().computeOnServer(server -> server.overworld().getEntities(ModContent.LANTERNJAW, Entity::isAlive).stream().map(e -> e.blockPosition().toShortString()).toList()));
		}
		this.command("gamerule spawn_mobs false");
		int[] found = this.game.getServer().computeOnServer(server -> {
			var all = server.overworld().getEntities(ModContent.LANTERNJAW, Entity::isAlive);
			return new int[] {all.size(), (int) all.stream().filter(e -> Trenches.at(server.overworld(), e.blockPosition()) == null).count()};
		});
		check(found[0] >= 2 && found[0] <= 12, "a trench should hold a few lanternjaws: " + found[0]);
		check(found[1] == 0, "none should be outside the trench: " + found[1]);
		this.command("kill @e[type=farshores:lanternjaw]");
		this.command("attribute @p minecraft:gravity base reset");
	}

	private void tenthStone() {
		BlockPos chest = this.game.getServer().computeOnServer(server -> findTrench(server.overworld())).center().offset(0, 1, 3);
		int plants = this.game.getServer().computeOnServer(server -> {
			int green = 0;
			for (BlockPos pos : BlockPos.betweenClosed(chest.offset(-45, -4, -45), chest.offset(45, 24, 45))) {
				var state = server.overworld().getBlockState(pos);
				green += (state.is(net.minecraft.world.level.block.Blocks.SEAGRASS) || state.is(net.minecraft.world.level.block.Blocks.TALL_SEAGRASS) || state.is(net.minecraft.world.level.block.Blocks.KELP_PLANT)) && Trenches.at(server.overworld(), pos) != null ? 1 : 0;
			}
			return green;
		});
		check(plants == 0, "nothing green should grow on the trench floor: " + plants);
		String holds = this.game.getServer().computeOnServer(server -> {
			if (!(server.overworld().getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity container)) {
				return "no chest";
			}
			container.unpackLootTable(player(server.overworld()));
			return java.util.stream.IntStream.range(0, container.getContainerSize()).mapToObj(container::getItem).filter(item -> !item.isEmpty()).toList().toString();
		});
		report("the Tenth Stone's chest holds %s", holds);
		check(holds.contains("farshores:conch") && holds.contains("written_book"), "it should hold the conch and the last pages");
		check(this.hasGoal("tenth_stone"), "opening it should count as a goal");
	}

	private void conch() {
		Lane still = this.game.getServer().computeOnServer(server -> findLane(server.overworld(), false));
		double before = this.timeBoat("oak_boat", still, true, false, null);
		this.command("item replace entity @p weapon.mainhand with farshores:conch");
		this.soundConch = true;
		double after = this.timeBoat("oak_boat", still, true, false, "deep-following-sea");
		this.soundConch = false;
		report("boat speed in blocks/s: paddling %.1f, after sounding the conch %.1f", before, after);
		check(after > before * 1.6 && after < 17, "a following sea should be as good as a current");
		check(this.hasGoal("conch"), "sounding the conch should count as a goal");
	}

	private void blackBottle() {
		this.command("clear @p");
		this.command("item replace entity @p weapon.mainhand with farshores:black_bottle");
		this.context.waitTicks(3);
		this.click();
		this.context.waitTicks(10);
		String chart = this.game.getServer().computeOnServer(server -> {
			ItemStack held = player(server.overworld()).getMainHandItem();
			if (!held.is(Items.FILLED_MAP)) {
				return "no chart but " + held;
			}
			var mark = held.get(DataComponents.MAP_DECORATIONS).decorations().values().iterator().next();
			return held.getHoverName().getString() + at(" %.0f %.0f ", mark.x(), mark.z()) + mark.type().getRegisteredName();
		});
		report("the black bottle held: %s", chart);
		check(chart.contains("farshores:trench"), "a black bottle should lead to a trench");
		this.context.getInput().lookAt(0, 60);
		this.context.waitTicks(30);
		this.shotWithGui("deep-chart-in-hand");
		for (String recipe : new String[] {"sea_glass", "divers_helmet", "cold_lantern"}) {
			boolean known = this.game.getServer().computeOnServer(server -> server.getRecipeManager().getRecipes().stream().anyMatch(q -> q.id().identifier().equals(Identifier.fromNamespaceAndPath("farshores", recipe))));
			check(known, "recipe " + recipe);
		}
		this.command("item replace entity @p weapon.mainhand with farshores:heart_compass");
		this.context.waitTicks(3);
		this.click();
		String[] deep = {"black_bottle", "divers_helmet", "cold_lure", "cold_lantern", "conch", "lanternjaw_spawn_egg", "message_in_a_bottle"};
		for (int i = 0; i < deep.length; i++) {
			this.command("item replace entity @p hotbar." + (i + 1) + " with farshores:" + deep[i]);
		}
		this.context.waitTicks(30);
		this.shotWithGui("deep-compass-in-hand");
	}

	private boolean soundConch;

	void shotWithGui(String name) {
		report("shot %s", name);
		this.context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}

	private static IslandPiece find(ServerLevel level, IslandKind kind) {
		Set<Long> skip = new HashSet<>();
		for (int tries = 0; tries < 40; tries++) {
			IslandFinder.Island island = IslandFinder.nearest(level, BlockPos.ZERO, skip, 12);
			if (island == null) {
				break;
			}
			skip.add(island.chunk().pack());
			StructureStart start = level.structureManager().getStartForStructure(island.structure(), level.getChunk(island.chunk().x(), island.chunk().z(), ChunkStatus.STRUCTURE_STARTS));
			for (var piece : start.getPieces()) {
				if (piece instanceof IslandPiece found && found.kind() == kind) {
					return found;
				}
			}
		}
		throw new AssertionError("no " + kind + " found");
	}

	void view(double x, double y, double z, double atX, double atY, double atZ) {
		double dx = atX - x;
		double dz = atZ - z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) Math.toDegrees(-Math.atan2(atY - y, Math.hypot(dx, dz)));
		this.command(at("tp @p %.1f %.1f %.1f", x, y, z));
		this.waitForChunks();
		this.context.getInput().lookAt(yaw, pitch);
		this.context.waitTicks(5);
		this.game.getConnection().waitForChunksRender(false, 4000);
	}

	// ---- Helpers

	void shot(String name) {
		report("shot %s", name);
		this.context.getInput().pressKey((Options options) -> options.keyToggleGui);
		this.context.waitTick();
		this.context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
		this.context.getInput().pressKey((Options options) -> options.keyToggleGui);
	}

	void click() {
		this.context.getInput().holdKeyFor((Options options) -> options.keyUse, 1);
		this.context.waitTick();
	}

	/** Waits facing the sky, which costs software rendering next to nothing. */
	void waitForChunks() {
		this.context.getInput().lookAt(0, -90);
		this.context.waitTicks(3);
		this.context.waitFor(client -> {
			int distance = client.options.getEffectiveRenderDistance();
			int chunkX = client.player.chunkPosition().x();
			int chunkZ = client.player.chunkPosition().z();
			for (int x = -distance; x <= distance; x++) {
				for (int z = -distance; z <= distance; z++) {
					// The game rounds off the corners of the view.
					if (x * x + z * z < distance * distance && !client.level.getChunkSource().hasChunk(chunkX + x, chunkZ + z)) {
						return false;
					}
				}
			}
			return true;
		}, 4000);
	}

	void command(String command) {
		this.game.getServer().runCommand(command);
		this.context.waitTick();
	}

	static String at(String format, Object... args) {
		return String.format(Locale.ROOT, format, args);
	}

	static ServerPlayer player(ServerLevel level) {
		return level.getServer().getPlayerList().getPlayers().getFirst();
	}

	int count(ItemStack like) {
		return this.game.getServer().computeOnServer(server -> player(server.overworld()).getInventory().countItem(like.getItem()));
	}

	boolean hasGoal(String name) {
		return this.game.getServer().computeOnServer(server -> {
			AdvancementHolder goal = server.getAdvancements().get(Identifier.fromNamespaceAndPath("farshores", "voyage/" + name));
			return goal != null && player(server.overworld()).getAdvancements().getOrStartProgress(goal).isDone();
		});
	}

	static void report(String format, Object... args) {
		System.out.println("[voyage] " + String.format(Locale.ROOT, format, args));
	}

	/** Reports and carries on, so one run shows every problem. */
	static void check(boolean ok, String what) {
		System.out.println("[voyage] " + (ok ? "ok    " : "WRONG ") + what);
	}
}
