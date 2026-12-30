package io.farshores.client;

import io.farshores.ModContent;
import io.farshores.ship.Deck;
import io.farshores.ship.DeckStep;
import io.farshores.ship.Hull;
import io.farshores.ship.Knocks;
import io.farshores.ship.Seat;
import io.farshores.ship.Ship;
import io.farshores.ship.ShipPose;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** This game's side of standing on a ship: carries its own player, and shows everyone else where they stand. */
final class ClientDeck {
	private static final List<Entity> OTHERS = new ArrayList<>();
	private static @Nullable Ship lastTold;
	private static Vec3 told = Vec3.ZERO;
	private static int sinceTold;
	private static float strode;

	private ClientDeck() {
	}

	static void reset() {
		OTHERS.clear();
		lastTold = null;
	}

	static void heard(Minecraft client, DeckStep step) {
		if (client.level == null || client.player == null) {
			return;
		}

		Entity who = client.level.getEntity(step.who());
		Ship ship = client.level.getEntity(step.ship()) instanceof Ship found ? found : null;
		if (who == client.player) {
			if (ship != null) {
				Deck.placeSelf(client.player, ship, step.at());
			}
			return;
		}
		if (who == null) {
			return;
		}
		if (ship == null) {
			((Seat.Holder) who).farshores$seat(null);
			return;
		}
		Deck.heard(who, ship, step.at());
		if (!OTHERS.contains(who)) {
			OTHERS.add(who);
		}
	}

	/** After everything in the world has moved for this tick. */
	static void tick(ClientLevel level) {
		LocalPlayer self = Minecraft.getInstance().player;
		if (self == null) {
			return;
		}

		OTHERS.removeIf(who -> who.isRemoved() || who.level() != level || Seat.of(who) == null);
		for (Entity who : OTHERS) {
			if (!who.isPassenger()) {
				Seat seat = Seat.of(who);
				Deck.place(who, seat);
				footsteps(who, seat);
			}
		}

		if (self.isPassenger() || self.isSpectator() || !self.isAlive()) {
			((Seat.Holder) self).farshores$seat(null);
			if (self.getVehicle() instanceof AbstractBoat boat && boat.getControllingPassenger() == self) {
				for (Ship ship : Ship.about(level)) {
					Deck.keepOut(boat, ship, ship.pose());
				}
			}
		} else {
			for (Ship ship : Ship.about(level)) {
				if (ship.distanceToSqr(self) < 16 * 16) {
					Deck.carry(self, ship, ship.footing(), ship.pose());
				}
			}
		}
		for (Ship ship : Ship.about(level)) {
			ship.carriedAll();
			sounds(level, self, ship);
			wake(level, ship);
		}

		Seat seat = Seat.of(self);
		if (seat != null) {
			if (self.onGround()) {
				strode += seat.walked;
				if (strode > 1.7F) {
					strode = 0;
					if (!self.isCrouching()) {
						level.playLocalSound(self.getX(), self.getY(), self.getZ(), Knocks.WOOD_STEP, SoundSource.PLAYERS, 0.18F, 0.9F + level.getRandom().nextFloat() * 0.2F, false);
					}
				}
			}
			if (lastTold != seat.ship || ++sinceTold >= 10 || seat.at.distanceToSqr(told) > 1.0E-6) {
				tell(seat.ship, seat.at);
			}
		} else if (lastTold != null) {
			tell(null, Vec3.ZERO);
		}
	}

	private static void tell(@Nullable Ship ship, Vec3 at) {
		lastTold = ship;
		told = at;
		sinceTold = 0;
		if (ClientPlayNetworking.canSend(DeckStep.TYPE)) {
			ClientPlayNetworking.send(new DeckStep(Minecraft.getInstance().player.getId(), ship == null ? -1 : ship.getId(), at));
		}
	}

	private static void footsteps(Entity who, Seat seat) {
		if (seat.walked > 0.05F && who.tickCount % 7 == 0) {
			who.level().playLocalSound(who.getX(), who.getY(), who.getZ(), Knocks.WOOD_STEP, who.getSoundSource(), 0.15F, 1, false);
		}
	}

