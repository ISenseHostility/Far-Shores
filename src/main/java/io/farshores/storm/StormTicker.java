package io.farshores.storm;

import io.farshores.ModContent;
import io.farshores.ship.Ship;
import io.farshores.voyage.Logbook;
import io.farshores.voyage.VoyageGoals;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What storms do to the people near them. */
public final class StormTicker {
	private static final int LOOK_EVERY = 40;
	/** A great wave rises this far upwind: about six seconds' warning. */
	private static final double FETCH = 58;
	private static final double WAVES_FROM = 0.65;
	private static final int BETWEEN_WAVES = 20 * 14;
	private static final int BOLT_NEAREST = 34;
	private static final int BOLT_FARTHEST = 100;

	private static final Map<UUID, Watch> WATCHES = new HashMap<>();

	private static final class Watch {
		@Nullable List<Storm> told;
		int untilWave = 160;
		int untilBolt = 60;
		long lastEye;
	}

	private StormTicker() {
	}

	public static void init() {
		Storms.init();
		PayloadTypeRegistry.clientboundPlay().register(StormReport.TYPE, StormReport.CODEC);
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> WATCHES.remove(listener.getPlayer().getUUID()));
		ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> WATCHES.remove(listener.getPlayer().getUUID()));
	}

	public static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}

		long time = level.getGameTime();
		if (time % LOOK_EVERY == 0) {
			lookRound(level);
		}
		if (time % 1200 == 0) {
			Storms.get(level).tidy(level);
		}
		if (Storms.get(level).near().isEmpty()) {
			return;
		}

		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) {
				continue;
			}

			Watch watch = WATCHES.computeIfAbsent(player.getUUID(), id -> new Watch());
			if ((time + player.getId()) % 20 == 0) {
				reachEye(level, player, watch);
			}
			Gales.Gale gale = Gales.at(level, player.getX(), player.getZ());
			if (gale.storm() == null) {
				continue;
			}

			if (gale.strength() > 0.25 && --watch.untilBolt <= 0) {
				watch.untilBolt = strike(level, player) ? 70 + level.getRandom().nextInt(200) : 10;
			}
			Entity vessel = vesselOf(player);
			if (vessel != null && !player.hasEffect(ModContent.STILLNESS)) {
				if (gale.strength() > 0.5) {
					VoyageGoals.award(player, "storm");
				}
				// One wave for each boat, not one for each of its crew.
				if (gale.strength() > WAVES_FROM && isFirstAboard(player, vessel) && --watch.untilWave <= 0) {
					watch.untilWave = raiseWave(level, player, vessel, gale) ? BETWEEN_WAVES + level.getRandom().nextInt(BETWEEN_WAVES) : 40;
				}
			}
		}
	}

	/** Works out which storms are about, and tells each player of theirs when that changes. */
	public static void lookRound(ServerLevel level) {
		Storms storms = Storms.get(level);
		Set<Storm> near = new LinkedHashSet<>();
		for (ServerPlayer player : level.players()) {
			List<Storm> seen = storms.within(level, player.getX(), player.getZ(), Storms.SIGHT);
			near.addAll(seen);
			Watch watch = WATCHES.computeIfAbsent(player.getUUID(), id -> new Watch());
			if (!seen.equals(watch.told) && ServerPlayNetworking.canSend(player, StormReport.TYPE)) {
				watch.told = seen;
				ServerPlayNetworking.send(player, new StormReport(seen));
			}
		}

		storms.setNear(near);
	}

	private static void reachEye(ServerLevel level, ServerPlayer player, Watch watch) {
		long time = level.getGameTime();
		for (Storm storm : Storms.get(level).near()) {
			if (storm.vigor(time) > 0.5 && storm.distance(time, player.getX(), player.getZ()) < 90) {
				callWhale(level, storm, time);
			}
		}

		Storm eye = player.getY() > level.getSeaLevel() - 8 ? Gales.eyeAt(level, player.getX(), player.getZ()) : null;
		if (eye != null && eye.distance(time, player.getX(), player.getZ()) < Storm.EYE - 6 && watch.lastEye != eye.id()) {
			watch.lastEye = eye.id();
			player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("storm.farshores.eye")));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
			VoyageGoals.award(player, "eye");
		}
	}

	private static void callWhale(ServerLevel level, Storm storm, long time) {
		BlockPos middle = BlockPos.containing(storm.x(time), level.getSeaLevel() - 1, storm.z(time));
		AABB waters = new AABB(middle).inflate(70, 40, 70);
		if (level.isPositionEntityTicking(middle)
			&& level.getFluidState(middle).is(FluidTags.WATER)
			&& level.getFluidState(middle.below(10)).is(FluidTags.WATER)
			&& level.getEntitiesOfClass(Hushwhale.class, waters, whale -> whale.storm() == storm.id()).isEmpty()) {
			Hushwhale.surface(level, storm);
		}
	}

	/** Lightning, for the look and the sound of it. It never strikes anything, and keeps its distance. */
	private static boolean strike(ServerLevel level, ServerPlayer player) {
		RandomSource random = level.getRandom();
		double way = random.nextDouble() * Math.PI * 2;
		double far = BOLT_NEAREST + random.nextDouble() * (BOLT_FARTHEST - BOLT_NEAREST);
		double x = player.getX() + Math.cos(way) * far;
		double z = player.getZ() + Math.sin(way) * far;
		if (!level.isPositionEntityTicking(BlockPos.containing(x, level.getSeaLevel(), z)) || Gales.at(level, x, z).strength() < 0.3) {
			return false;
		}

		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
		if (bolt == null) {
			return false;
		}

		bolt.snapTo(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)), z);
		bolt.setVisualOnly(true);
		level.addFreshEntity(bolt);
		return true;
	}

	/** The boat someone sits in, or the ship they are on. */
	private static @Nullable Entity vesselOf(ServerPlayer player) {
		return player.getVehicle() instanceof AbstractBoat boat ? boat : Ship.under(player);
	}

	private static boolean isFirstAboard(ServerPlayer player, Entity vessel) {
		return vessel instanceof Ship ship ? ship.crew().getFirst() == player : vessel.getFirstPassenger() == player;
	}

	private static boolean raiseWave(ServerLevel level, ServerPlayer player, Entity boat, Gales.Gale gale) {
		Vec3 from = boat.position().subtract(gale.wind().scale(FETCH));
		BlockPos rises = BlockPos.containing(from.x, level.getSeaLevel() - 1, from.z);
		if (!(boat instanceof Ship) && !boat.isInWater() || !level.getBiome(boat.blockPosition()).is(BiomeTags.IS_DEEP_OCEAN) || !level.isPositionEntityTicking(rises) || !level.getFluidState(rises).is(FluidTags.WATER)) {
			return false;
		}

		GreatWave.raise(level, from.x, from.z, gale.wind());
		if (!VoyageGoals.has(player, "bow_on")) {
			player.sendOverlayMessage(Component.translatable("storm.farshores.wave", Logbook.bearing(boat.blockPosition(), rises)));
		}
		return true;
	}
}
