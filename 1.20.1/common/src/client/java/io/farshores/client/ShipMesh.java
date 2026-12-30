package io.farshores.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.farshores.ship.Hull;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the ship, a plank at a time, from the same lines she is walked on and runs aground by. */
final class ShipMesh {
	/** The drawing is 256 across; one block of the ship is 16 of it. */
	private static final float SHEET = 256;
	private static final float PX = 16;
	private static final double[] LINES = {-5.2, -4.2, -3.4, -2.6, -1.3, 0, 1.0, 2.0, 2.8, 3.6, 4.2, 4.7, 5.1, 5.4};
	/** Down her side: rail, deck, waterline, turn of the bilge, keel. */
	private static final double[] NARROWS = {1.01, 0.985, 0.92, 0.7, 0.06};
	private static final double[] RAKE_FORE = {0, 0.14, 0.5, 0.95, 1.5};
	private static final double[] RAKE_AFT = {0, 0, 0.12, 0.4, 0.8};
	private static final double BOOM = 3.2;
	private static final double BOOM_LENGTH = 5.6;
	private static final double GAFF_LENGTH = 3.5;
	private static final double HOIST = 4.35;
	private static final double MASTHEAD = 9.7;
	private static final Vec3 LAMP = new Vec3(1.0, 2.55, -5.27);
	private static final Vec3 SPRIT = new Vec3(0, 2.5, 7.1);

	private final PoseStack.Pose pose;
	private final VertexConsumer buffer;
	private final int light;
	private final ShipRenderer.State ship;
	private int color = -1;
	private boolean bright;

	ShipMesh(PoseStack.Pose pose, VertexConsumer buffer, ShipRenderer.State ship) {
		this.pose = pose;
		this.buffer = buffer;
		this.light = ship.lightCoords;
		this.ship = ship;
	}

	void draw() {
		int hull = this.ship.hullTone;
		boolean decked = this.ship.planked >= 1;
		this.frames(hull, decked);
		this.sides(hull);
		if (this.ship.planked >= 0.8F) {
			this.deck(hull);
		}
		if (!decked) {
			return;
		}

		this.rails(hull);
		this.fittings(hull);
		if (this.ship.mast > 0) {
			this.rig();
		}
	}

	// ---- Hull

	/** A point on her outside. */
	private static Vec3 skin(int level, double z, int side) {
		double beam = Hull.beam(z);
		double y = switch (level) {
			case 0 -> Hull.rail(z);
			case 1 -> Hull.DECK;
			case 2 -> 0;
			case 3 -> -0.38;
			default -> -Hull.DRAUGHT;
		};
		double fore = Mth.smoothstep((float) Mth.clamp((z - 3.0) / 2.4, 0, 1));
		double aft = Mth.smoothstep((float) Mth.clamp((-3.4 - z) / 1.8, 0, 1));
		return new Vec3(side * beam * NARROWS[level], y, z - RAKE_FORE[level] * fore + RAKE_AFT[level] * aft);
	}

	private void sides(int tone) {
		// From the keel up, as they are built.
		float[] from = {0.85F, 0.45F, 0.25F, 0};
		float[] top = {0, 13, 28, 34};
		float[] bottom = {13, 28, 34, 48};
		for (int level = 3; level >= 0; level--) {
			if (this.ship.planked <= from[level]) {
				continue;
			}

			this.color = level >= 2 ? shade(tone, 0.72F) : tone;
			for (int i = 1; i < LINES.length; i++) {
				float u0 = u(LINES[i - 1]);
				float u1 = u(LINES[i]);
				for (int side = -1; side <= 1; side += 2) {
					Vec3 a = skin(level, LINES[i - 1], side);
					Vec3 b = skin(level, LINES[i], side);
					Vec3 c = skin(level + 1, LINES[i], side);
					Vec3 d = skin(level + 1, LINES[i - 1], side);
					this.quad(a, b, c, d, new Vec3(side, 0, 0), u0, top[level], u1, top[level], u1, bottom[level], u0, bottom[level]);
				}
			}
			Vec3 a = skin(level, Hull.STERN, -1);
			Vec3 b = skin(level, Hull.STERN, 1);
			Vec3 c = skin(level + 1, Hull.STERN, 1);
			Vec3 d = skin(level + 1, Hull.STERN, -1);
			float wide = (float) (b.x * 2 * PX);
			float less = (float) (wide - c.x * 2 * PX) / 2;
			this.quad(a, b, c, d, new Vec3(0, 0, -1), 0, top[level], wide, top[level], wide - less, bottom[level], less, bottom[level]);
		}
	}

