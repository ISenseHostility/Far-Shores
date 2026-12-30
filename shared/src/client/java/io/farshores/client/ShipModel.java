package io.farshores.client;

import io.farshores.ship.Hull;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The shape of the ship as it is drawn: few and large faces, thick timbers, and a dark outline around every part.
 * Taken from the same lines she is walked on and runs aground by, and the same in every version of the game.
 */
final class ShipModel {
	/** The drawing is 256 across; one block of the ship is 16 of it. */
	static final float SHEET = 256;
	/** Where her lantern hangs. */
	static final Vec3 LAMP = new Vec3(1.0, 2.62, -5.2);
	private static final float PX = 16;

	/** Down her side: rail, deck, the hard turn at the waterline, keel. */
	private static final double[] NARROWS = {1, 0.98, 0.84, 0.16};
	private static final double[] RAKE_FORE = {0, 0.12, 0.55, 1.5};
	private static final double[] RAKE_AFT = {0, 0, 0.2, 0.75};
	private static final double TURN = 0.14;
	private static final double BOOM = 3.2;
	private static final double BOOM_LENGTH = 5.6;
	private static final double GAFF_LENGTH = 3.5;
	private static final double HOIST = 4.35;
	private static final double HOUNDS = 7.9;
	private static final double MASTHEAD = 9.6;
	private static final Vec3 SPRIT = new Vec3(0, 2.55, 7.1);

	/** Rows of the drawing, each 176 long and as high as its strip. */
	private static final int BULWARK = 0;
	private static final int SIDE = 16;
	private static final int BOTTOM = 32;
	private static final int TRIM = 48;
	private static final int SPAR = 56;
	private static final int DECK = 64;
	private static final int BUNDLE = 224;
	private static final int ROPE = 236;
	/** Facets along and up a sail. */
	private static final int FACETS = 3;
	private static final float CLOTH = 90;

	/** Takes the corners, four to a face. */
	interface Pen {
		void corner(Vec3 at, int color, float u, float v, Vec3 normal, boolean bright);
	}

	/** Everything about her that changes how she looks. */
	static final class Look {
		float planked;
		float mast;
		float wool;
		int hullTone = -1;
		int sparTone = -1;
		int sailTone = -1;
		int pennantTone = -1;
		boolean hold;
		boolean lamp;
		float hoisted;
		float swing;
		float wheel;
		float belly;
		float luff;
		float time;
		Vec3 wind = new Vec3(0, 0, 1);
		/** How wide her outline is, in blocks. */
		double ink = 0.03;

		/** Wider from far away, so that it does not drop between the screen's pixels. */
		void seenFrom(double distance) {
			this.ink = clamp(distance * 0.0022, 0.03, 0.13);
		}
	}

	private final Look look;
	private final Pen pen;
	private int color = -1;
	private int outline = -1;
	private boolean bright;

	ShipModel(Look look, Pen pen) {
		this.look = look;
		this.pen = pen;
	}

	void draw() {
		int hull = this.look.hullTone;
		boolean decked = this.look.planked >= 1;
		this.outline = ink(hull);
		this.frames(hull, decked);
		this.sides(hull, decked);
		if (this.look.planked >= 0.8F) {
			this.deck(hull);
		}
		if (!decked) {
			return;
		}

		this.rails(hull);
		this.fittings(hull);
		if (this.look.mast > 0) {
			this.outline = ink(this.look.sparTone);
			this.rig();
		}
	}

	// ---- Hull

	private static double clamp(double value, double low, double high) {
		return Math.max(low, Math.min(high, value));
	}

	/** A corner of her outside. */
	private static Vec3 skin(int level, double z, int side) {
		double y = switch (level) {
			case 0 -> Hull.rail(z);
			case 1 -> Hull.DECK;
			case 2 -> TURN;
			default -> -Hull.DRAUGHT;
		};
		double fore = clamp((z - 3.8) / (Hull.STEM - 3.8), 0, 1);
		double aft = clamp((-3.45 - z) / (-3.45 - Hull.STERN), 0, 1);
		return new Vec3(side * Hull.beam(z) * NARROWS[level], y, z - RAKE_FORE[level] * fore + RAKE_AFT[level] * aft);
	}

	private static float u(double z) {
		return (float) ((z - Hull.STERN) * PX);
	}

