package io.farshores.voyage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.farshores.FarShores;
import io.farshores.platform.OldFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** What each player has found, saved with the world. Islands are identified by the chunk they start in. */
public class Voyages extends SavedData {
	private static final Codec<Voyages> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Log.CODEC).xmap(Voyages::new, voyages -> voyages.logs);
	private static final SavedDataType<Voyages> TYPE = new SavedDataType<>(FarShores.id("voyages"), Voyages::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<UUID, Log> logs;
	/** Whether an older world has been asked for its own. */
	private boolean complete;

	private Voyages() {
		this(Map.of());
	}

	private Voyages(Map<UUID, Log> logs) {
		this.logs = new HashMap<>(logs);
	}

	public static Voyages get(ServerLevel level) {
		Voyages voyages = level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
		if (!voyages.complete) {
			voyages.complete = true;
			OldFile.bring(level, "farshores_voyages", CODEC, voyages::add);
		}
		return voyages;
	}

	/** Adds what was found before the world came to this version. Nothing found since is lost. */
	private void add(Voyages older) {
		older.logs.forEach((player, old) -> {
			Log log = this.of(player);
			log.visited.addAll(old.visited);
			log.charted.addAll(old.charted);
			log.bottles = Math.max(log.bottles, old.bottles);
			log.deliveries = Math.max(log.deliveries, old.deliveries);
			log.harbor |= old.harbor;
			log.boat = log.boat == null ? old.boat : log.boat;
			log.ship = log.ship == null ? old.ship : log.ship;
		});
		this.setDirty();
	}

	public Log of(UUID player) {
		return this.logs.computeIfAbsent(player, id -> new Log(List.of(), List.of(), 0, 0, false, Optional.empty(), Optional.empty()));
	}

	/** Islands to leave out when looking for somewhere new: those visited, and those already charted. */
	public Set<Long> known(UUID player) {
		Log log = this.of(player);
		Set<Long> known = new HashSet<>(log.visited);
		known.addAll(log.charted);
		return known;
	}

	/** Returns true the first time a player sets foot on an island. */
	public boolean visit(UUID player, ChunkPos island) {
		this.setDirty();
		return this.of(player).visited.add(island.pack());
	}

	public void chart(UUID player, ChunkPos island) {
		this.of(player).charted.add(island.pack());
		this.setDirty();
	}

	/** Remembers crates brought to their harbor, and returns how many that makes. */
	public int delivered(UUID player, int crates) {
		this.setDirty();
		return this.of(player).deliveries += crates;
	}

	/** This player now knows of at least one harbor. */
	public void foundHarbor(UUID player) {
		this.of(player).harbor = true;
		this.setDirty();
	}

	/** Remembers which chest boat this player last sailed, so that what is in it counts as theirs. */
	public void sailed(UUID player, UUID boat) {
		Log log = this.of(player);
		if (!boat.equals(log.boat)) {
			log.boat = boat;
			this.setDirty();
		}
	}

	/** Remembers where this player's ship is, for the pipe that finds her. */
	public void sawShip(UUID player, UUID ship, BlockPos at, String name) {
		Log log = this.of(player);
		ShipMark mark = log.ship;
		if (mark == null || !mark.id.equals(ship) || mark.at.distManhattan(at) > 3 || !mark.name.equals(name)) {
			// The one last sailed is the one the pipe calls; another lying at anchor does not take its place.
			if (mark == null || mark.id.equals(ship)) {
				log.ship = new ShipMark(ship, at.immutable(), name);
				this.setDirty();
			}
		}
	}

	/** This player has just taken this ship as the one to be found by the pipe. */
	public void callsShip(UUID player, UUID ship, BlockPos at, String name) {
		Log log = this.of(player);
		if (log.ship == null || !log.ship.id.equals(ship)) {
			log.ship = new ShipMark(ship, at.immutable(), name);
			this.setDirty();
		}
	}

	public void lostShip(UUID player, UUID ship) {
		Log log = this.of(player);
		if (log.ship != null && log.ship.id.equals(ship)) {
			log.ship = null;
			this.setDirty();
		}
	}

	/** Where a player's ship was last seen. */
	public record ShipMark(UUID id, BlockPos at, String name) {
		static final Codec<ShipMark> CODEC = RecordCodecBuilder.create(
			i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(ShipMark::id), BlockPos.CODEC.fieldOf("at").forGetter(ShipMark::at), Codec.STRING.fieldOf("name").forGetter(ShipMark::name)).apply(i, ShipMark::new)
		);
	}

	public void foundBottle(UUID player) {
		this.of(player).bottles++;
		this.setDirty();
	}

	public static final class Log {
		static final Codec<Log> CODEC = RecordCodecBuilder.create(
			i -> i.group(
				Codec.LONG.listOf().optionalFieldOf("visited", List.of()).forGetter(log -> new ArrayList<>(log.visited)),
				Codec.LONG.listOf().optionalFieldOf("charted", List.of()).forGetter(log -> new ArrayList<>(log.charted)),
				Codec.INT.optionalFieldOf("bottles", 0).forGetter(log -> log.bottles),
				Codec.INT.optionalFieldOf("deliveries", 0).forGetter(log -> log.deliveries),
				Codec.BOOL.optionalFieldOf("harbor", false).forGetter(log -> log.harbor),
				UUIDUtil.CODEC.optionalFieldOf("boat").forGetter(log -> Optional.ofNullable(log.boat)),
				ShipMark.CODEC.optionalFieldOf("ship").forGetter(log -> Optional.ofNullable(log.ship))
			).apply(i, Log::new)
		);
		private final Set<Long> visited;
		private final Set<Long> charted;
		private int bottles;
		private int deliveries;
		private boolean harbor;
		private @Nullable UUID boat;
		private @Nullable ShipMark ship;

		private Log(List<Long> visited, List<Long> charted, int bottles, int deliveries, boolean harbor, Optional<UUID> boat, Optional<ShipMark> ship) {
			this.visited = new HashSet<>(visited);
			this.charted = new HashSet<>(charted);
			this.bottles = bottles;
			this.deliveries = deliveries;
			this.harbor = harbor;
			this.boat = boat.orElse(null);
			this.ship = ship.orElse(null);
		}

		public Set<Long> visited() {
			return this.visited;
		}

		public Set<Long> charted() {
			return this.charted;
		}

		public int deliveries() {
			return this.deliveries;
		}

		public @Nullable UUID boat() {
			return this.boat;
		}

		public @Nullable ShipMark ship() {
			return this.ship;
		}

		public boolean knowsHarbor() {
			return this.harbor;
		}

		public int bottles() {
			return this.bottles;
		}
	}
}