	/** Water along her sides, timbers working, and a sail that shakes when she points too near the wind. */
	private static void sounds(ClientLevel level, LocalPlayer self, Ship ship) {
		if (ship.distanceToSqr(self) > 24 * 24 || !ship.isDecked()) {
			return;
		}

		RandomSource random = level.getRandom();
		float fast = (float) Math.min(1.2, Math.abs(ship.speed()) / 0.6);
		if (fast > 0.12F && ship.tickCount % 14 == 0) {
			Vec3 bow = ship.pose().toWorld(new Vec3(0, 0, 3.5));
			level.playLocalSound(bow.x, bow.y, bow.z, SoundEvents.PLAYER_SWIM, SoundSource.AMBIENT, 0.05F + 0.16F * fast, 0.45F + random.nextFloat() * 0.15F, false);
		}
		if (random.nextInt(fast > 0.12F ? 130 : 260) == 0) {
			Vec3 mast = ship.pose().toWorld(new Vec3(0, 2, Hull.MAST));
			level.playLocalSound(mast.x, mast.y, mast.z, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.AMBIENT, 0.1F + 0.06F * fast, 0.32F + random.nextFloat() * 0.14F, false);
		}
		if (ship.hoisted > 0.2F && Math.abs(ship.swing) < 14 && ship.tickCount % 17 == 0) {
			Vec3 sail = ship.pose().toWorld(new Vec3(0, 5, -1));
			level.playLocalSound(sail.x, sail.y, sail.z, SoundEvents.PHANTOM_FLAP, SoundSource.AMBIENT, 0.12F, 0.6F + random.nextFloat() * 0.2F, false);
		}
	}

	/** White water at the bow, and two lines of it spreading out astern. */
	private static void wake(ClientLevel level, Ship ship) {
		double speed = ship.speed();
		if (speed < 0.09 || !ship.isDecked()) {
			return;
		}

		ShipPose flat = new ShipPose(ship.getX(), ship.getY(), ship.getZ(), ship.pose().yaw, 0, 0);
		Vec3 ahead = ship.ahead();
		RandomSource random = level.getRandom();
		double rise = ship.pose().y - ship.getY();
		for (int side = -1; side <= 1; side += 2) {
			Vec3 out = flat.turn(new Vec3(side, 0, 0));
			if (random.nextDouble() < speed * 1.6) {
				double z = 2.6 + random.nextDouble() * 2;
				Vec3 bow = flat.toWorld(new Vec3(side * (Hull.beam(z) + 0.1), 0.1 + rise, z));
				level.addParticle(ParticleTypes.SPLASH, bow.x, bow.y, bow.z, out.x * 0.15 + ahead.x * speed, 0.1, out.z * 0.15 + ahead.z * speed);
			}
			if (speed > 0.42 && random.nextDouble() < speed * 0.5) {
				Vec3 bow = flat.toWorld(new Vec3(side * 0.9, 0.25 + rise, 4.4));
				level.addParticle(ModContent.SPRAY, bow.x, bow.y, bow.z, out.x * 0.09 + ahead.x * speed * 0.6, 0.05, out.z * 0.09 + ahead.z * speed * 0.6);
			}
			if (random.nextDouble() < speed * 1.4) {
				double z = Hull.STERN + random.nextDouble() * 1.5;
				Vec3 quarter = flat.toWorld(new Vec3(side * (Hull.beam(z) + 0.15), 0, z));
				if (Math.abs(rise) < 0.2) {
					level.addParticle(ModContent.CURRENT, quarter.x, quarter.y + 0.03, quarter.z, out.x * 0.05 - ahead.x * 0.02, 0, out.z * 0.05 - ahead.z * 0.02);
				}
			}
		}
		if (random.nextDouble() < Math.min(1, speed * 2)) {
			Vec3 stern = flat.toWorld(new Vec3((random.nextDouble() - 0.5) * 2, 0.05 + rise, Hull.STERN - 0.2));
			level.addParticle(ParticleTypes.SPLASH, stern.x, stern.y, stern.z, 0, 0, 0);
		}
	}
}