	private static float u(double z) {
		return (float) ((z - Hull.STERN) * PX);
	}

	private void deck(int tone) {
		this.color = shade(tone, 1.06F);
		for (int i = 1; i < LINES.length; i++) {
			double z0 = Math.max(LINES[i - 1], Hull.STERN + Hull.RAIL);
			double z1 = LINES[i];
			double x0 = Math.max(0, Hull.beam(z0) - Hull.RAIL);
			double x1 = Math.max(0, Hull.beam(z1) - Hull.RAIL);
			if (x0 <= 0 && x1 <= 0) {
				continue;
			}
			float v = 48 + 32;
			this.quad(
				new Vec3(x0, Hull.DECK, z0), new Vec3(-x0, Hull.DECK, z0), new Vec3(-x1, Hull.DECK, z1), new Vec3(x1, Hull.DECK, z1), new Vec3(0, 1, 0),
				u(z0), v + (float) x0 * PX, u(z0), v - (float) x0 * PX, u(z1), v - (float) x1 * PX, u(z1), v + (float) x1 * PX
			);
		}
	}

	private void rails(int tone) {
		int trim = shade(tone, 0.62F);
		for (int i = 1; i < LINES.length; i++) {
			double z0 = LINES[i - 1];
			double z1 = LINES[i];
			float u0 = u(z0);
			float u1 = u(z1);
			for (int side = -1; side <= 1; side += 2) {
				double in0 = side * Math.max(0, Hull.beam(z0) - Hull.RAIL);
				double in1 = side * Math.max(0, Hull.beam(z1) - Hull.RAIL);
				double out0 = side * (Hull.beam(z0) + 0.05);
				double out1 = side * (Hull.beam(z1) + 0.05);
				double r0 = Hull.rail(z0);
				double r1 = Hull.rail(z1);
				this.color = shade(tone, 0.94F);
				this.quad(new Vec3(in0, r0, z0), new Vec3(in1, r1, z1), new Vec3(in1, Hull.DECK, z1), new Vec3(in0, Hull.DECK, z0), new Vec3(-side, 0, 0), u0, 0, u1, 0, u1, 13, u0, 13);
				// Cap
				this.color = trim;
				this.quad(new Vec3(out0, r0, z0), new Vec3(out1, r1, z1), new Vec3(in1 - side * 0.03, r1, z1), new Vec3(in0 - side * 0.03, r0, z0), new Vec3(0, 1, 0), u0, 49, u1, 49, u1, 53, u0, 53);
				this.quad(new Vec3(out0, r0, z0), new Vec3(out1, r1, z1), new Vec3(out1, r1 - 0.1, z1), new Vec3(out0, r0 - 0.1, z0), new Vec3(side, 0, 0), u0, 49, u1, 49, u1, 50.6F, u0, 50.6F);
				// The heavy plank along her side, level with the deck
				Vec3 a = skin(1, z0, side).add(side * 0.05, 0.02, 0);
				Vec3 b = skin(1, z1, side).add(side * 0.05, 0.02, 0);
				Vec3 low = new Vec3(0, -0.17, 0);
				this.quad(a, b, b.add(low), a.add(low), new Vec3(side, 0, 0), u0, 49, u1, 49, u1, 52, u0, 52);
				this.quad(a, b, b.add(-side * 0.07, 0, 0), a.add(-side * 0.07, 0, 0), new Vec3(0, 1, 0), u0, 49, u1, 49, u1, 50, u0, 50);
				this.quad(a.add(low), b.add(low), b.add(low).add(-side * 0.07, 0, 0), a.add(low).add(-side * 0.07, 0, 0), new Vec3(0, -1, 0), u0, 49, u1, 49, u1, 50, u0, 50);
			}
		}

		double z = Hull.STERN;
		double beam = Hull.beam(z);
		double rail = Hull.rail(z);
		double in = z + Hull.RAIL;
		this.color = shade(tone, 0.94F);
		this.quad(new Vec3(beam, rail, in), new Vec3(-beam, rail, in), new Vec3(-beam, Hull.DECK, in), new Vec3(beam, Hull.DECK, in), new Vec3(0, 0, 1), 0, 0, (float) beam * 32, 0, (float) beam * 32, 13, 0, 13);
		this.color = trim;
		this.box(-beam - 0.05, rail - 0.1, z - 0.05, beam + 0.05, rail + 0.012, in + 0.03, 0, 49);
		this.box(-beam * 0.985 - 0.04, Hull.DECK - 0.15, z - 0.05, beam * 0.985 + 0.04, Hull.DECK + 0.02, z + 0.02, 0, 49);
		// Stem
		this.beam(new Vec3(0, -Hull.DRAUGHT - 0.03, 3.9), new Vec3(0, 0, 4.98), 0.16);
		this.beam(new Vec3(0, 0, 4.98), new Vec3(0, Hull.DECK, 5.32), 0.16);
		this.beam(new Vec3(0, Hull.DECK, 5.32), new Vec3(0, Hull.rail(5.4) + 0.1, 5.46), 0.18);
	}

