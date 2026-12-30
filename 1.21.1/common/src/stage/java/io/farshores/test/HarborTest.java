package io.farshores.test;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.harbor.Cargo;
import io.farshores.harbor.CargoItem;
import io.farshores.harbor.HarborPiece;
import io.farshores.harbor.Harbormaster;
import io.farshores.harbor.Harbors;
import io.farshores.ship.Deck;
import io.farshores.ship.Hull;
import io.farshores.ship.Ship;
import io.farshores.ship.ShipPlans;
import io.farshores.test.stage.Stage;
import io.farshores.test.stage.StageWorld;
import io.farshores.voyage.Voyages;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import static io.farshores.test.VoyageTest.at;
import static io.farshores.test.VoyageTest.check;
import static io.farshores.test.VoyageTest.player;
import static io.farshores.test.VoyageTest.report;

/** Calls at harbors: what they look like, and whether the work there pays as it says it does. */
final class HarborTest {
	private final VoyageTest test;
	private final Stage context;
	private final StageWorld game;

	HarborTest(VoyageTest test, Stage context, StageWorld game) {
		this.test = test;
		this.context = context;
		this.game = game;
	}

	private static List<Harbors.Harbor> nearest(ServerLevel level, int count) {
		return Harbors.nearest(level, BlockPos.ZERO, Set.of(), count);
	}

	private static HarborPiece piece(ServerLevel level, ChunkPos chunk) {
		Structure harbor = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(FarShores.id("harbor"));
		StructureStart start = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(harbor);
		if (start != null && !start.getPieces().isEmpty()) {
			return (HarborPiece) start.getPieces().getFirst();
		}
		throw new AssertionError("no harbor at " + chunk);
	}

	private HarborPiece harbor(int index) {
		return this.game.getServer().computeOnServer(server -> piece(server.overworld(), nearest(server.overworld(), index + 1).get(index).chunk()));
	}

	// ---- Looks

	private void see(HarborPiece harbor, int[] from, int[] to) {
		BlockPos a = harbor.seen(from[0], from[1], from[2]);
		BlockPos b = harbor.seen(to[0], to[1], to[2]);
		this.test.view(a.getX() + 0.5, a.getY(), a.getZ() + 0.5, b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
	}

	void pictures() {
		HarborPiece harbor = this.harbor(0);
		report("first harbor's pier at %s", harbor.dock());
		this.test.command("gamemode spectator @p");
		int[] middle = {0, 6, -22};
		this.see(harbor, new int[] {26, 9, 22}, new int[] {-3, 7, -16});
		this.test.shot("harbor-day");
		this.see(harbor, new int[] {-3, 2, -1}, new int[] {2, 3, -30});
		this.test.shot("harbor-walk");
		this.see(harbor, new int[] {30, 45, -24}, new int[] {0, 0, -26});
		this.test.shot("harbor-above");
		this.see(harbor, new int[] {-9, 22, -1}, new int[] {-17, 21, -6});
		this.test.shot("harbor-lamp");

		this.test.command("time set 15500");
		this.context.waitTicks(20);
		this.see(harbor, new int[] {34, 4, 34}, new int[] {-8, 14, -10});
		this.sweep(harbor, "harbor-night");
		this.context.waitFor(client -> {
			// The moment the beam comes round to us.
			for (var entity : List.of(client.level.getBlockEntity(harbor.lamp()))) {
				var to = client.player.getEyePosition().subtract(net.minecraft.world.phys.Vec3.atCenterOf(entity.getBlockPos()));
				double turn = Math.toRadians((Math.floorMod(client.level.getGameTime() + Math.floorMod(entity.getBlockPos().hashCode(), 280), 280) + 1) * 360 / 280.0);
				return Math.abs(to.x * Math.cos(turn) - to.z * Math.sin(turn)) / to.horizontalDistance() > 0.9995;
			}
			return false;
		}, 600);
		this.test.shot("harbor-flare");
		this.see(harbor, new int[] {1, 2, -8}, new int[] {-1, 3, -30});
		this.test.shot("harbor-night-walk");

		HarborPiece other = this.harbor(1);
		this.test.command("time set 23300");
		this.see(other, new int[] {-20, 9, 26}, new int[] {2, 7, -18});
		this.test.shot("harbor-second");
		this.test.command("time set 4000");
		this.see(other, new int[] {30, 38, -20}, new int[] {0, 0, -26});
		this.test.shot("harbor-second-above");
	}

	/** Three pictures as the beam goes round, so that one of them catches it well. */
	private void sweep(HarborPiece harbor, String name) {
		for (int i = 0; i < 3; i++) {
			this.test.shot(name + "-" + i);
			this.context.waitTicks(45);
		}
	}

	// ---- Work

	private void stand(BlockPos pos, int spare) {
		this.test.command(at("tp @p %d.5 %d %d.5", pos.getX(), pos.getY(), pos.getZ()));
		this.test.waitForChunks();
		this.context.waitTicks(spare);
	}

	/** Walks in, looks the harbormaster in the eye, and speaks. */
	private void speak() {
		float[] look = this.game.getServer().computeOnServer(server -> {
			var player = player(server.overworld());
			// Villagers and cats like to stand at the counter as well.
			server.overworld().getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(8), mob -> !(mob instanceof Harbormaster)).forEach(Mob::discard);
			var master = server.overworld().getEntitiesOfClass(Harbormaster.class, new AABB(player.blockPosition()).inflate(8)).getFirst();
			var to = master.getEyePosition().subtract(player.getEyePosition());
			return new float[] {(float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) Math.toDegrees(-Math.atan2(to.y, to.horizontalDistance())), (float) to.length()};
		});
		this.context.getInput().lookAt(look[0], look[1]);
		this.context.waitTicks(2);
		this.test.click();
		this.context.waitTicks(4);
	}