	private void sides(int tone, boolean decked) {
		// From the keel up, as they are built.
		float[] from = {0.7F, 0.35F, 0};
		int[] rows = {BULWARK, SIDE, BOTTOM};
		double[] lines = Hull.STATIONS;
		for (int level = 2; level >= 0; level--) {
			if (this.look.planked <= from[level]) {
				continue;
			}

			int row = rows[level];
			this.color = level == 2 ? shade(tone, 0.66F) : level == 1 ? shade(tone, 1.16F) : shade(tone, 1.25F);
			for (int i = 1; i < lines.length; i++) {
				for (int side = -1; side <= 1; side += 2) {
					Vec3 a = skin(level, lines[i - 1], side);
					Vec3 b = skin(level, lines[i], side);
					Vec3 c = skin(level + 1, lines[i], side);
					Vec3 d = skin(level + 1, lines[i - 1], side);
					Vec3 out = new Vec3(side, 0, 0);
					this.quad(a, b, c, d, out, u(lines[i - 1]), row, u(lines[i]), row, u(lines[i]), row + 16, u(lines[i - 1]), row + 16);
					if (!decked) {
						int outside = this.color;
						this.color = shade(outside, 0.66F);
						this.quad(a, b, c, d, out.scale(-1), u(lines[i - 1]), row, u(lines[i]), row, u(lines[i]), row + 16, u(lines[i - 1]), row + 16);
						this.color = outside;
					}
				}
			}

			Vec3 a = skin(level, Hull.STERN, 1);
			Vec3 b = skin(level, Hull.STERN, -1);
			Vec3 c = skin(level + 1, Hull.STERN, -1);
			Vec3 d = skin(level + 1, Hull.STERN, 1);
			float middle = 222;
			float top = 96 + (level == 0 ? 0 : level == 1 ? 15 : 28);
			float bottom = top + (level == 0 ? 15 : 13);
			float wide = (float) (a.x * PX);
			float narrow = (float) (d.x * PX);
			this.color = level == 2 ? this.color : shade(tone, 1.2F);
			this.quad(a, b, c, d, new Vec3(0, 0, -1), middle - wide, top, middle + wide, top, middle + narrow, bottom, middle - narrow, bottom);
		}

		if (decked) {
			this.outlineHull(lines);
		}
	}

	private void outlineHull(double[] lines) {
		double w = this.look.ink;
		int last = lines.length - 1;
		for (int side = -1; side <= 1; side += 2) {
			for (int level = 0; level < 3; level++) {
				for (int i = 1; i <= last; i++) {
					this.shadow(swell(level, lines[i - 1], side, w), swell(level, lines[i], side, w), swell(level + 1, lines[i], side, w), swell(level + 1, lines[i - 1], side, w), new Vec3(side, 0, 0));
				}
			}
		}
		for (int i = 1; i <= last; i++) {
			this.shadow(swell(3, lines[i - 1], -1, w), swell(3, lines[i], -1, w), swell(3, lines[i], 1, w), swell(3, lines[i - 1], 1, w), new Vec3(0, -1, 0));
		}
		for (int level = 0; level < 3; level++) {
			this.shadow(swell(level, Hull.STERN, -1, w), swell(level, Hull.STERN, 1, w), swell(level + 1, Hull.STERN, 1, w), swell(level + 1, Hull.STERN, -1, w), new Vec3(0, 0, -1));
		}
	}

	private static Vec3 swell(int level, double z, int side, double by) {
		return skin(level, z, side).add(side * by, level == 3 ? -by : 0, z <= Hull.STERN ? -by : 0);
	}

	private void deck(int tone) {
		this.color = shade(tone, 1.1F);
		double[] lines = Hull.STATIONS;
		for (int i = 1; i < lines.length; i++) {
			double z0 = Math.max(lines[i - 1], Hull.STERN + Hull.RAIL);
			double z1 = lines[i];
			double x0 = Math.max(0, Hull.beam(z0) - Hull.RAIL);
			double x1 = Math.max(0, Hull.beam(z1) - Hull.RAIL);
			float v = DECK + 28;
			this.quad(
				new Vec3(x0, Hull.DECK, z0), new Vec3(-x0, Hull.DECK, z0), new Vec3(-x1, Hull.DECK, z1), new Vec3(x1, Hull.DECK, z1), new Vec3(0, 1, 0),
				u(z0), v + (float) x0 * PX, u(z0), v - (float) x0 * PX, u(z1), v - (float) x1 * PX, u(z1), v + (float) x1 * PX
			);
		}
	}