	/** Keel, posts and ribs: all there is at first, and hidden by the planks at last. */
	private void frames(int tone, boolean decked) {
		this.color = decked ? shade(tone, 0.62F) : shade(this.ship.planked > 0 ? tone : 0xA88A5C, 0.72F);
		this.beam(new Vec3(0, -Hull.DRAUGHT - 0.06, -4.3), new Vec3(0, -Hull.DRAUGHT - 0.06, 4.0), 0.2);
		if (decked) {
			return;
		}

		this.beam(new Vec3(0, -Hull.DRAUGHT, -4.35), new Vec3(0, Hull.DECK + 0.3, -5.15), 0.2);
		this.beam(new Vec3(0, -Hull.DRAUGHT, 3.95), new Vec3(0, Hull.DECK + 1.05, 5.35), 0.2);
		for (double z = -4.2; z <= 4.3; z += 1.05) {
			for (int side = -1; side <= 1; side += 2) {
				for (int level = 0; level < 4; level++) {
					Vec3 a = skin(level, z, side);
					Vec3 b = skin(level + 1, z, side);
					Vec3 in = new Vec3(-side * 0.09, 0, 0);
					this.beam(a.add(in), b.add(in), 0.12);
				}
			}
		}
	}

	private void fittings(int tone) {
		int trim = shade(tone, 0.62F);
		// Hatch
		double w = Hull.HATCH_WIDTH;
		this.color = trim;
		this.box(-w, Hull.DECK, Hull.HATCH_AFT, w, Hull.HATCH_TOP, Hull.HATCH_FORE, 0, 49);
		this.color = shade(tone, 1);
		double top = Hull.HATCH_TOP + 0.004;
		float hv = this.ship.hold ? 144 : 168;
		this.quad(
			new Vec3(w - 0.08, top, Hull.HATCH_AFT + 0.08), new Vec3(-w + 0.08, top, Hull.HATCH_AFT + 0.08), new Vec3(-w + 0.08, top, Hull.HATCH_FORE - 0.08), new Vec3(w - 0.08, top, Hull.HATCH_FORE - 0.08), new Vec3(0, 1, 0),
			200, hv, 200 + 22, hv, 200 + 22, hv + 20, 200, hv + 20
		);

		// Wheel and its post
		this.color = trim;
		this.box(-0.14, Hull.DECK, Hull.WHEEL - 0.1, 0.14, Hull.DECK + 1.12, Hull.WHEEL + 0.18, 0, 49);
		this.box(-0.2, Hull.DECK + 1.12, Hull.WHEEL - 0.12, 0.2, Hull.DECK + 1.2, Hull.WHEEL + 0.22, 0, 49);
		this.color = shade(tone, 1.05F);
		double turned = Math.toRadians(this.ship.wheel);
		for (int face = -1; face <= 1; face += 2) {
			double z = Hull.WHEEL - 0.17 + face * 0.035;
			Vec3[] corner = new Vec3[4];
			for (int i = 0; i < 4; i++) {
				double angle = turned + Math.PI / 4 + i * Math.PI / 2;
				corner[i] = new Vec3(Math.cos(angle) * 0.83, Hull.DECK + 0.92 + Math.sin(angle) * 0.83, z);
			}
			this.quad(corner[0], corner[1], corner[2], corner[3], new Vec3(0, 0, face), 200, 48, 224, 48, 224, 72, 200, 72);
		}
		this.box(-0.07, Hull.DECK + 0.85, Hull.WHEEL - 0.24, 0.07, Hull.DECK + 0.99, Hull.WHEEL - 0.08, 0, 49);

		// Rudder
		this.color = shade(tone, 0.7F);
		double way = Math.toRadians(this.ship.wheel * -0.12);
		Vec3 aft = new Vec3(-Math.sin(way) * 0.5, 0, -Math.cos(way) * 0.5);
		this.plate(new Vec3(0, 0.75, Hull.STERN + 0.02), new Vec3(0, -Hull.DRAUGHT, Hull.STERN + 0.55), aft, 0.09);

		if (this.ship.lamp) {
			this.color = trim;
			double z = Hull.STERN + 0.05;
			double y = Hull.rail(Hull.STERN);
			this.beam(new Vec3(1.0, y - 0.1, z), new Vec3(1.0, y + 0.55, z - 0.12), 0.09);
			this.color = -1;
			this.bright = true;
			this.lantern(1.0, y + 0.55, z - 0.12);
			this.bright = false;
		}
	}

