package io.farshores.test;

import io.farshores.current.SeaCurrents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Checks on the current map itself. No world needed. */
public class SeaTests {
	@GameTest
	public void currentsAreFoundWithinASensibleSail(GameTestHelper helper) {
		for (long seed = 1; seed <= 12; seed++) {
			int hits = 0;
			int samples = 0;
			double farthest = 0;
			for (int x = -4000; x <= 4000; x += 400) {
				for (int z = -4000; z <= 4000; z += 400) {
					double nearest = nearestCurrent(seed, x, z);
					samples++;
					hits += nearest <= 320 ? 1 : 0;
					farthest = Math.max(farthest, nearest);
				}
			}
			System.out.printf("[currents] seed %d: %d%% of places have one within 320 blocks%n", seed, hits * 100 / samples);
			helper.assertTrue(hits * 100 / samples >= 60, "Currents are too rare for seed " + seed);
		}
		helper.succeed();
	}

	private static double nearestCurrent(long seed, double x, double z) {
		for (int radius = 0; radius <= 800; radius += 8) {
			int steps = Math.max(1, (int) (radius * Math.PI * 2 / 8));
			for (int i = 0; i < steps; i++) {
				double angle = i * Math.PI * 2 / steps;
				if (SeaCurrents.at(seed, x + Math.cos(angle) * radius, z + Math.sin(angle) * radius).isPresent()) {
					return radius;
				}
			}
		}
		return 801;
	}

	/** Drifting with the flow should carry you a long way without being thrown out of the lane. */
	@GameTest
	public void currentsCarryYouFar(GameTestHelper helper) {
		int longRides = 0;
		int rides = 0;
		for (long seed = 1; seed <= 12; seed++) {
			for (int start = 0; start < 6; start++) {
				double x = start * 1700 - 4000;
				double z = start * 900 - 2000;
				SeaCurrents.Flow flow = SeaCurrents.Flow.NONE;
				for (int i = 0; i < 4000 && flow.strength() < 0.9; i++) {
					x += 1;
					flow = SeaCurrents.at(seed, x, z);
				}
				if (!flow.isPresent()) {
					continue;
				}

				rides++;
				double startX = x;
				double startZ = z;
				double best = 0;
				double vx = 0;
				double vz = 0;
				for (int tick = 0; tick < 20 * 90; tick++) {
					flow = SeaCurrents.at(seed, x, z);
					// The same numbers as CurrentRider, for an unpaddled boat with 0.9 drag.
					vx = vx * 0.9 + flow.x() * 0.045 * flow.strength() + flow.inwardX() * 0.009;
					vz = vz * 0.9 + flow.z() * 0.045 * flow.strength() + flow.inwardZ() * 0.009;
					x += vx;
					z += vz;
					best = Math.max(best, Math.hypot(x - startX, z - startZ));
				}
				if (best > 200) {
					longRides++;
				}
			}
		}
		System.out.printf("[currents] %d of %d ninety-second drifts went more than 200 blocks%n", longRides, rides);
		helper.assertTrue(rides > 40 && longRides * 100 / rides >= 75, "Currents drop you too soon: " + longRides + "/" + rides);
		helper.succeed();
	}

	@GameTest
	public void everyLaneHasAWayBack(GameTestHelper helper) {
		int found = 0;
		int paired = 0;
		for (long seed = 1; seed <= 12; seed++) {
			for (int x = -3000; x < 3000; x += 3) {
				SeaCurrents.Flow flow = SeaCurrents.at(seed, x, 500);
				if (flow.strength() < 0.95) {
					continue;
				}
				found++;
				boolean opposite = false;
				for (int across = -160; across <= 160 && !opposite; across += 4) {
					SeaCurrents.Flow other = SeaCurrents.at(seed, x - flow.z() * across, 500 + flow.x() * across);
					opposite = other.strength() > 0.5 && other.x() * flow.x() + other.z() * flow.z() < -0.5;
				}
				paired += opposite ? 1 : 0;
			}
		}
		System.out.printf("[currents] %d of %d lane crossings have an opposite lane within 160 blocks%n", paired, found);
		helper.assertTrue(found > 20 && paired * 100 / found >= 70, "Return lanes missing: " + paired + "/" + found);
		helper.succeed();
	}
}