	private void rails(int tone) {
		int trim = shade(tone, 0.68F);
		double[] lines = Hull.STATIONS;
		for (int side = -1; side <= 1; side += 2) {
			Vec3[][] cap = new Vec3[lines.length][];
			Vec3[][] wale = new Vec3[lines.length][];
			for (int i = 0; i < lines.length; i++) {
				double z = lines[i];
				double top = Hull.rail(z) + 0.01;
				double out = side * (Hull.beam(z) + 0.07);
				double in = side * Math.max(0, Hull.beam(z) - Hull.RAIL - 0.04);
				cap[i] = new Vec3[] {new Vec3(out, top, z), new Vec3(in, top, z), new Vec3(in, top - 0.17, z), new Vec3(out, top - 0.17, z)};
				Vec3 along = skin(1, z, side);
				Vec3 far = along.add(side * 0.1, 0, 0);
				Vec3 near = along.add(-side * 0.04, 0, 0);
				wale[i] = new Vec3[] {far.add(0, 0.1, 0), near.add(0, 0.1, 0), near.add(0, -0.12, 0), far.add(0, -0.12, 0)};
				if (i > 0) {
					double z0 = lines[i - 1];
					double in0 = side * Math.max(0, Hull.beam(z0) - Hull.RAIL);
					double in1 = side * Math.max(0, Hull.beam(z) - Hull.RAIL);
					this.color = shade(tone, 1.12F);
					this.quad(new Vec3(in0, Hull.rail(z0), z0), new Vec3(in1, Hull.rail(z), z), new Vec3(in1, Hull.DECK, z), new Vec3(in0, Hull.DECK, z0), new Vec3(-side, 0, 0), u(z0), BULWARK, u(z), BULWARK, u(z), BULWARK + 16, u(z0), BULWARK + 16);
				}
			}
			this.color = trim;
			this.loft(cap, TRIM, 0, true);
			this.loft(wale, TRIM, 0, true);
			// Knees that hold her sides up
			this.color = shade(tone, 0.72F);
			for (double z : new double[] {-2.55, -0.95, 0.65, 2.25, 3.55}) {
				double x = Hull.beam(z) - Hull.RAIL;
				this.box(side * (x - 0.13), Hull.DECK, z - 0.11, side * (x + 0.05), Hull.rail(z) - 0.12, z + 0.11, TRIM, 40, true);
			}
		}

		double z = Hull.STERN;
		double beam = Hull.beam(z);
		double rail = Hull.rail(z);
		double in = z + Hull.RAIL;
		this.color = shade(tone, 1.12F);
		this.quad(new Vec3(beam, rail, in), new Vec3(-beam, rail, in), new Vec3(-beam, Hull.DECK, in), new Vec3(beam, Hull.DECK, in), new Vec3(0, 0, 1), 60, BULWARK, 60 + (float) beam * 32, BULWARK, 60 + (float) beam * 32, BULWARK + 16, 60, BULWARK + 16);
		this.color = trim;
		this.box(-beam - 0.1, rail - 0.17, z - 0.08, beam + 0.1, rail + 0.02, in + 0.04, TRIM, 20, true);
		this.box(-beam - 0.09, Hull.DECK - 0.13, z - 0.09, beam + 0.09, Hull.DECK + 0.11, z + 0.02, TRIM, 90, true);
		// Stem
		this.timber(new Vec3(0, -Hull.DRAUGHT - 0.08, 3.86), new Vec3(0, TURN, 4.86), 0.3, 0.3, 0);
		this.timber(new Vec3(0, TURN - 0.06, 4.83), new Vec3(0, Hull.DECK, 5.3), 0.31, 0.31, 30);
		this.timber(new Vec3(0, Hull.DECK - 0.1, 5.28), new Vec3(0, Hull.rail(Hull.STEM) + 0.3, 5.47), 0.32, 0.36, 60);
	}

	/** Keel, posts and ribs: all there is at first, and hidden by the planks at last. */
	private void frames(int tone, boolean decked) {
		this.color = decked ? shade(tone, 0.5F) : shade(this.look.planked > 0 ? tone : 0xFFA88A5C, 0.74F);
		if (!decked) {
			this.outline = ink(this.look.planked > 0 ? tone : 0xFFA88A5C);
		}
		this.timber(new Vec3(0, -Hull.DRAUGHT - 0.08, -4.3), new Vec3(0, -Hull.DRAUGHT - 0.08, 4.0), 0.28, 0.28, 0);
		if (decked) {
			return;
		}

		this.timber(new Vec3(0, -Hull.DRAUGHT, -4.4), new Vec3(0, Hull.DECK + 0.3, -5.15), 0.28, 0.28, 0);
		this.timber(new Vec3(0, -Hull.DRAUGHT, 3.9), new Vec3(0, TURN, 4.86), 0.28, 0.28, 0);
		this.timber(new Vec3(0, TURN - 0.06, 4.83), new Vec3(0, Hull.DECK + 1.3, 5.42), 0.28, 0.3, 30);
		for (int rib = 0; rib < 7; rib++) {
			double z = -4.25 + rib * 1.35;
			for (int side = -1; side <= 1; side += 2) {
				for (int level = 0; level < 3; level++) {
					Vec3 in = new Vec3(-side * 0.12, 0, 0);
					this.timber(skin(level, z, side).add(in), skin(level + 1, z, side).add(in), 0.2, 0.2, rib * 20 + level * 7);
				}
			}
		}
	}