	private void lantern(double x, double y, double z) {
		double r = 0.17;
		double h = 0.4;
		for (int i = 0; i < 4; i++) {
			double nx = i == 0 ? 1 : i == 1 ? -1 : 0;
			double nz = i == 2 ? 1 : i == 3 ? -1 : 0;
			Vec3 mid = new Vec3(x + nx * r, y, z + nz * r);
			Vec3 along = new Vec3(nz * r, 0, nx * r);
			this.quad(mid.add(along).add(0, h, 0), mid.subtract(along).add(0, h, 0), mid.subtract(along), mid.add(along), new Vec3(nx, 0, nz), 232, 48, 238, 48, 238, 55, 232, 55);
		}
		this.quad(new Vec3(x - r, y + h, z - r), new Vec3(x + r, y + h, z - r), new Vec3(x + r, y + h, z + r), new Vec3(x - r, y + h, z + r), new Vec3(0, 1, 0), 240, 48, 246, 48, 246, 54, 240, 54);
		this.quad(new Vec3(x - r, y, z - r), new Vec3(x + r, y, z - r), new Vec3(x + r, y, z + r), new Vec3(x - r, y, z + r), new Vec3(0, -1, 0), 240, 48, 246, 48, 246, 54, 240, 54);
	}

	// ---- Mast and sails

