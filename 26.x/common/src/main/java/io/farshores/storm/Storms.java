package io.farshores.storm;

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
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Where the storms are. Most are worked out from the seed and the time, like the currents, and need no saving:
 * the sea is cut into squares, and in each stretch of time a square may raise one. Saved are the few that were
 * called up on purpose, those ended early, and who has already had a pearl from which.
 */
public class Storms extends SavedData {
	public static final GameRule<Boolean> RULE = new GameRule<>(
		GameRuleCategory.UPDATES, GameRuleType.BOOL, BooleanArgument.INSTANCE, GameRuleTypeVisitor::visitBoolean,
		// Worlds from older versions of the game have it as text.
		Codec.withAlternative(Codec.BOOL, Codec.STRING, Boolean::parseBoolean), on -> on ? 1 : 0, true, FeatureFlagSet.of()
	);
	/** As far as anyone can see one, and as far as storm glass feels one. */
	public static final double SIGHT = 2000;
	private static final int SQUARE = 800;
	private static final int STRETCH = 20 * 60 * 30;
	private static final float CHANCE = 0.5F;
	private static final int TRIES = 16;
	/** Blocks a tick. A boat under oars does sixteen times this. */
	private static final double DRIFT = 0.025;
	private static final int TRACK_STEPS = 6;
	/** How far round the middle has to be deep water all the way. */
	private static final int SEAROOM = 60;

