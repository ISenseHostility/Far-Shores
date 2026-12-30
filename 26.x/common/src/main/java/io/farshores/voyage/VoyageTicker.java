package io.farshores.voyage;

import io.farshores.ModContent;
import io.farshores.current.CurrentRider;
import io.farshores.current.SeaCurrents;
import io.farshores.deep.Pressure;
import io.farshores.deep.TrenchPiece;
import io.farshores.deep.Trenches;
import io.farshores.harbor.Harbors;
import io.farshores.island.IslandKind;
import io.farshores.island.IslandNames;
import io.farshores.island.IslandPiece;
import io.farshores.island.Islands;
import io.farshores.ship.Ship;
import io.farshores.storm.Gales;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The slow things that happen around someone at sea: gulls, drifting bottles, stones that hum, landfall. */
public final class VoyageTicker {
	/** Gulls gather over an island this far off, well beyond where you would notice it otherwise. */
	private static final int GULL_RANGE = 260;
	private static final int STEAM_RANGE = 230;
	private static final int FIRST_BOTTLE = 20 * 75;
	private static final int BOTTLE_MIN = 20 * 60 * 4;
	private static final int BOTTLE_SPREAD = 20 * 60 * 4;

	private static final Map<UUID, Sailor> SAILORS = new HashMap<>();

	private VoyageTicker() {
	}

	private static final class Sailor {
		int untilBottle = -1;
		int inCurrent;
		boolean inDark;
		IslandFinder.Island nearIsland;
		TrenchPiece nearTrench;
		/** Of the harbor they are in, how many neighbours have been worked out. */
		int scouted;
	}