	private void rig() {
		int spar = this.ship.sparTone;
		this.color = spar;
		double head = Mth.lerp(this.ship.mast, Hull.DECK + 1, 8.6);
		this.spar(new Vec3(0, Hull.DECK, Hull.MAST), new Vec3(0, head, Hull.MAST), 0.28);
		if (this.ship.mast < 1) {
			return;
		}

		this.spar(new Vec3(0, 8.6, Hull.MAST), new Vec3(0, MASTHEAD, Hull.MAST), 0.17);
		this.spar(new Vec3(0, Hull.rail(4.4) - 0.12, 4.3), SPRIT, 0.17);
		this.color = shade(spar, 0.6F);
		this.box(-0.2, 7.95, Hull.MAST - 0.2, 0.2, 8.1, Hull.MAST + 0.2, 0, 49);
		this.box(-0.11, MASTHEAD, Hull.MAST - 0.11, 0.11, MASTHEAD + 0.12, Hull.MAST + 0.11, 0, 49);

		double swing = Math.toRadians(this.ship.swing);
		Vec3 out = new Vec3(Math.sin(swing), 0, -Math.cos(swing));
		Vec3 lee = new Vec3(Math.cos(swing), 0, Math.sin(swing)).scale(this.ship.swing >= 0 ? 1 : -1);
		Vec3 mast = new Vec3(0, 0, Hull.MAST).add(out.scale(0.17));
		double hoisted = this.ship.hoisted;
		Vec3 tack = mast.add(0, BOOM, 0);
		Vec3 clew = tack.add(out.scale(BOOM_LENGTH));
		Vec3 throat = mast.add(0, BOOM + 0.32 + HOIST * hoisted, 0);
		double peakUp = 0.12 + 0.42 * hoisted;
		Vec3 peak = throat.add(out.scale(GAFF_LENGTH * Math.cos(peakUp))).add(0, GAFF_LENGTH * Math.sin(peakUp), 0);
		this.color = spar;
		this.spar(tack, clew.add(out.scale(0.25)), 0.15);
		this.spar(throat, peak.add(out.scale(0.12)), 0.13);

		// Rigging
		this.color = 0xFF6B5A45;
		Vec3 hounds = new Vec3(0, 8.0, Hull.MAST);
		for (int side = -1; side <= 1; side += 2) {
			for (double z : new double[] {Hull.MAST - 0.35, Hull.MAST + 0.35}) {
				this.rope(hounds, new Vec3(side * (Hull.beam(z) - 0.06), Hull.rail(z), z));
			}
			this.rope(hounds, new Vec3(side * 1.45, Hull.rail(-3.2), -4.4));
		}
		this.rope(new Vec3(0, MASTHEAD - 0.1, Hull.MAST), SPRIT);
		this.rope(new Vec3(0, MASTHEAD - 0.1, Hull.MAST), peak);
		this.rope(clew, new Vec3(0, Hull.rail(Hull.STERN), Hull.STERN + 0.1));

		if (this.ship.wool <= 0) {
			return;
		}

		int cloth = this.ship.sailTone;
		this.color = cloth;
		if (hoisted < 0.04 || this.ship.wool < 1) {
			// Gathered along the boom.
			double thick = 0.12 + 0.24 * this.ship.wool;
			Vec3 above = new Vec3(0, 0.14, 0);
			this.bundle(tack.add(above).add(out.scale(0.1)), clew.add(above).subtract(out.scale(0.5)), thick);
			if (this.ship.wool >= 1) {
				this.bundle(SPRIT.add(0, 0.1, -0.5), new Vec3(0, 2.25, 5.6), 0.2);
			}
		} else {
			this.sheet(tack.add(0, 0.09, 0), clew.add(0, 0.09, 0), peak, throat, lee, 0.85 * Math.min(1, hoisted * 1.6) * this.ship.belly, 0, 0);
		}

		double jib = Mth.clamp(hoisted * 2 - 1, 0, 1);
		if (this.ship.wool >= 1 && jib > 0.03) {
			Vec3 foot = SPRIT.add(0, 0.05, -0.15);
			Vec3 stay = new Vec3(0, MASTHEAD - 1.7, Hull.MAST + 0.7);
			Vec3 top = foot.lerp(stay, jib);
			double to = this.ship.swing >= 0 ? 1 : -1;
			Vec3 corner = new Vec3(to * Math.min(1.35, 0.25 + Math.abs(this.ship.swing) / 36), 2.5, 1.75);
			this.sheet(foot, corner, top, top, new Vec3(to, 0, 0.35).normalize(), 0.6 * this.ship.belly, 0, 1);
		}

		this.pennant();
	}

