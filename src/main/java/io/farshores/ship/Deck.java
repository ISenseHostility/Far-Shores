package io.farshores.ship;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Keeps people on the deck while the ship moves under them. Each player's own game decides where on the ship
 * they stand, and says so; the server and everyone else work out from that where in the world they are. So
 * nobody trails behind, however slow the connection.
 */
public final class Deck {
	/** Seconds without a word before the server lets go of a player. */
	private static final int LOST = 20 * 5;
	/** So that resting on the deck counts as being above it. */
	private static final double SKIN = 1.0E-4;

	private Deck() {
	}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(DeckStep.TYPE, DeckStep.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DeckStep.TYPE, DeckStep.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DeckStep.TYPE, (step, context) -> heard(context.player(), step));
		// Someone who leaves the game on board finds themselves on board again when they come back.
		ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> {
			ServerPlayer player = listener.getPlayer();
			Seat seat = Seat.of(player);
			if (seat != null) {
				seat.ship.keepPlaceFor(player, seat.at);
			} else if (player.getVehicle() instanceof Ship ship) {
				ship.keepPlaceFor(player, Hull.HELM);
			}
		});
	}

	// ---- Walking

	/** The deck under someone, as something to stand on: flat, and level with the planks where they are. */
	public static List<VoxelShape> underfoot(Entity who, List<VoxelShape> others) {
		List<VoxelShape> shapes = others;
		for (Ship ship : Ship.about(who.level())) {
			if (!ship.isDecked() || who == ship || ship.distanceToSqr(who) > 100) {
				continue;
			}

			ShipPose pose = ship.footing();
			Vec3 at = pose.toLocal(who.position());
			double floor = Hull.floor(at.x, at.z);
			if (Double.isNaN(floor)) {
				continue;
			}
			double top = pose.toWorld(new Vec3(at.x, floor, at.z)).y;
			if (who.getY() >= top) {
				if (shapes == others) {
					shapes = new ArrayList<>(others);
				}
				shapes.add(Shapes.create(new AABB(who.getX() - 2, top - 0.5, who.getZ() - 2, who.getX() + 2, top, who.getZ() + 2)));
			}
		}

		return shapes;
	}

	/** Takes someone along as the ship goes from one place to the next. Returns whether they are on her. */
	public static boolean carry(Entity who, Ship ship, ShipPose from, ShipPose to) {
		Seat seat = Seat.of(who);
		boolean wasOn = seat != null && seat.ship == ship;
		Vec3 at = from.toLocal(who.position());
		double radius = who.getBbWidth() / 2;
		if (who instanceof Player player && player.getAbilities().flying || !ship.isDecked()) {
			Seat.set(who, wasOn ? null : seat);
			return false;
		}
		if (wasOn ? !Hull.isOver(at) : !Hull.isOn(at)) {
			if (wasOn) {
				Seat.set(who, null);
			}
			keepOut(who, ship, to);
			return false;
		}

		Vec3 kept = Hull.keepIn(at, radius);
		double floor = Hull.floor(kept.x, kept.z);
		// Up onto the hatch or the rail; down with the deck as it falls away.
		if (kept.y < floor + SKIN || who.onGround() && kept.y - floor < 0.12 && who.getDeltaMovement().y <= 0) {
			kept = new Vec3(kept.x, floor + SKIN, kept.z);
		}

		Vec3 step = to.toWorld(kept).subtract(who.position());
		if (step.lengthSqr() > 1.0E-14) {
			// She does not carry anyone through a wall.
			Vec3 free = Entity.collideBoundingBox(who, step, who.getBoundingBox(), who.level(), List.of());
			who.setPos(who.position().add(free));
			kept = free.equals(step) ? kept : to.toLocal(who.position());
		}

		turn(who, to.yaw - from.yaw);
		who.resetFallDistance();
		if (!wasOn) {
			seat = new Seat(ship, kept);
			Seat.set(who, seat);
		}
		seat.walked = (float) kept.subtract(seat.at).horizontalDistance();
		seat.at = kept;
		return true;
	}

	private static void turn(Entity who, float by) {
		if (by != 0) {
			who.setYRot(who.getYRot() + by);
			who.setYHeadRot(who.getYHeadRot() + by);
			if (who instanceof LivingEntity living) {
				living.setYBodyRot(living.yBodyRot + by);
			}
		}
	}

	/** Swimmers and rowing boats slide along her sides instead of ending up inside. */
	public static void keepOut(Entity who, Ship ship, ShipPose pose) {
		double radius = who instanceof AbstractBoat ? 0.8 : who.getBbWidth() / 2;
		Vec3 at = pose.toLocal(who.position());
		Vec3 out = Hull.keepOut(at, radius, who.getBbHeight());
		if (out != at) {
			Vec3 step = pose.turn(out.subtract(at)).multiply(1, 0, 1);
			step = step.length() > 0.4 ? step.normalize().scale(0.4) : step;
			who.setPos(who.position().add(Entity.collideBoundingBox(who, step, who.getBoundingBox(), who.level(), List.of())));
		}
	}

	// ---- The server's side

	static boolean canBeCarried(Entity entity) {
		return (entity instanceof LivingEntity || entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof AbstractBoat) && !(entity instanceof Player) && !entity.isPassenger() && !entity.noPhysics;
	}

	/** Moves everyone aboard along with her. */
	static void carryAll(Ship ship, ShipPose from, ShipPose to) {
		for (Player player : ship.level().players()) {
			Seat seat = Seat.of(player);
			if (!(player instanceof ServerPlayer sailor) || seat == null || seat.ship != ship) {
				continue;
			}

			if (seat.relieved) {
				board(sailor, ship, seat.at);
			} else if (!sailor.isAlive() || sailor.isPassenger() || sailor.isSpectator() || ++seat.silent > LOST) {
				leave(sailor);
			} else {
				sailor.setPos(to.toWorld(seat.at));
				sailor.resetFallDistance();
				tell(sailor, seat);
			}
		}

		AABB around = new AABB(ship.position(), ship.position()).inflate(9, 6, 9);
		for (Entity entity : ship.level().getEntities(ship, around, Deck::canBeCarried)) {
			boolean wasOn = Seat.of(entity) != null;
			if (entity instanceof AbstractBoat) {
				if (entity.getControllingPassenger() == null) {
					keepOut(entity, ship, to);
				}
			} else if (carry(entity, ship, from, to)) {
				tell(entity, Seat.of(entity));
			} else if (wasOn && Seat.of(entity) == null) {
				send(entity, new DeckStep(entity.getId(), -1, Vec3.ZERO));
			}
		}
	}

	/** Puts a player on deck there. */
	public static void board(ServerPlayer player, Ship ship, Vec3 at) {
		if (player.isPassenger()) {
			player.stopRiding();
		}

		Seat seat = new Seat(ship, at);
		Seat.set(player, seat);
		player.setPos(ship.pose().toWorld(at));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		ServerPlayNetworking.send(player, new DeckStep(player.getId(), ship.getId(), at));
	}

	public static void leave(ServerPlayer player) {
		if (Seat.of(player) != null) {
			Seat.set(player, null);
			send(player, new DeckStep(player.getId(), -1, Vec3.ZERO));
		}
	}

	/** Called as the game is about to move a player somewhere. Returns true if that was only to put them down from the wheel. */
	public static boolean takesOver(ServerPlayer player) {
		Seat seat = Seat.of(player);
		if (seat != null && seat.relieved && !player.isPassenger() && player.isAlive()) {
			board(player, seat.ship, seat.at);
			return true;
		}

		leave(player);
		return false;
	}

	private static void heard(ServerPlayer player, DeckStep step) {
		Seat seat = Seat.of(player);
		if (step.ship() < 0) {
			leave(player);
			return;
		}
		if (player.isPassenger() || player.isSpectator() || !(player.level().getEntity(step.ship()) instanceof Ship ship) || !ship.isDecked()) {
			return;
		}

		Vec3 at = step.at();
		boolean sound = Double.isFinite(at.x) && Double.isFinite(at.y) && Double.isFinite(at.z) && Hull.isOver(at);
		// Getting on has to happen close by. Once aboard, any place on deck is only steps away.
		if (!sound || (seat == null || seat.ship != ship) && ship.pose().toWorld(at).distanceTo(player.position()) > 7) {
			return;
		}

		if (seat == null || seat.ship != ship) {
			seat = new Seat(ship, at);
			Seat.set(player, seat);
		}
		seat.at = at;
		seat.silent = 0;
		player.setPos(ship.pose().toWorld(at));
	}

	private static void tell(Entity who, Seat seat) {
		if (++seat.sinceTold >= 20 || seat.at.distanceToSqr(seat.told) > 1.0E-4) {
			seat.sinceTold = 0;
			seat.told = seat.at;
			send(who, new DeckStep(who.getId(), seat.ship.getId(), seat.at));
		}
	}

	private static void send(Entity about, DeckStep step) {
		for (ServerPlayer watcher : PlayerLookup.tracking(about)) {
			if (watcher != about && ServerPlayNetworking.canSend(watcher, DeckStep.TYPE)) {
				ServerPlayNetworking.send(watcher, step);
			}
		}
	}

	// ---- Everyone else's screens

	/** Someone else's place on a ship, as the server tells it. */
	public static void heard(Entity who, Ship ship, Vec3 at) {
		Seat seat = Seat.of(who);
		if (seat == null || seat.ship != ship) {
			// From where they appear to be now, so that they do not jump.
			seat = new Seat(ship, ship.pose().toLocal(who.position()));
			if (seat.at.distanceTo(at) > 3) {
				seat.at = at;
			}
			Seat.set(who, seat);
		}
		seat.bound = at;
		seat.steps = 3;
	}

	/** Puts someone where they stand on the ship, wherever the game had them. */
	public static void place(Entity who, Seat seat) {
		Vec3 before = seat.at;
		if (seat.steps > 0) {
			seat.at = seat.at.lerp(seat.bound, 1.0 / seat.steps--);
		}
		seat.walked = (float) seat.at.subtract(before).horizontalDistance();
		who.setPos(seat.ship.pose().toWorld(seat.at));
	}

	/** Puts this game's own player on deck there, without a jolt. */
	public static void placeSelf(Player self, Ship ship, Vec3 at) {
		Seat.set(self, new Seat(ship, at));
		// She may have moved on already this tick. If so they are about to be taken along.
		self.setPos(ship.footing().toWorld(at).add(0, SKIN, 0));
		self.setDeltaMovement(Vec3.ZERO);
		self.setOldPosAndRot();
	}
}