	private void fittings(int tone) {
		int trim = shade(tone, 0.68F);
		// Hatch
		double w = Hull.HATCH_WIDTH;
		this.color = trim;
		this.box(-w, Hull.DECK, Hull.HATCH_AFT, w, Hull.HATCH_TOP, Hull.HATCH_FORE, TRIM, 0, true);
		this.color = tone;
		double top = Hull.HATCH_TOP + 0.005;
		float hv = this.look.hold ? 0 : 24;
		this.quad(
			new Vec3(w - 0.09, top, Hull.HATCH_AFT + 0.09), new Vec3(-w + 0.09, top, Hull.HATCH_AFT + 0.09), new Vec3(-w + 0.09, top, Hull.HATCH_FORE - 0.09), new Vec3(w - 0.09, top, Hull.HATCH_FORE - 0.09), new Vec3(0, 1, 0),
			180, hv, 180 + 20, hv, 180 + 20, hv + 18, 180, hv + 18
		);

		this.wheel(tone, trim);

		// Rudder
		this.color = shade(tone, 0.55F);
		double way = Math.toRadians(this.look.wheel * -0.12);
		Vec3 aft = new Vec3(-Math.sin(way), 0, -Math.cos(way));
		Vec3 half = new Vec3(aft.z, 0, -aft.x).scale(0.09);
		Vec3 head = new Vec3(0, 0.72, Hull.STERN + 0.02);
		Vec3 heel = new Vec3(0, -Hull.DRAUGHT - 0.1, Hull.STERN + 0.62);
		this.loft(new Vec3[][] {
			{head.add(half), head.subtract(half), head.add(aft.scale(0.3)).subtract(half), head.add(aft.scale(0.3)).add(half)},
			{heel.add(half), heel.subtract(half), heel.add(aft.scale(0.62)).subtract(half), heel.add(aft.scale(0.62)).add(half)}
		}, TRIM, 10, true);

		if (this.look.lamp) {
			double x = LAMP.x;
			double z = LAMP.z;
			double y = Hull.rail(Hull.STERN);
			this.color = trim;
			this.timber(new Vec3(x, y - 0.1, z + 0.08), new Vec3(x, y + 0.5, z), 0.13, 0.13, 100);
			int wood = this.outline;
			this.outline = 0xFF16130F;
			this.color = 0xFF6E6A64;
			this.box(x - 0.2, y + 0.46, z - 0.2, x + 0.2, y + 0.55, z + 0.2, TRIM, 0, true);
			this.color = -1;
			this.bright = true;
			this.lantern(x, y + 0.55, z);
			this.bright = false;
			this.color = 0xFF6E6A64;
			this.loft(new Vec3[][] {square(x, y + 0.9, z, 0.22), square(x, y + 1.0, z, 0.22), square(x, y + 1.13, z, 0.08)}, TRIM, 0, true);
			this.outline = wood;
		}
	}

	private static Vec3[] square(double x, double y, double z, double r) {
		return new Vec3[] {new Vec3(x - r, y, z - r), new Vec3(x + r, y, z - r), new Vec3(x + r, y, z + r), new Vec3(x - r, y, z + r)};
	}

	private void lantern(double x, double y, double z) {
		double r = 0.17;
		double h = 0.35;
		Vec3[] low = square(x, y, z, r);
		Vec3 up = new Vec3(0, h, 0);
		for (int i = 0; i < 4; i++) {
			Vec3 a = low[i];
			Vec3 b = low[(i + 1) % 4];
			this.quad(a.add(up), b.add(up), b, a, a.add(b).scale(0.5).subtract(x, y, z), 208, 0, 214, 0, 214, 6, 208, 6);
		}
	}

	/** Eight sides to the rim, eight handles, and a post to hold it. */
	private void wheel(int tone, int trim) {
		this.color = trim;
		double z = Hull.WHEEL;
		this.loft(new Vec3[][] {square(0, Hull.DECK, z + 0.08, 0.2), square(0, Hull.DECK + 0.2, z + 0.08, 0.15), square(0, Hull.DECK + 0.98, z + 0.08, 0.13)}, TRIM, 0, true);
		this.box(-0.2, Hull.DECK + 0.96, z - 0.1, 0.2, Hull.DECK + 1.07, z + 0.26, TRIM, 60, true);

		double turned = Math.toRadians(this.look.wheel);
		Vec3 hub = new Vec3(0, Hull.DECK + 0.78, z - 0.15);
		Vec3 axle = new Vec3(0, 0, 1);
		double line = this.look.ink;
		this.look.ink = line * 0.6;
		this.color = shade(tone, 0.8F);
		for (int i = 0; i < 4; i++) {
			Vec3 way = spoke(turned + i * Math.PI / 4);
			double thick = i % 2 == 0 ? 0.08 : 0.07;
			this.bar(hub.subtract(way.scale(0.66)), hub.add(way.scale(0.66)), thick, axle, thick, 20 * i);
		}
		this.color = shade(tone, 1.05F);
		Vec3[][] rim = new Vec3[9][];
		for (int i = 0; i <= 8; i++) {
			Vec3 way = spoke(turned + Math.PI / 8 + i * Math.PI / 4);
			Vec3 deep = new Vec3(0, 0, 0.065);
			rim[i] = new Vec3[] {hub.add(way.scale(0.52)).add(deep), hub.add(way.scale(0.52)).subtract(deep), hub.add(way.scale(0.39)).subtract(deep), hub.add(way.scale(0.39)).add(deep)};
		}
		this.loft(rim, TRIM, 0, true);
		this.look.ink = line;
		this.color = trim;
		this.box(-0.1, hub.y - 0.1, hub.z - 0.1, 0.1, hub.y + 0.1, z, TRIM, 0, true);
	}

	private static Vec3 spoke(double angle) {
		return new Vec3(Math.cos(angle), Math.sin(angle), 0);
	}

	// ---- Mast and sails