	private static final Codec<Storms> CODEC = RecordCodecBuilder.create(
		i -> i.group(
				Storm.CODEC.listOf().optionalFieldOf("called", List.of()).forGetter(s -> List.copyOf(s.called)),
				Codec.LONG.listOf().optionalFieldOf("ended", List.of()).forGetter(s -> List.copyOf(s.ended)),
				Codec.unboundedMap(Codec.STRING, UUIDUtil.STRING_CODEC.listOf()).optionalFieldOf("pearls", Map.of()).forGetter(Storms::packPearls)
			)
			.apply(i, Storms::new)
	);
	private static final SavedDataType<Storms> TYPE = new SavedDataType<>(FarShores.id("storms"), Storms::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final List<Storm> called;
	private final Set<Long> ended;
	private final Map<Long, Set<UUID>> pearls = new HashMap<>();
	private final Map<Square, Optional<Storm>> raised = new HashMap<>();
	private volatile List<Storm> near = List.of();
	/** Whether an older world has been asked for its own. */
	private boolean complete;

	private record Square(int x, int z, long stretch) {
	}

	private Storms() {
		this(List.of(), List.of(), Map.of());
	}

	private Storms(List<Storm> called, List<Long> ended, Map<String, List<UUID>> pearls) {
		this.called = new ArrayList<>(called);
		this.ended = new HashSet<>(ended);
		pearls.forEach((storm, players) -> this.pearls.put(Long.parseLong(storm), new HashSet<>(players)));
	}

	private Map<String, List<UUID>> packPearls() {
		Map<String, List<UUID>> packed = new HashMap<>();
		this.pearls.forEach((storm, players) -> packed.put(Long.toString(storm), List.copyOf(players)));
		return packed;
	}

	public static Storms get(ServerLevel level) {
		Storms storms = level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
		if (!storms.complete) {
			storms.complete = true;
			OldFile.bring(level, "farshores_storms", CODEC, storms::add);
		}
		return storms;
	}

	/** Adds those from before the world came to this version. */
	private void add(Storms older) {
		older.called.stream().filter(storm -> !this.called.contains(storm)).forEach(this.called::add);
		this.ended.addAll(older.ended);
		older.pearls.forEach((storm, players) -> this.pearls.computeIfAbsent(storm, id -> new HashSet<>()).addAll(players));
		this.setDirty();
	}

	/** Those within sight of anyone, as of the last look round. */
	public List<Storm> near() {
		return this.near;
	}

	void setNear(Set<Storm> storms) {
		this.near = List.copyOf(storms);
	}

	public List<Storm> within(ServerLevel level, double x, double z, double range) {
		List<Storm> found = new ArrayList<>();
		long time = level.getGameTime();
		if (level.getGameRules().get(RULE)) {
			// One that began in the next square may have drifted over since.
			double reach = range + DRIFT * Storm.LASTS;
			long stretch = Math.floorDiv(time, (long) STRETCH);
			for (int sx = square(x - reach); sx <= square(x + reach); sx++) {
				for (int sz = square(z - reach); sz <= square(z + reach); sz++) {
					for (long s = stretch - 1; s <= stretch; s++) {
						this.raised.computeIfAbsent(new Square(sx, sz, s), square -> raise(level, square)).ifPresent(storm -> {
							if (storm.isBlowing(time) && !this.ended.contains(storm.id()) && storm.distance(time, x, z) < range) {
								found.add(storm);
							}
						});
					}
				}
			}
		}
		for (Storm storm : this.called) {
			if (storm.isBlowing(time) && storm.distance(time, x, z) < range) {
				found.add(storm);
			}
		}

		return found;
	}

	private static int square(double at) {
		return (int) Math.floor(at / SQUARE);
	}

	private static Optional<Storm> raise(ServerLevel level, Square square) {
		RandomSource random = RandomSource.create(level.getSeed() ^ 0x5702B7A11L);
		random = RandomSource.create(random.nextLong() ^ square.x * 341873128712L ^ square.z * 132897987541L ^ square.stretch * 0x9E3779B97F4A7C15L);
		long id = random.nextLong();
		if (random.nextFloat() > CHANCE) {
			return Optional.empty();
		}

		long begins = square.stretch * STRETCH + random.nextInt(STRETCH);
		NoiseBiomeResolver biomes = level.getChunkSource().getGenerator().getBiomeSource().createCachingResolver(level.getChunkSource().randomState());
		// A few tries at finding sea room in this square, then it stays quiet.
		for (int attempt = 0; attempt < TRIES; attempt++) {
			double x = (square.x + random.nextDouble()) * SQUARE;
			double z = (square.z + random.nextDouble()) * SQUARE;
			double way = random.nextDouble() * Math.PI * 2;
			Storm storm = new Storm(id, x, z, Math.cos(way) * DRIFT, Math.sin(way) * DRIFT, begins, Storm.LASTS);
			if (hasSeaRoom(level, biomes, storm)) {
				return Optional.of(storm);
			}
		}

		return Optional.empty();
	}

	/** Storms belong to deep water: the whole track has to lie over it. */
	private static boolean hasSeaRoom(ServerLevel level, NoiseBiomeResolver biomes, Storm storm) {
		int sea = level.getSeaLevel() >> 2;
		for (int step = 0; step <= TRACK_STEPS; step++) {
			double time = storm.begins() + (double) storm.lasts() * step / TRACK_STEPS;
			for (int side = 0; side < 5; side++) {
				int x = (int) storm.x(time) + (side == 1 ? SEAROOM : side == 2 ? -SEAROOM : 0);
				int z = (int) storm.z(time) + (side == 3 ? SEAROOM : side == 4 ? -SEAROOM : 0);
				if (!biomes.getNoiseBiome(x >> 2, sea, z >> 2).is(side == 0 ? BiomeTags.IS_DEEP_OCEAN : BiomeTags.IS_OCEAN)) {
					return false;
				}
			}
		}

		return true;
	}

	/** Raises one on the spot, already at its full strength. */
	public Storm call(ServerLevel level, double x, double z) {
		RandomSource random = level.getRandom();
		double way = random.nextDouble() * Math.PI * 2;
		Storm storm = new Storm(random.nextLong(), x, z, Math.cos(way) * DRIFT, Math.sin(way) * DRIFT, level.getGameTime() - Storm.GATHERS, Storm.LASTS);
		this.called.add(storm);
		this.setDirty();
		return storm;
	}

	/** Stills every storm within range. Returns how many there were. */
	public int clear(ServerLevel level, double x, double z, double range) {
		List<Storm> storms = this.within(level, x, z, range);
		for (Storm storm : storms) {
			if (!this.called.remove(storm)) {
				this.ended.add(storm.id());
			}
		}

		this.setDirty();
		return storms.size();
	}

	/** Returns true the first time a player is given a pearl by this storm's whale. */
	public boolean givePearl(long storm, UUID player) {
		this.setDirty();
		return this.pearls.computeIfAbsent(storm, id -> new HashSet<>()).add(player);
	}

	/** Forgets what is over. */
	void tidy(ServerLevel level) {
		long time = level.getGameTime();
		long stretch = Math.floorDiv(time, (long) STRETCH);
		this.raised.keySet().removeIf(square -> square.stretch < stretch - 1);
		if (this.called.removeIf(storm -> time >= storm.begins() + storm.lasts())) {
			this.setDirty();
		}
		if (this.pearls.size() > 64 || this.ended.size() > 256) {
			Set<Long> blowing = new HashSet<>();
			this.near.forEach(storm -> blowing.add(storm.id()));
			this.pearls.keySet().retainAll(blowing);
			Set<Long> remembered = new HashSet<>();
			this.raised.values().forEach(storm -> storm.ifPresent(s -> remembered.add(s.id())));
			this.ended.retainAll(remembered);
			this.setDirty();
		}
	}
}