	private boolean trading() {
		return this.context.computeOnClient(client -> client.screen instanceof MerchantScreen);
	}

	private void closeScreen() {
		this.context.runOnClient(client -> client.player.closeContainer());
		this.context.waitTicks(3);
	}

	/** Buys the way the screen does: picks a line, then shift-clicks what is on offer. */
	private void buy(int line) {
		this.context.runOnClient(client -> {
			var menu = ((MerchantScreen) client.screen).getMenu();
			menu.setSelectionHint(line);
			menu.tryMoveItems(line);
			client.getConnection().send(new ServerboundSelectTradePacket(line));
			client.gameMode.handleInventoryMouseClick(menu.containerId, 2, 0, ClickType.QUICK_MOVE, client.player);
		});
		this.context.waitTicks(4);
	}

	private int emeralds() {
		return this.test.count(new ItemStack(Items.EMERALD));
	}

	private List<Cargo> carrying() {
		return this.game.getServer().computeOnServer(server -> {
			List<Cargo> crates = new java.util.ArrayList<>();
			for (ItemStack stack : everything(player(server.overworld()))) {
				if (stack.has(ModContent.CARGO_LABEL)) {
					crates.add(stack.get(ModContent.CARGO_LABEL));
				}
			}
			return crates;
		});
	}