	private void rig() {
		int spar = this.look.sparTone;
		this.color = spar;
		if (this.look.mast < 1) {
			double head = Mth.lerp(this.look.mast, Hull.DECK + 1, HOUNDS);
			this.spar(new Vec3(0, Hull.DECK, Hull.MAST), new Vec3(0, head, Hull.MAST), 0.38, 0.34);
			return;
		}

		this.loft(new Vec3[][] {square(0, Hull.DECK, Hull.MAST, 0.19), square(0, HOUNDS, Hull.MAST, 0.16), square(0, HOUNDS + 0.01, Hull.MAST, 0.12), square(0, MASTHEAD, Hull.MAST, 0.09)}, SPAR, 0, true);
		this.spar(new Vec3(0, Hull.rail(4.4) - 0.1, 4.2), SPRIT, 0.3, 0.2);
		this.color = shade(spar, 0.55F);
		this.box(-0.27, Hull.DECK, Hull.MAST - 0.27, 0.27, Hull.DECK + 0.16, Hull.MAST + 0.27, TRIM, 0, true);
		this.box(-0.24, HOUNDS - 0.16, Hull.MAST - 0.24, 0.24, HOUNDS + 0.04, Hull.MAST + 0.24, TRIM, 30, true);
		this.box(-0.14, MASTHEAD, Hull.MAST - 0.14, 0.14, MASTHEAD + 0.18, Hull.MAST + 0.14, TRIM, 50, true);

		double swing = Math.toRadians(this.look.swing);
		Vec3 out = new Vec3(Math.sin(swing), 0, -Math.cos(swing));
		Vec3 lee = new Vec3(Math.cos(swing), 0, Math.sin(swing)).scale(this.look.swing >= 0 ? 1 : -1);
		Vec3 mast = new Vec3(0, 0, Hull.MAST).add(out.scale(0.26));
		double hoisted = this.look.hoisted;
		Vec3 tack = mast.add(0, BOOM, 0);
		Vec3 clew = tack.add(out.scale(BOOM_LENGTH));
		Vec3 throat = mast.add(0, BOOM + 0.36 + HOIST * hoisted, 0);
		double peakUp = 0.12 + 0.42 * hoisted;
		Vec3 peak = throat.add(out.scale(GAFF_LENGTH * Math.cos(peakUp))).add(0, GAFF_LENGTH * Math.sin(peakUp), 0);
		this.color = spar;
		this.spar(tack.subtract(out.scale(0.12)), clew.add(out.scale(0.3)), 0.25, 0.2);
		this.spar(throat.subtract(out.scale(0.12)), peak.add(out.scale(0.2)), 0.22, 0.16);

		// Rigging
		this.color = 0xFF4A3A2C;
		Vec3 hounds = new Vec3(0, HOUNDS - 0.1, Hull.MAST);
		for (int side = -1; side <= 1; side += 2) {
			for (double z : new double[] {Hull.MAST - 0.3, Hull.MAST + 0.5}) {
				this.rope(hounds, new Vec3(side * (Hull.beam(z) - 0.1), Hull.rail(z), z));
			}
		}
		this.rope(new Vec3(0, MASTHEAD - 0.05, Hull.MAST), SPRIT);
		this.rope(new Vec3(0, MASTHEAD - 0.05, Hull.MAST), peak);
		this.rope(clew, new Vec3(0, Hull.rail(Hull.STERN), Hull.STERN + 0.1));

		if (this.look.wool <= 0) {
			return;
		}

		int cloth = this.look.sailTone;
		this.outline = ink(cloth);
		if (hoisted < 0.04 || this.look.wool < 1) {
			// Gathered along the boom.
			this.color = cloth;
			double thick = 0.16 + 0.3 * this.look.wool;
			Vec3 above = new Vec3(0, 0.12 + thick * 0.3, 0);
			this.bundle(tack.add(above).add(out.scale(0.1)), clew.add(above).subtract(out.scale(0.5)), thick);
			if (this.look.wool >= 1) {
				this.bundle(SPRIT.add(0, 0.14, -0.5), new Vec3(0, 2.3, 5.75), 0.26);
			}
		} else {
			this.sheet(tack.add(0, 0.13, 0), clew.add(0, 0.13, 0), peak.add(0, -0.08, 0), throat.add(0, -0.08, 0), lee, 0.95 * Math.min(1, hoisted * 1.6) * this.look.belly, 0);
		}

		double jib = clamp(hoisted * 2 - 1, 0, 1);
		if (this.look.wool >= 1 && jib > 0.03) {
			Vec3 foot = SPRIT.add(0, 0.12, -0.2);
			Vec3 stay = new Vec3(0, MASTHEAD - 1.8, Hull.MAST + 0.75);
			Vec3 top = foot.lerp(stay, jib);
			double to = this.look.swing >= 0 ? 1 : -1;
			Vec3 corner = new Vec3(to * Math.min(1.35, 0.25 + Math.abs(this.look.swing) / 36), 2.5, 1.75);
			this.sheet(foot, corner, top, top, new Vec3(to, 0, 0.35).normalize(), 0.7 * this.look.belly, 96);
		}

		this.pennant();
	}