	/** A sail between four corners, filled by the wind. */
	private void sheet(Vec3 tack, Vec3 clew, Vec3 peak, Vec3 throat, Vec3 lee, double belly, int unused, int kind) {
		int n = 8;
		Vec3[][] at = new Vec3[n + 1][n + 1];
		for (int i = 0; i <= n; i++) {
			for (int j = 0; j <= n; j++) {
				double u = i / (double) n;
				double v = j / (double) n;
				Vec3 flat = tack.lerp(clew, u).lerp(throat.lerp(peak, u), v);
				double full = Math.pow(Math.sin(Math.PI * Math.pow(u, 0.8)), 0.8) * Math.pow(Math.sin(Math.PI * (0.12 + 0.8 * v)), 0.8);
				// Shakes along the after edge when she points too near the wind.
				double shake = this.ship.luff * Math.sin(this.ship.time * 0.9 - u * 7 + v * 3) * u * 0.16;
				at[i][j] = flat.add(lee.scale(belly * (Double.isNaN(full) ? 0 : full) + shake));
			}
		}

		float left = kind == 0 ? 0 : 96;
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				Vec3 a = at[i][j + 1];
				Vec3 b = at[i + 1][j + 1];
				Vec3 c = at[i + 1][j];
				Vec3 d = at[i][j];
				float u0 = left + i * 88F / n;
				float u1 = left + (i + 1) * 88F / n;
				float v0 = 112 + 88 - (j + 1) * 88F / n;
				float v1 = 112 + 88 - j * 88F / n;
				Vec3 normal = c.subtract(a).cross(b.subtract(d));
				normal = normal.lengthSqr() < 1.0E-8 ? lee : normal.normalize();
				// As if facing half to the sky.
				normal = normal.dot(lee) < 0 ? normal.scale(-1) : normal;
				normal = normal.scale(0.5).add(0, 0.75, 0).normalize();
				this.cloth(a, b, c, d, normal, u0, v0, u1, v1);
			}
		}
	}

	/** Shows which way the wind blows. */
	private void pennant() {
		this.color = this.ship.pennantTone;
		Vec3 wind = this.ship.wind;
		Vec3 across = new Vec3(-wind.z, 0, wind.x);
		Vec3 from = new Vec3(0, MASTHEAD - 0.05, Hull.MAST).add(wind.scale(0.1));
		int n = 6;
		Vec3 last = from;
		for (int i = 1; i <= n; i++) {
			double along = i / (double) n;
			double wave = Math.sin(this.ship.time * 0.35 - along * 6) * 0.16 * along;
			Vec3 next = from.add(wind.scale(1.7 * along)).add(across.scale(wave)).add(0, -0.12 * along * along, 0);
			double h0 = 0.2 * (1 - (along - 1.0 / n) * 0.8);
			double h1 = 0.2 * (1 - along * 0.8);
			Vec3 normal = across.scale(0.4).add(0, 0.8, 0).normalize();
			this.cloth(last.add(0, h0, 0), next.add(0, h1, 0), next.add(0, -h1, 0), last.add(0, -h0, 0), normal, 232 + (i - 1) * 3, 64, 232 + i * 3, 70);
			last = next;
		}
	}

	// ---- Shapes

	private void bundle(Vec3 from, Vec3 to, double thick) {
		Vec3 along = to.subtract(from);
		int n = 7;
		for (int i = 0; i < n; i++) {
			double fat = thick * (0.8 + 0.35 * Math.sin(Math.PI * (i + 0.5) / n));
			this.prism(from.add(along.scale(i / (double) n)), from.add(along.scale((i + 1) / (double) n)), fat, 8 + i * 9, 120, 9);
		}
	}

	private void spar(Vec3 from, Vec3 to, double thick) {
		this.prism(from, to, thick, 224, 80, Math.min(4, thick * PX));
	}

	private void rope(Vec3 from, Vec3 to) {
		this.prism(from, to, 0.035, 250, 80, 1);
	}

	/** A square timber, in the trim's planks. */
	private void beam(Vec3 from, Vec3 to, double thick) {
		this.prism(from, to, thick, 176, 0, thick * PX);
	}

	private void prism(Vec3 from, Vec3 to, double thick, double u, double v, double wide) {
		Vec3 along = to.subtract(from);
		double length = along.length();
		if (length < 1.0E-4) {
			return;
		}

		Vec3 way = along.scale(1 / length);
		Vec3 side = Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : way.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = side.cross(way).normalize();
		double r = thick / 2;
		Vec3[] round = {side.add(up).scale(r), up.subtract(side).scale(r), side.add(up).scale(-r), side.subtract(up).scale(r)};
		Vec3[] faces = {up, side.scale(-1), up.scale(-1), side};
		float u0 = (float) u;
		float u1 = (float) (u + wide);
		float tall = (float) Math.min(length * PX, 110);
		for (int i = 0; i < 4; i++) {
			Vec3 a = round[i];
			Vec3 b = round[(i + 1) % 4];
			this.quad(from.add(a), from.add(b), to.add(b), to.add(a), faces[i], u0, (float) v, u1, (float) v, u1, (float) v + tall, u0, (float) v + tall);
		}
		this.quad(from.add(round[0]), from.add(round[1]), from.add(round[2]), from.add(round[3]), way.scale(-1), u0, (float) v, u1, (float) v, u1, (float) v + 3, u0, (float) v + 3);
		this.quad(to.add(round[0]), to.add(round[1]), to.add(round[2]), to.add(round[3]), way, u0, (float) v, u1, (float) v, u1, (float) v + 3, u0, (float) v + 3);
	}

	private void plate(Vec3 top, Vec3 bottom, Vec3 aft, double thick) {
		Vec3 half = new Vec3(aft.z, 0, -aft.x).normalize().scale(thick / 2);
		for (int face = -1; face <= 1; face += 2) {
			Vec3 off = half.scale(face);
			this.quad(top.add(off), top.add(aft.scale(0.6)).add(off), bottom.add(aft).add(off), bottom.add(off), off.normalize(), 0, 28, 8, 28, 8, 48, 0, 48);
		}
		this.quad(top.add(aft.scale(0.6)).add(half), top.add(aft.scale(0.6)).subtract(half), bottom.add(aft).subtract(half), bottom.add(aft).add(half), aft.normalize(), 0, 28, 2, 28, 2, 48, 0, 48);
	}

	private void box(double x0, double y0, double z0, double x1, double y1, double z1, float u, float v) {
		float w = (float) (x1 - x0) * PX;
		float h = Math.min(5, (float) (y1 - y0) * PX);
		float d = (float) (z1 - z0) * PX;
		Vec3 a = new Vec3(x0, y0, z0), b = new Vec3(x1, y0, z0), c = new Vec3(x1, y0, z1), e = new Vec3(x0, y0, z1);
		Vec3 up = new Vec3(0, y1 - y0, 0);
		this.quad(a.add(up), b.add(up), b, a, new Vec3(0, 0, -1), u, v, u + w, v, u + w, v + h, u, v + h);
		this.quad(c.add(up), e.add(up), e, c, new Vec3(0, 0, 1), u, v, u + w, v, u + w, v + h, u, v + h);
		this.quad(e.add(up), a.add(up), a, e, new Vec3(-1, 0, 0), u, v, u + d, v, u + d, v + h, u, v + h);
		this.quad(b.add(up), c.add(up), c, b, new Vec3(1, 0, 0), u, v, u + d, v, u + d, v + h, u, v + h);
		float top = 48 + Math.min(d, 32);
		this.quad(a.add(up), b.add(up), c.add(up), e.add(up), new Vec3(0, 1, 0), u, 48, u + w, 48, u + w, top, u, top);
		this.quad(a, b, c, e, new Vec3(0, -1, 0), u, 48, u + w, 48, u + w, top, u, top);
	}

	/** Four corners, lit by which way they face. {@code out} says which of the two sides is the outside. */
	private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 out, float ua, float va, float ub, float vb, float uc, float vc, float ud, float vd) {
		Vec3 normal = c.subtract(a).cross(d.subtract(b));
		normal = normal.lengthSqr() < 1.0E-9 ? out : normal.normalize();
		// Only drawn from the front, which is where its corners run counterclockwise.
		if (normal.dot(out) >= 0) {
			this.vertex(a, ua, va, normal);
			this.vertex(b, ub, vb, normal);
			this.vertex(c, uc, vc, normal);
			this.vertex(d, ud, vd, normal);
		} else {
			normal = normal.scale(-1);
			this.vertex(a, ua, va, normal);
			this.vertex(d, ud, vd, normal);
			this.vertex(c, uc, vc, normal);
			this.vertex(b, ub, vb, normal);
		}
	}

	/** Thin enough for light to come through, so it is as bright from behind. */
	private void cloth(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, float u0, float v0, float u1, float v1) {
		this.vertex(a, u0, v0, normal);
		this.vertex(b, u1, v0, normal);
		this.vertex(c, u1, v1, normal);
		this.vertex(d, u0, v1, normal);
		this.vertex(d, u0, v1, normal);
		this.vertex(c, u1, v1, normal);
		this.vertex(b, u1, v0, normal);
		this.vertex(a, u0, v0, normal);
	}

	private void vertex(Vec3 at, float u, float v, Vec3 normal) {
		this.buffer.vertex(this.pose.pose(), (float) at.x, (float) at.y, (float) at.z)
			.color(0xFF000000 | this.color)
			.uv(u / SHEET, v / SHEET)
			.overlayCoords(OverlayTexture.NO_OVERLAY)
			.uv2(this.bright ? LightTexture.FULL_BRIGHT : this.ship.lamp ? lit(this.light, at) : this.light)
			.normal(this.pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
	}

	/** How light it is there on board, with the lantern burning at her stern. */
	static int lit(int light, Vec3 at) {
		int glow = (int) Math.round(13.5 - at.distanceTo(LAMP) * 1.7);
		return glow <= LightTexture.block(light) ? light : LightTexture.pack(glow, LightTexture.sky(light));
	}

	private static int shade(int color, float by) {
		return FastColor.ARGB32.color(255, channel(FastColor.ARGB32.red(color), by), channel(FastColor.ARGB32.green(color), by), channel(FastColor.ARGB32.blue(color), by));
	}

	private static int channel(int part, float by) {
		return Math.min(255, (int) (part * by));
	}
}