	public static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}

		long time = level.getGameTime();
		if (time % 1200 == 0) {
			SAILORS.keySet().removeIf(id -> level.getServer().getPlayerList().getPlayer(id) == null);
		}

		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}

			Sailor sailor = SAILORS.computeIfAbsent(player.getUUID(), id -> new Sailor());
			if (player.getVehicle() instanceof AbstractChestBoat boat) {
				Voyages.get(level).sailed(player.getUUID(), boat.getUUID());
			}
			// Spread players over different ticks.
			long phase = time + player.getId();
			if (phase % 20 == 0) {
				landfall(level, player, sailor);
				Entity vessel = player.getVehicle() instanceof AbstractBoat boat ? boat : Ship.under(player);
				if (vessel != null) {
					sail(level, player, vessel, sailor);
				}
			}
			if (phase % Pressure.EVERY == 0) {
				sailor.inDark = Pressure.tick(level, player, sailor.inDark);
			}
			if (phase % 100 == 0) {
				lookOut(level, player, sailor);
			}
			if (phase % 50 == 0 && sailor.nearIsland != null) {
				gulls(level, player, sailor.nearIsland);
			}
			if (phase % 8 == 0 && sailor.nearTrench != null) {
				steam(level, player, sailor.nearTrench.vent(phase % 16 == 0));
			}
		}
	}

	/** The chest boat this player last sailed, or the ship, if she is about and has a hold. */
	public static @Nullable ContainerEntity holdOf(ServerLevel level, ServerPlayer player) {
		if (player.getVehicle() instanceof AbstractChestBoat boat) {
			return boat;
		}

		UUID last = Voyages.get(level).of(player.getUUID()).boat();
		Entity vessel = last == null ? null : level.getEntity(last);
		return vessel instanceof AbstractChestBoat || vessel instanceof Ship ship && ship.hasHold() ? (ContainerEntity) vessel : null;
	}

	private static void landfall(ServerLevel level, ServerPlayer player, Sailor sailor) {
		Harbors.Harbor harbor = player.getY() >= level.getSeaLevel() ? Harbors.at(level, player.blockPosition()) : null;
		if (harbor == null) {
			sailor.scouted = 0;
		} else {
			// One neighbour a second, while they walk in from the pier.
			sailor.scouted = Harbors.scout(level, harbor, sailor.scouted);
		}
		if (harbor != null && Voyages.get(level).visit(player.getUUID(), harbor.chunk())) {
			Voyages.get(level).foundHarbor(player.getUUID());
			player.connection.send(new ClientboundSetSubtitleTextPacket(harbor.name(level)));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
			VoyageGoals.award(player, "harbor");
		}

		StructureStart start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), Islands.TAG);
		if (start == null) {
			return;
		}

		for (StructurePiece piece : start.getPieces()) {
			if (piece instanceof IslandPiece island && island.isAshore(player.blockPosition())) {
				if (Voyages.get(level).visit(player.getUUID(), start.getChunkPos())) {
					player.connection.send(new ClientboundSetSubtitleTextPacket(IslandNames.of(level.getSeed(), start.getChunkPos())));
					player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
					VoyageGoals.award(player, island.kind().getSerializedName());
				}
				if (island.kind() == IslandKind.STONES && level.getRandom().nextInt(4) == 0) {
					hum(level, island.center());
				}
			}
		}
	}

	private static void hum(ServerLevel level, BlockPos center) {
		RandomSource random = level.getRandom();
		double angle = random.nextDouble() * Math.PI * 2;
		// Notes of a pentatonic scale, so any two of them sit well together.
		float[] scale = {0.5F, 0.561F, 0.63F, 0.749F, 0.841F, 1.0F};
		level.playSound(
			null, center.getX() + Math.cos(angle) * 7.5, center.getY() + 4, center.getZ() + Math.sin(angle) * 7.5, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 1.2F, scale[random.nextInt(scale.length)]
		);
	}

	private static void sail(ServerLevel level, ServerPlayer player, Entity boat, Sailor sailor) {
		if (!level.getBiome(boat.blockPosition()).is(BiomeTags.IS_OCEAN)) {
			return;
		}

		SeaCurrents.Flow flow = CurrentRider.flowAt(level, boat.getX(), boat.getY(), boat.getZ());
		sailor.inCurrent = flow.strength() > 0.3 ? sailor.inCurrent + 1 : 0;
		if (sailor.inCurrent == 5) {
			VoyageGoals.award(player, "ride_current");
		}

		if (sailor.untilBottle < 0) {
			boolean first = Voyages.get(level).of(player.getUUID()).bottles() == 0;
			sailor.untilBottle = first ? FIRST_BOTTLE : BOTTLE_MIN + level.getRandom().nextInt(BOTTLE_SPREAD);
		}

		sailor.untilBottle -= 20;
		if (sailor.untilBottle <= 0 && setAdrift(level, player, boat, flow)) {
			Voyages.get(level).foundBottle(player.getUUID());
			sailor.untilBottle = -1;
		}
	}

	/** Puts a bottle on the water ahead of the boat. Returns false if there was no open water to put it on. */
	private static boolean setAdrift(ServerLevel level, ServerPlayer player, Entity boat, SeaCurrents.Flow flow) {
		Vec3 ahead = flow.isPresent() ? new Vec3(flow.x(), 0, flow.z()) : boat.getForward().multiply(1, 0, 1).normalize();
		Vec3 spot = boat.position().add(ahead.scale(26 + level.getRandom().nextInt(8)));
		BlockPos water = BlockPos.containing(spot.x, level.getSeaLevel() - 1, spot.z);
		if (!level.isLoaded(water) || !level.getFluidState(water).is(FluidTags.WATER) || !level.isEmptyBlock(water.above())) {
			return false;
		}

		ItemEntity bottle = new ItemEntity(level, spot.x, water.getY() + 0.9, spot.z, new ItemStack(ModContent.MESSAGE_BOTTLE), 0, 0, 0);
		// A glint you can pick out across the water.
		bottle.setGlowingTag(true);
		level.addFreshEntity(bottle);
		level.playSound(null, spot.x, water.getY() + 1, spot.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 3.0F, 1.2F);
		return true;
	}

	private static void lookOut(ServerLevel level, ServerPlayer player, Sailor sailor) {
		sailor.nearIsland = null;
		sailor.nearTrench = null;
		if (!level.getBiome(player.blockPosition()).is(BiomeTags.IS_OCEAN)) {
			return;
		}

		sailor.nearIsland = IslandFinder.nearest(level, player.blockPosition(), Set.of(), 1, Islands.SET, GULL_RANGE);
		if (sailor.nearIsland == null) {
			// Gulls like a harbor just as well.
			sailor.nearIsland = IslandFinder.nearest(level, player.blockPosition(), Set.of(), 1, Harbors.SET, GULL_RANGE);
		}
		if (player.getY() > level.getSeaLevel() - 6) {
			sailor.nearTrench = Trenches.near(level, player.blockPosition(), STEAM_RANGE);
		}
	}

	/** What rises over a vent: a thin column standing on open water, which is how a trench is found without a chart. */
	private static void steam(ServerLevel level, ServerPlayer player, BlockPos vent) {
		RandomSource random = level.getRandom();
		level.sendParticles(
			player, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, vent.getX() + 0.5 + random.nextDouble(), level.getSeaLevel() + 0.2, vent.getZ() + 0.5 + random.nextDouble(), 0, 0, 0.055, 0, 1
		);
	}

	private static void gulls(ServerLevel level, ServerPlayer player, IslandFinder.Island island) {
		BlockPos center = island.center(level);
		// They know weather when they see it coming.
		if (level.isBrightOutside() && !level.isRaining() && Gales.at(level, center.getX(), center.getZ()).strength() < 0.15) {
			double y = center.getY() + 17 + level.getRandom().nextInt(8);
			level.sendParticles(player, ModContent.GULL, true, true, center.getX() + 0.5, y, center.getZ() + 0.5, 1, 0, 0, 0, 0);
		}
	}
}