	/** A sail between four corners, filled by the wind. */
	private void sheet(Vec3 tack, Vec3 clew, Vec3 peak, Vec3 throat, Vec3 lee, double belly, float left) {
		int n = FACETS;
		Vec3[][] at = new Vec3[n + 1][n + 1];
		for (int i = 0; i <= n; i++) {
			for (int j = 0; j <= n; j++) {
				double u = i / (double) n;
				double v = j / (double) n;
				Vec3 flat = tack.lerp(clew, u).lerp(throat.lerp(peak, u), v);
				double full = i == 0 || i == n ? 0.12 * Math.sin(Math.PI * v) * (i == n ? 1 : 0) : (i == 1 ? 1 : 0.86) * (j == 0 ? 0.34 : j == n ? 0.22 : j == 1 ? 1 : 0.86);
				// Shakes along the after edge when she points too near the wind.
				double shake = this.look.luff * Math.sin(this.look.time * 0.9 - u * 7 + v * 3) * u * 0.2;
				at[i][j] = flat.add(lee.scale(belly * full + shake));
			}
		}

		int cloth = this.look.sailTone;
		float step = CLOTH / n;
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				float u0 = left + i * step;
				float u1 = u0 + step;
				float v1 = 128 + CLOTH - j * step;
				float v0 = v1 - step;
				Vec3 a = at[i][j + 1];
				Vec3 b = at[i + 1][j + 1];
				Vec3 c = at[i + 1][j];
				Vec3 d = at[i][j];
				// Folded along whichever way makes the crease run up to the head of the sail.
				if ((i + j) % 2 == 0) {
					this.facet(cloth, lee, a, u0, v0, b, u1, v0, d, u0, v1);
					this.facet(cloth, lee, b, u1, v0, c, u1, v1, d, u0, v1);
				} else {
					this.facet(cloth, lee, a, u0, v0, b, u1, v0, c, u1, v1);
					this.facet(cloth, lee, a, u0, v0, c, u1, v1, d, u0, v1);
				}
			}
		}

		// The rope sewn around her edge
		this.color = shade(cloth, 0.3F);
		double thick = 0.05 + this.look.ink * 0.6;
		for (int i = 0; i < n; i++) {
			this.cord(at[i][0], at[i + 1][0], thick);
			this.cord(at[i][n], at[i + 1][n], thick);
			this.cord(at[0][i], at[0][i + 1], thick);
			this.cord(at[n][i], at[n][i + 1], thick);
		}
	}

	/** One flat piece of a sail, seen from both sides, and lighter or darker by which way it leans. */
	private void facet(int cloth, Vec3 lee, Vec3 a, float ua, float va, Vec3 b, float ub, float vb, Vec3 c, float uc, float vc) {
		Vec3 normal = b.subtract(a).cross(c.subtract(a));
		if (normal.lengthSqr() < 1.0E-8) {
			return;
		}

		normal = normal.normalize();
		normal = normal.dot(lee) < 0 ? normal.scale(-1) : normal;
		double along = normal.x * lee.z - normal.z * lee.x;
		this.color = shade(cloth, (float) clamp(0.92 + normal.y * 0.7 + along * 0.4, 0.62, 1.08));
		// As if facing half to the sky.
		Vec3 lit = normal.scale(0.4).add(0, 0.8, 0).normalize();
		this.corner(a, ua, va, lit);
		this.corner(b, ub, vb, lit);
		this.corner(c, uc, vc, lit);
		this.corner(c, uc, vc, lit);
		this.corner(c, uc, vc, lit);
		this.corner(b, ub, vb, lit);
		this.corner(a, ua, va, lit);
		this.corner(a, ua, va, lit);
	}

	/** Shows which way the wind blows. */
	private void pennant() {
		Vec3 wind = this.look.wind;
		Vec3 across = new Vec3(-wind.z, 0, wind.x);
		Vec3 from = new Vec3(0, MASTHEAD - 0.2, Hull.MAST).add(wind.scale(0.1));
		int n = 3;
		Vec3 last = from;
		for (int i = 1; i <= n; i++) {
			double along = i / (double) n;
			double wave = Math.sin(this.look.time * 0.35 - along * 5) * 0.24 * along;
			Vec3 next = from.add(wind.scale(1.9 * along)).add(across.scale(wave)).add(0, -0.12 * along * along, 0);
			double h0 = 0.28 * (1 - (along - 1.0 / n) * 0.75);
			double h1 = 0.28 * (1 - along * 0.75);
			float u0 = 208 + (i - 1) * 10;
			float v0 = 12;
			this.facet(this.look.pennantTone, across, last.add(0, h0, 0), u0, v0, next.add(0, h1, 0), u0 + 10, v0, last.add(0, -h0, 0), u0, v0 + 9);
			this.facet(this.look.pennantTone, across, next.add(0, h1, 0), u0 + 10, v0, next.add(0, -h1, 0), u0 + 10, v0 + 9, last.add(0, -h0, 0), u0, v0 + 9);
			last = next;
		}
	}

	// ---- Shapes

	private void bundle(Vec3 from, Vec3 to, double thick) {
		double[] fat = {0.7, 1.12, 0.94, 1.1, 0.72};
		Vec3[][] sections = new Vec3[fat.length][];
		for (int i = 0; i < fat.length; i++) {
			sections[i] = section(from.lerp(to, i / (fat.length - 1.0)), to.subtract(from).normalize(), new Vec3(0, 1, 0), thick * fat[i], thick * fat[i]);
		}
		this.loft(sections, BUNDLE, 0, true);
	}

	private void spar(Vec3 from, Vec3 to, double thick, double thin) {
		Vec3 way = to.subtract(from).normalize();
		Vec3 up = Math.abs(way.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
		this.loft(new Vec3[][] {section(from, way, up, thick, thick), section(to, way, up, thin, thin)}, SPAR, 0, true);
	}

	/** A square timber, in the trim's wood. */
	private void timber(Vec3 from, Vec3 to, double thick, double end, int u) {
		Vec3 way = to.subtract(from).normalize();
		Vec3 up = Math.abs(way.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
		this.loft(new Vec3[][] {section(from, way, up, thick, thick), section(to, way, up, end, end)}, TRIM, u, true);
	}

	private void bar(Vec3 from, Vec3 to, double wide, Vec3 up, double high, int u) {
		Vec3 way = to.subtract(from).normalize();
		this.loft(new Vec3[][] {section(from, way, up, wide, high), section(to, way, up, wide, high)}, TRIM, u, true);
	}

	private void rope(Vec3 from, Vec3 to) {
		this.cord(from, to, 0.05 + this.look.ink * 0.5);
	}

	private void cord(Vec3 from, Vec3 to, double thick) {
		Vec3 along = to.subtract(from);
		if (along.lengthSqr() < 1.0E-4) {
			return;
		}
		Vec3 way = along.normalize();
		Vec3 up = Math.abs(way.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
		this.loft(new Vec3[][] {section(from, way, up, thick, thick), section(to, way, up, thick, thick)}, ROPE, 0, false);
	}

	/** The four corners of a timber cut across. */
	private static Vec3[] section(Vec3 at, Vec3 way, Vec3 up, double wide, double high) {
		Vec3 side = way.cross(up).normalize().scale(wide / 2);
		Vec3 top = side.cross(way).normalize().scale(high / 2);
		return new Vec3[] {at.add(side).add(top), at.subtract(side).add(top), at.subtract(side).subtract(top), at.add(side).subtract(top)};
	}

	private void box(double x0, double y0, double z0, double x1, double y1, double z1, int row, int u, boolean inked) {
		double w = Math.abs(x1 - x0);
		double h = Math.abs(y1 - y0);
		double d = Math.abs(z1 - z0);
		Vec3 a = new Vec3(x0, y0, z0);
		Vec3 x = new Vec3(x1 - x0, 0, 0);
		Vec3 y = new Vec3(0, y1 - y0, 0);
		Vec3 z = new Vec3(0, 0, z1 - z0);
		// Along its longest side, as wood is cut.
		Vec3 way = w >= h && w >= d ? x : h >= d ? y : z;
		Vec3 one = way == x ? y : x;
		Vec3 two = way == z ? y : z;
		Vec3[] near = {a, a.add(one), a.add(one).add(two), a.add(two)};
		Vec3[] far = new Vec3[4];
		for (int i = 0; i < 4; i++) {
			far[i] = near[i].add(way);
		}
		this.loft(new Vec3[][] {near, far}, row, u, inked);
	}

	/** A timber through any number of cuts, closed at both ends, with its outline. */
	private void loft(Vec3[][] cuts, int row, int start, boolean inked) {
		int last = cuts.length - 1;
		int high = row == BUNDLE ? 12 : row == ROPE ? 2 : 8;
		float u = start;
		for (int i = 0; i < last; i++) {
			Vec3 middle = middle(cuts[i]);
			float next = u + (float) (middle.distanceTo(middle(cuts[i + 1])) * PX);
			if (next > 176) {
				next -= u;
				u = 0;
			}
			for (int k = 0; k < 4; k++) {
				Vec3 a = cuts[i][k];
				Vec3 b = cuts[i][(k + 1) % 4];
				Vec3 c = cuts[i + 1][(k + 1) % 4];
				Vec3 d = cuts[i + 1][k];
				float across = (float) Math.max(1, Math.min(high, Math.max(a.distanceTo(b), c.distanceTo(d)) * PX));
				Vec3 out = a.add(b).scale(0.5).subtract(middle);
				this.quad(a, b, c, d, out, u, row, u, row + across, next, row + across, next, row);
			}
			u = next;
		}
		boolean ring = cuts[0][0].distanceToSqr(cuts[last][0]) < 1.0E-6;
		if (row != ROPE && !ring) {
			this.end(cuts[0], cuts[1], row);
			this.end(cuts[last], cuts[last - 1], row);
		}
		if (!inked) {
			return;
		}

		Vec3[][] wide = new Vec3[cuts.length][4];
		for (int i = 0; i <= last; i++) {
			Vec3 beyond = ring ? Vec3.ZERO : i == 0 ? middle(cuts[0]).subtract(middle(cuts[1])).normalize() : i == last ? middle(cuts[last]).subtract(middle(cuts[last - 1])).normalize() : Vec3.ZERO;
			for (int k = 0; k < 4; k++) {
				Vec3 at = cuts[i][k];
				Vec3 away = at.subtract(cuts[i][(k + 1) % 4]).normalize().add(at.subtract(cuts[i][(k + 3) % 4]).normalize()).add(beyond);
				wide[i][k] = at.add(away.scale(this.look.ink));
			}
		}
		for (int i = 0; i < last; i++) {
			Vec3 middle = middle(cuts[i]);
			for (int k = 0; k < 4; k++) {
				Vec3 out = cuts[i][k].add(cuts[i][(k + 1) % 4]).scale(0.5).subtract(middle);
				this.shadow(wide[i][k], wide[i][(k + 1) % 4], wide[i + 1][(k + 1) % 4], wide[i + 1][k], out);
			}
		}
		if (ring) {
			return;
		}
		this.shadow(wide[0][0], wide[0][1], wide[0][2], wide[0][3], middle(cuts[0]).subtract(middle(cuts[1])));
		this.shadow(wide[last][0], wide[last][1], wide[last][2], wide[last][3], middle(cuts[last]).subtract(middle(cuts[last - 1])));
	}

	private static Vec3 middle(Vec3[] cut) {
		return cut[0].add(cut[1]).add(cut[2]).add(cut[3]).scale(0.25);
	}

	private void end(Vec3[] cut, Vec3[] next, int row) {
		float w = (float) Math.min(8, cut[0].distanceTo(cut[1]) * PX);
		float h = (float) Math.min(8, cut[1].distanceTo(cut[2]) * PX);
		float u = row == BUNDLE ? 0 : 208;
		float v = row == BUNDLE ? BUNDLE : 24;
		this.quad(cut[0], cut[1], cut[2], cut[3], middle(cut).subtract(middle(next)), u, v, u + w, v, u + w, v + h, u, v + h);
	}

	/** A face of the outline: a little outside the real one, and drawn only where it is seen from within. */
	private void shadow(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 out) {
		int before = this.color;
		boolean lit = this.bright;
		this.color = this.outline;
		this.bright = false;
		Vec3 normal = c.subtract(a).cross(d.subtract(b));
		Vec3 up = new Vec3(0, 1, 0);
		if (normal.dot(out) < 0) {
			this.corner(a, 218, 2, up);
			this.corner(b, 218, 2, up);
			this.corner(c, 218, 2, up);
			this.corner(d, 218, 2, up);
		} else {
			this.corner(a, 218, 2, up);
			this.corner(d, 218, 2, up);
			this.corner(c, 218, 2, up);
			this.corner(b, 218, 2, up);
		}
		this.color = before;
		this.bright = lit;
	}

	/** Four corners, lit by which way they face. {@code out} says which of the two sides is the outside. */
	private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 out, float ua, float va, float ub, float vb, float uc, float vc, float ud, float vd) {
		Vec3 normal = c.subtract(a).cross(d.subtract(b));
		normal = normal.lengthSqr() < 1.0E-9 ? out : normal.normalize();
		// Only drawn from the front, which is where its corners run counterclockwise.
		if (normal.dot(out) >= 0) {
			this.corner(a, ua, va, normal);
			this.corner(b, ub, vb, normal);
			this.corner(c, uc, vc, normal);
			this.corner(d, ud, vd, normal);
		} else {
			normal = normal.scale(-1);
			this.corner(a, ua, va, normal);
			this.corner(d, ud, vd, normal);
			this.corner(c, uc, vc, normal);
			this.corner(b, ub, vb, normal);
		}
	}

	private void corner(Vec3 at, float u, float v, Vec3 normal) {
		this.pen.corner(at, this.color, u / SHEET, v / SHEET, normal, this.bright);
	}

	// ---- Colours

	/** Shadows go a little to purple and lights a little to yellow, as they are painted. */
	private static int shade(int color, float by) {
		double red = by < 1 ? Math.pow(by, 0.92) : by;
		double green = by < 1 ? Math.pow(by, 1.06) : Math.pow(by, 0.95);
		double blue = by < 1 ? Math.pow(by, 0.9) : Math.pow(by, 0.6);
		return 0xFF000000 | part(color >> 16, red) << 16 | part(color >> 8, green) << 8 | part(color, blue);
	}

	private static int part(int channel, double by) {
		return Math.min(255, (int) ((channel & 255) * by));
	}

	private static int ink(int tone) {
		return 0xFF000000 | 14 + ((tone >> 16 & 255) >> 3) << 16 | 9 + ((tone >> 8 & 255) >> 4) << 8 | 14 + ((tone & 255) >> 4);
	}
}