	private String overlay() {
		return this.context.computeOnClient(client -> {
			try {
				var field = net.minecraft.client.gui.Gui.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(client.gui) instanceof Component text ? text.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	/** A crate as another harbor would have packed it for this one. */
	private int give(HarborPiece here, CargoItem.Kind kind, double lateness, int count) {
		return this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			Harbors.Harbor to = Harbors.at(level, here.desk());
			Harbors.Harbor from = Harbors.nearest(level, to.dock(), Set.of(to.chunk().toLong()), 1).getFirst();
			int pay = 0;
			for (int i = 0; i < count; i++) {
				ItemStack crate = CargoItem.pack(level, kind, from, to, RandomSource.create(i));
				Cargo cargo = crate.get(ModContent.CARGO_LABEL);
				if (lateness > 0) {
					cargo = new Cargo(cargo.origin(), cargo.destination(), cargo.dock(), cargo.pay(), cargo.freshFor(), level.getGameTime() - (long) (cargo.freshFor() * lateness));
					crate.set(ModContent.CARGO_LABEL, cargo);
				}
				pay += cargo.pay();
				player(level).getInventory().add(crate);
			}
			return pay;
		});
	}

	void cargo() {
		this.test.command("gamemode survival @p");
		this.test.command("effect give @p minecraft:resistance infinite 5 true");
		long start = System.nanoTime();
		HarborPiece first = this.harbor(0);
		report("found the first harbor in %d ms, pier at %s", (System.nanoTime() - start) / 1_000_000, first.dock());
		BlockPos offing = first.seen(0, 0, 24);
		this.stand(offing, 0);
		long[] search = this.game.getServer().computeOnServer(server -> {
			long[] ms = new long[5];
			Harbors.Harbor here = Harbors.at(server.overworld(), first.desk());
			for (int i = 0; i < 5; i++) {
				long from = System.nanoTime();
				Harbors.scout(server.overworld(), here, Math.min(i, 3));
				ms[i] = (System.nanoTime() - from) / 1_000_000;
			}
			return ms;
		});
		report("working out the four nearest harbors, one a second, takes %d, %d, %d and %d ms, and %d ms after that", search[0], search[1], search[2], search[3], search[4]);
		this.test.command(at("tp @p %d.5 %d %d.5", first.dock().getX(), first.dock().getY(), first.dock().getZ()));
		BlockPos ashore = first.counter();
		this.context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-(ashore.getX() - first.dock().getX()), ashore.getZ() - first.dock().getZ())), -5);
		this.context.waitTicks(36);
		check(this.test.hasGoal("harbor"), "stepping onto the pier should count as a landfall");
		this.test.shotWithGui("cargo-landfall");

		// The day's work.
		this.test.command("give @p minecraft:emerald 64");
		this.stand(first.counter(), 5);
		start = System.nanoTime();
		this.speak();
		report("the book opened in %d ms", (System.nanoTime() - start) / 1_000_000);
		check(this.trading(), "speaking to the harbormaster over the counter should open the book");
		int lines = this.context.computeOnClient(client -> ((MerchantScreen) client.screen).getMenu().getOffers().size());
		check(lines == 10, "three crates and seven other lines on the page: " + lines);
		this.test.shotWithGui("cargo-book");
		for (int line = 0; line < 3; line++) {
			this.buy(line);
		}
		this.closeScreen();
		this.speak();
		int deposits = 64 - this.emeralds();
		List<Cargo> crates = this.carrying();
		check(crates.size() == 3 && deposits >= 4 && deposits <= 5, "bought three crates for " + deposits + " emeralds up front: " + crates.size());
		this.buy(0);
		check(this.carrying().size() == 3, "each crate is there to be had once");
		this.buy(3);
		check(this.test.count(new ItemStack(ModContent.HARBOR_CHART)) == 4, "shift-clicking should buy all four harbor charts");
		this.closeScreen();
		for (Cargo cargo : crates) {
			report("a crate for %d blocks away pays %d, fresh for %d s", (int) Math.hypot(cargo.dock().getX() - first.dock().getX(), cargo.dock().getZ() - first.dock().getZ()), cargo.pay(), cargo.freshFor() / 20);
		}
		String labels = this.game.getServer().computeOnServer(server -> {
			StringBuilder all = new StringBuilder();
			for (ItemStack stack : everything(player(server.overworld()))) {
				if (stack.has(ModContent.CARGO_LABEL)) {
					all.append(stack.getHoverName().getString()).append(" / ").append(String.join(" / ", stack.get(DataComponents.LORE).lines().stream().map(Component::getString).toList())).append("; ");
				}
			}
			return all.toString();
		});
		report("the labels read: %s", labels);
		check(!labels.contains("farshores."), "every label should have its words");
		String kept = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			Harbormaster master = level.getEntitiesOfClass(Harbormaster.class, new AABB(first.desk()).inflate(8)).getFirst();
			var out = new net.minecraft.nbt.CompoundTag();
			master.saveWithoutId(out);
			Harbormaster again = ModContent.HARBORMASTER.create(level);
			again.load(out);
			boolean same = again.getOffers().size() == master.getOffers().size();
			for (int i = 0; i < 3 && same; i++) {
				same = ItemStack.isSameItemSameComponents(again.getOffers().get(i).getResult(), master.getOffers().get(i).getResult()) && again.getOffers().get(i).isOutOfStock() && again.getOffers().get(i).getResult().has(ModContent.CARGO_LABEL);
			}
			return same + ", home " + again.getRestrictCenter().equals(master.getRestrictCenter());
		});
		check(kept.equals("true, home true"), "a harbormaster should remember the page after a restart: " + kept);
		boolean closed = this.game.getServer().computeOnServer(server -> {
			// This is how the world writes one down while it is still being made. Looking for other harbors then would freeze it.
			Harbormaster fresh = ModContent.HARBORMASTER.create(server.overworld());
			fresh.setPos(first.desk().getCenter());
			var out = new net.minecraft.nbt.CompoundTag();
			fresh.saveWithoutId(out);
			return !out.contains("Offers") && fresh.getOffers().size() > 7;
		});
		check(closed, "writing a harbormaster down should not open the book");
		this.speak();
		check(this.trading(), "crates for elsewhere should not be taken here");
		this.closeScreen();

		// A new day, a new page.
		this.test.command("time set 27000");
		this.speak();
		boolean fresh = this.context.computeOnClient(client -> ((MerchantScreen) client.screen).getMenu().getOffers().stream().limit(3).noneMatch(offer -> offer.isOutOfStock()));
		check(fresh, "the next morning there should be new crates");
		this.closeScreen();
		this.test.command("time set 2000");

		// Which way to go.
		Cargo cargo = crates.getFirst();
		this.game.getServer().runOnServer(server -> {
			var bag = player(server.overworld()).getInventory();
			for (int slot = 0; slot < bag.getContainerSize(); slot++) {
				if (cargo.equals(bag.getItem(slot).get(ModContent.CARGO_LABEL))) {
					ItemStack crate = bag.removeItemNoUpdate(slot);
					ItemStack held = bag.getItem(bag.selected);
					bag.setItem(bag.selected, crate);
					bag.setItem(slot, held);
					return;
				}
			}
		});
		this.stand(first.dock(), 5);
		float bearing = (float) Math.toDegrees(Math.atan2(-(cargo.dock().getX() - first.dock().getX()), cargo.dock().getZ() - first.dock().getZ()));
		String[] arrows = new String[4];
		for (int i = 0; i < 4; i++) {
			this.context.getInput().lookAt(bearing + i * 90, 10);
			this.context.waitTicks(12);
			arrows[i] = this.overlay();
			if (i == 0) {
				this.test.shotWithGui("cargo-in-hand");
			}
		}
		report("facing the way, then turning right: %s", List.of(arrows));
		check(arrows[0].startsWith("↑") && arrows[1].startsWith("←") && arrows[2].startsWith("↓") && arrows[3].startsWith("→"), "the arrow should turn as the player does");

		// There.
		HarborPiece second = this.game.getServer().computeOnServer(server -> {
			ChunkPos chunk = new ChunkPos(cargo.destination());
			server.overworld().getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS);
			return piece(server.overworld(), chunk);
		});
		check(second.dock().equals(cargo.dock()), "the label should name the right pier");
		this.stand(second.counter(), 5);
		long due = crates.stream().filter(crate -> crate.destination() == cargo.destination()).mapToInt(Cargo::pay).sum();
		int before = this.emeralds();
		this.speak();
		check(!this.trading() && this.emeralds() - before == due, "delivering should pay what the labels say: " + due + ", got " + (this.emeralds() - before));
		check(this.carrying().size() == crates.stream().filter(crate -> crate.destination() != cargo.destination()).count(), "only the crates for this harbor should be taken");
		check(this.test.hasGoal("cargo"), "the first delivery should count as a goal");
		this.context.waitTicks(5);
		this.test.shotWithGui("cargo-delivered");

		this.hold(second);

		// Fresh, and not so fresh.
		this.test.command("clear @p");
		int pay = this.give(second, CargoItem.Kind.FRESH, 0, 1);
		int owed = this.owed(pay);
		this.speak();
		check(this.emeralds() == owed && this.test.hasGoal("fresh_cargo"), "fresh goods in time pay in full: " + pay + ", got " + this.emeralds());
		this.test.command("clear @p");
		pay = this.give(second, CargoItem.Kind.FRESH, 1.5, 1);
		owed = this.owed(pay * 0.75);
		this.speak();
		check(Math.abs(this.emeralds() - owed) <= 1, "half as late again pays three quarters, about " + owed + ", got " + this.emeralds());
		this.test.command("clear @p");
		pay = this.give(second, CargoItem.Kind.FRESH, 5, 1);
		owed = this.owed(pay * 0.5);
		this.speak();
		check(Math.abs(this.emeralds() - owed) <= 1, "very late still pays half, about " + owed + ", got " + this.emeralds());

		// Sealed.
		this.test.command("clear @p");
		pay = this.give(second, CargoItem.Kind.SEALED, 0, 1);
		owed = this.owed(pay);
		this.speak();
		String bag = this.game.getServer().computeOnServer(server -> {
			StringBuilder all = new StringBuilder();
			for (ItemStack stack : everything(player(server.overworld()))) {
				all.append(stack.isEmpty() || stack.is(Items.EMERALD) ? "" : stack + " ");
			}
			return all.toString();
		});
		check(this.emeralds() == owed && !bag.isEmpty() && this.test.hasGoal("sealed_cargo"), "a sealed crate should pay " + owed + " and a gift: " + this.emeralds() + ", " + bag);

		// Known in the harbors.
		this.test.command("clear @p");
		pay = this.give(second, CargoItem.Kind.ORDINARY, 0, 16);
		this.speak();
		check(this.test.hasGoal("captain") && this.emeralds() >= pay, "many deliveries should make a captain: " + this.emeralds() + " for " + pay);
		this.test.command("clear @p");
		pay = this.give(second, CargoItem.Kind.ORDINARY, 0, 1);
		this.speak();
		check(this.emeralds() == (int) Math.ceil(pay * 1.2), "and a captain is paid a fifth more: " + this.emeralds() + " for " + pay);

		this.chart();
		this.dark(second);
	}

	/** What a crate should fetch, given how many this player has landed already. */
	private int owed(double pay) {
		int landed = this.game.getServer().computeOnServer(server -> Voyages.get(server.overworld()).of(player(server.overworld()).getUUID()).deliveries());
		return (int) Math.ceil(pay * (landed >= 40 ? 1.35 : landed >= 15 ? 1.2 : landed >= 5 ? 1.1 : 1));
	}

	/** Monsters come up where no lamp reaches. */
	private void dark(HarborPiece harbor) {
		String corners = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			var box = harbor.getBoundingBox();
			List<String> found = new java.util.ArrayList<>();
			int floor = 0;
			for (BlockPos pos : BlockPos.betweenClosed(box.minX(), 64, box.minZ(), box.maxX(), 96, box.maxZ())) {
				if (net.minecraft.world.level.NaturalSpawner.isValidEmptySpawnBlock(level, pos, level.getBlockState(pos), level.getFluidState(pos), net.minecraft.world.entity.EntityType.ZOMBIE)
					&& level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
					&& level.getBlockState(pos.below()).isValidSpawn(level, pos.below(), net.minecraft.world.entity.EntityType.ZOMBIE)) {
					floor++;
					if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) == 0) {
						found.add(pos.subtract(harbor.dock()).toShortString());
					}
				}
			}
			return found.size() + " of " + floor + " " + found.stream().limit(6).toList();
		});
		check(corners.startsWith("0 of"), "no place in the harbor should be dark enough for monsters: " + corners);
	}

	/** Crates may stay in the chest boat, as long as it is the one you came in and it is moored close by. */
	private void hold(HarborPiece here) {
		this.test.command("clear @p");
		BlockPos berth = here.seen(0, 0, 3);
		this.test.command(at("summon minecraft:chest_boat %d.5 %d %d.5 {Tags:[\"hold\"]}", berth.getX(), berth.getY(), berth.getZ()));
		int pay = this.owed(this.give(here, CargoItem.Kind.ORDINARY, 0, 2));
		this.game.getServer().runOnServer(server -> {
			var bag = player(server.overworld()).getInventory();
			ChestBoat boat = this.boat(server.overworld(), here);
			for (int slot = 0, stowed = 0; slot < bag.getContainerSize(); slot++) {
				if (bag.getItem(slot).has(ModContent.CARGO_LABEL)) {
					boat.setItem(stowed++, bag.removeItemNoUpdate(slot));
				}
			}
		});
		this.speak();
		check(this.trading() && this.emeralds() == 0, "crates in a boat you never sailed are not yours to deliver");
		this.closeScreen();
		this.test.command("ride @p mount @e[tag=hold,limit=1]");
		this.context.waitTicks(15);
		this.test.command("ride @p dismount");
		this.stand(here.counter(), 5);
		this.speak();
		boolean empty = this.game.getServer().computeOnServer(server -> this.boat(server.overworld(), here).isEmpty());
		check(empty && this.emeralds() == pay, "crates in the chest boat you came in should be landed: " + pay + ", got " + this.emeralds());
		this.test.command("kill @e[tag=hold]");
		this.shipload(here);
	}

	/** The same out of a ship's hold. */
	private void shipload(HarborPiece here) {
		this.test.command("clear @p");
		int pay = this.owed(this.give(here, CargoItem.Kind.ORDINARY, 0, 2));
		String moored = this.game.getServer().computeOnServer(server -> {
			ServerLevel level = server.overworld();
			double nearest = 99;
			Ship best = null;
			for (int dx = -30; dx <= 30; dx += 2) {
				for (int dz = -30; dz <= 30; dz += 2) {
					for (float heading : new float[] {0, 90}) {
						double x = here.dock().getX() + dx;
						double z = here.dock().getZ() + dz;
						if (Math.hypot(dx, dz) < nearest && Ship.fits(level, x, 62.89, z, heading)) {
							nearest = Math.hypot(dx, dz);
							best = new Ship(ModContent.SHIP, level);
							best.launch(ShipPlans.PLAIN);
							best.setAfloat(x, 62.89, z, heading, player(level));
						}
					}
				}
			}
			if (best == null) {
				return "nowhere";
			}
			level.addFreshEntity(best);
			var bag = player(level).getInventory();
			for (int slot = 0, stowed = 0; slot < bag.getContainerSize(); slot++) {
				if (bag.getItem(slot).has(ModContent.CARGO_LABEL)) {
					best.setItem(stowed++, bag.removeItemNoUpdate(slot));
				}
			}
			return at("%.0f blocks from the pier's end", nearest);
		});
		report("the nearest a ship can lie: %s", moored);
		this.context.waitTicks(3);
		this.game.getServer().runOnServer(server -> Deck.board(player(server.overworld()), Ship.about(server.overworld()).getLast(), Hull.HELM));
		this.context.waitTicks(30);
		this.stand(here.counter(), 5);
		this.speak();
		boolean empty = this.game.getServer().computeOnServer(server -> Ship.about(server.overworld()).getLast().isEmpty());
		check(empty && this.emeralds() == pay, "crates in the hold of your ship should be landed: " + pay + ", got " + this.emeralds());
		this.game.getServer().runOnServer(server -> Ship.about(server.overworld()).getLast().discard());
		this.context.waitTicks(3);
	}

	private ChestBoat boat(ServerLevel level, HarborPiece here) {
		return level.getEntitiesOfClass(ChestBoat.class, new AABB(here.dock()).inflate(40), boat -> boat.getTags().contains("hold")).getFirst();
	}

	private void chart() {
		this.test.command("clear @p");
		this.test.command("item replace entity @p weapon.mainhand with farshores:harbor_chart");
		this.context.waitTicks(3);
		// Not at the harbormaster this time.
		this.context.getInput().lookAt(0, 60);
		this.context.waitTicks(2);
		this.test.click();
		this.context.waitTicks(30);
		String chart = this.game.getServer().computeOnServer(server -> {
			ItemStack held = player(server.overworld()).getMainHandItem();
			var marks = held.get(DataComponents.MAP_DECORATIONS);
			return held + " marks " + (marks == null ? 0 : marks.decorations().size()) + ": " + held.get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		});
		report("the harbor chart: %s", chart);
		check(chart.contains("marks 4"), "a harbor chart should show four harbors");
		this.test.shotWithGui("cargo-chart");
	}

	private static java.util.List<ItemStack> everything(net.minecraft.world.entity.player.Player player) {
		java.util.List<ItemStack> all = new java.util.ArrayList<>();
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			all.add(player.getInventory().getItem(slot));
		}
		return all;
	}
}
