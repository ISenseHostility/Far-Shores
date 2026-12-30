package io.farshores.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.farshores.storm.Gales;
import io.farshores.storm.Storm;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

/**
 * A storm seen from outside it, or from its eye: a slow wheel of heaped cloud, with rain hanging under it.
 * Anything past the edge of the loaded world is drawn at that edge, smaller by as much as it is nearer, so
 * it looks the same as if it stood where it is.
 */
public final class StormView {
	/** Clouds come in squares, like the game's own. */
	private static final int CELL = 16;
	private static final float BASE = 132;
	private static final float SPIN = 0.0011F;
	private static final double FADES_FROM = 1350;
	private static final double FADES_TO = 1950;
	/** The hanging rain, as rings one inside the other: radius, and how thick it falls there. */
	private static final double[][] VEILS = {{Storm.EYE + 18, 0.62}, {74, 0.46}, {98, 0.44}, {124, 0.42}, {150, 0.38}, {174, 0.34}, {196, 0.28}, {216, 0.2}};
	private static final int SHAFTS = 72;
	private static final double OUTER = 232;
	/**
	 * Plain colour, blended, with no fog of the game's own, which would hide it. Unlike the game's own type of this
	 * kind it is left in the order it is drawn in, because blocks this large cannot be sorted by their middles.
	 */
	private static final RenderType PLAIN = new Plain();

	private StormView() {
	}

	private static final class Plain extends RenderType {
		private Plain() {
			super("farshores_storm", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 18, false, false, () -> {
				RenderSystem.setShader(GameRenderer::getPositionColorShader);
				RenderSystem.enableBlend();
				RenderSystem.defaultBlendFunc();
				RenderSystem.disableCull();
				RenderSystem.enableDepthTest();
				RenderSystem.depthFunc(GL11.GL_LEQUAL);
			}, () -> {
				RenderSystem.enableCull();
				RenderSystem.disableBlend();
				RenderSystem.disableDepthTest();
			});
		}
	}

	public static void draw(PoseStack at, Vec3 camera, float partial, MultiBufferSource.BufferSource to) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}

		List<Storm> storms = Gales.known(level);
		if (storms.isEmpty()) {
			return;
		}

		double time = level.getGameTime() + partial;
		// Inside, the rain itself takes over.
		float outside = 1 - StormSky.strength(partial);
		if (outside <= 0.02F || camera.y < level.getSeaLevel() - 1.5) {
			return;
		}

		Vector4f fog = new Vector4f(RenderSystem.getShaderFogColor());
		double edge = Math.max(96, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 - 12);
		for (Storm storm : storms) {
			double distance = storm.distance(time, camera.x, camera.z);
			float shown = (float) (storm.vigor(time) * (1 - smooth((distance - FADES_FROM) / (FADES_TO - FADES_FROM)))) * outside * outside;
			if (storm.isBlowing(time) && shown > 0.01F) {
				Painter painter = new Painter(storm, time, camera, edge, level.getSeaLevel(), shown, (float) smooth(distance / 2100) * 0.72F, fog);
				painter.paint(at.last(), to.getBuffer(PLAIN));
				to.endBatch(PLAIN);
			}
		}
	}

	private static double smooth(double t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	private static final class Painter {
		private final double time;
		private final Vec3 camera;
		private final double edge;
		private final float sea;
		private final float shown;
		private final float haze;
		private final Vector4f fog;
		private final double x;
		private final double z;
		private final float light;
		private final Flash flash;
		private final float flare;
		private final double flashX;
		private final double flashZ;
		private PoseStack.Pose pose;
		private VertexConsumer buffer;

		private Painter(Storm storm, double time, Vec3 camera, double edge, int sea, float shown, float haze, Vector4f fog) {
			this.time = time;
			this.camera = camera;
			this.edge = edge;
			this.sea = sea - 0.2F;
			this.shown = shown;
			this.haze = haze;
			this.fog = fog;
			this.x = storm.x(time);
			this.z = storm.z(time);
			this.light = 1 - 0.86F * StormSky.night();
			this.flash = Flash.of(storm, (long) time);
			this.flare = this.flash.brightness(time);
			this.flashX = this.x + Math.cos(this.flash.angle()) * this.flash.radius();
			this.flashZ = this.z + Math.sin(this.flash.angle()) * this.flash.radius();
		}

		private void paint(PoseStack.Pose pose, VertexConsumer buffer) {
			this.pose = pose;
			this.buffer = buffer;
			// Back to front: from under the cloud its base is behind all of the rain, from over it in front.
			boolean below = this.camera.y < BASE;
			if (below) {
				this.clouds();
			}
			for (int i = VEILS.length - 1; i >= 0; i--) {
				this.veil(VEILS[i][0], (float) VEILS[i][1], false);
			}
			if (this.flare > 0 && this.flash.bolt()) {
				this.bolt();
			}
			for (double[] veil : VEILS) {
				this.veil(veil[0], (float) veil[1], true);
			}
			if (!below) {
				this.clouds();
			}
		}

		// ---- Rain

		/** One ring of it: the half that faces the camera, or the half beyond. */
		private void veil(double radius, float thickness, boolean near) {
			double turn = -this.time * SPIN * 1.6;
			for (int i = 0; i < SHAFTS; i++) {
				double from = i * Math.PI * 2 / SHAFTS;
				double to = (i + 1) * Math.PI * 2 / SHAFTS;
				double fromX = this.x + Math.cos(from) * radius;
				double fromZ = this.z + Math.sin(from) * radius;
				double toX = this.x + Math.cos(to) * radius;
				double toZ = this.z + Math.sin(to) * radius;
				double middle = (from + to) / 2;
				if (near != (this.camera.x - (fromX + toX) / 2) * Math.cos(middle) + (this.camera.z - (fromZ + toZ) / 2) * Math.sin(middle) > 0) {
					continue;
				}
				float a = this.shaft(from, turn, radius) * thickness * this.facing(from, fromX, fromZ);
				float b = this.shaft(to, turn, radius) * thickness * this.facing(to, toX, toZ);
				float lit = this.lit((fromX + toX) / 2, (fromZ + toZ) / 2) * 0.7F;
				// Paler where it meets the sea, and thinner.
				this.vertex(fromX, this.foot(fromX, fromZ), fromZ, 0.27F, 0.31F, 0.355F, a * 0.7F, lit);
				this.vertex(toX, this.foot(toX, toZ), toZ, 0.27F, 0.31F, 0.355F, b * 0.7F, lit);
				this.vertex(toX, BASE + 3, toZ, 0.14F, 0.165F, 0.2F, b, lit);
				this.vertex(fromX, BASE + 3, fromZ, 0.14F, 0.165F, 0.2F, a, lit);
			}
		}

		/** A curtain seen edge-on would show as a hard line, so it thins out as it turns away, and as it comes close. */
		private float facing(double angle, double px, double pz) {
			double dx = px - this.camera.x;
			double dz = pz - this.camera.z;
			double away = Math.max(1, Math.hypot(dx, dz));
			return (float) (Math.sqrt(Math.abs(dx * Math.cos(angle) + dz * Math.sin(angle)) / away) * smooth((away - 8) / 32));
		}

		/** Down to the last of the sea that is loaded, or it would seem to hang in the air beyond it. */
		private double foot(double px, double pz) {
			return this.camera.y + (this.sea - this.camera.y) / this.nearer(Math.hypot(px - this.camera.x, pz - this.camera.z));
		}

		/**
		 * How much nearer to draw something that far off. What is farther stays farther, if only just, because the
		 * game draws these from back to front.
		 */
		private double nearer(double away) {
			// The last tenth of the loaded sea fades into the sky, so the storm has to stand in front of that.
			double from = this.edge * 0.82;
			return away <= from ? 1 : (from + this.edge * 0.06 * (1 - Math.exp(-(away - from) / 500))) / away;
		}

		/** Heavier here, lighter there, and always shifting. */
		private float shaft(double angle, double turn, double radius) {
			double a = angle + turn;
			double wave = 0.5 * Math.sin(a * 7 + radius) + 0.3 * Math.sin(a * 13 - this.time * 0.006 + radius * 2) + 0.2 * Math.sin(a * 23 + this.time * 0.011);
			return (float) (0.72 + 0.28 * wave);
		}

		// ---- Cloud

		/** How tall the cloud stands over one square: highest round the eye, lower along the trailing arms. */
		private float heap(double px, double pz) {
			double dx = px - this.x;
			double dz = pz - this.z;
			double radius = Math.hypot(dx, dz);
			if (radius < Storm.EYE + 16 || radius > OUTER + 26) {
				return 0;
			}

			double angle = Math.atan2(dz, dx) - this.time * SPIN;
			double arms = 0.5 + 0.5 * Math.sin(angle * 3 - radius / 30);
			double lumps = 0.5 + 0.28 * Math.sin(angle * 8 + radius / 11) + 0.22 * Math.sin(angle * 5 - radius / 17 + this.time * 0.002);
			// Heaped up in the middle, with a ragged edge where the arms trail off.
			double body = 1 - smooth((radius - 60) / (OUTER - 60));
			double rim = 1 - smooth((radius - OUTER + 40 - 50 * arms) / 34);
			double height = (26 + 118 * body * (0.62 + 0.38 * lumps) + 22 * (lumps - 0.5)) * rim;
			return (float) (height * (0.55 + 0.45 * smooth((radius - Storm.EYE - 14) / 24)));
		}

		private void clouds() {
			double far = Math.hypot(this.x - this.camera.x, this.z - this.camera.z);
			// Coarser when far off, where nobody can tell.
			int cell = far > 800 ? CELL * 2 : CELL;
			int reach = (int) (OUTER + 26) / cell + 1;
			int size = reach * 2 + 1;
			int baseX = Mth.floor(this.x / cell) - reach;
			int baseZ = Mth.floor(this.z / cell) - reach;
			float[] tall = new float[(size + 2) * (size + 2)];
			for (int i = 0; i < size + 2; i++) {
				for (int j = 0; j < size + 2; j++) {
					float height = this.heap((baseX + i - 0.5) * cell, (baseZ + j - 0.5) * cell);
					tall[i * (size + 2) + j] = height < 3 ? 0 : height;
				}
			}

			int[] byX = towards(Mth.floor(this.camera.x / cell) - baseX + 1, size);
			int[] byZ = towards(Mth.floor(this.camera.z / cell) - baseZ + 1, size);
			for (int i : byX) {
				for (int j : byZ) {
					float height = tall[i * (size + 2) + j];
					if (height <= 0) {
						continue;
					}

					double x0 = (baseX + i - 1) * (double) cell;
					double z0 = (baseZ + j - 1) * (double) cell;
					double x1 = x0 + cell;
					double z1 = z0 + cell;
					float lit = this.lit((x0 + x1) / 2, (z0 + z1) / 2);
					float top = BASE + height;
					if (this.camera.y < BASE) {
						// Darkest under the thickest of it.
						float under = 0.185F - 0.00065F * height;
						this.flat(x0, z0, x1, z1, BASE, under * 0.86F, under, under * 1.2F, lit);
					} else if (this.camera.y > top) {
						this.flat(x0, z0, x1, z1, top, 0.52F, 0.56F, 0.61F, lit);
					}
					// Only the sides that face the camera, and only as far as they stand clear of the next square.
					if (this.camera.x < x0) {
						this.side(x0, z0, x0, z1, tall[(i - 1) * (size + 2) + j], top, 0.9F, lit);
					} else if (this.camera.x > x1) {
						this.side(x1, z0, x1, z1, tall[(i + 1) * (size + 2) + j], top, 0.9F, lit);
					}
					if (this.camera.z < z0) {
						this.side(x0, z0, x1, z0, tall[i * (size + 2) + j - 1], top, 1.05F, lit);
					} else if (this.camera.z > z1) {
						this.side(x0, z1, x1, z1, tall[i * (size + 2) + j + 1], top, 1.05F, lit);
					}
				}
			}
		}

		/** 1 to size, from the two ends in towards where the camera is, which puts nearer blocks over farther ones. */
		private static int[] towards(int camera, int size) {
			int[] order = new int[size];
			int at = Mth.clamp(camera, 1, size);
			int low = 1;
			int high = size;
			for (int i = 0; i < size; i++) {
				order[i] = high - at >= at - low ? high-- : low++;
			}

			return order;
		}

		private void flat(double x0, double z0, double x1, double z1, float y, float r, float g, float b, float lit) {
			this.vertex(x0, y, z0, r, g, b, 1, lit);
			this.vertex(x1, y, z0, r, g, b, 1, lit);
			this.vertex(x1, y, z1, r, g, b, 1, lit);
			this.vertex(x0, y, z1, r, g, b, 1, lit);
		}

		private void side(double x0, double z0, double x1, double z1, float next, float top, float shade, float lit) {
			float from = BASE + next;
			if (from >= top - 0.5F) {
				return;
			}

			float low = this.tone(from) * shade;
			float high = this.tone(top) * shade;
			this.vertex(x0, from, z0, low * 0.88F, low * 0.97F, low * 1.1F, 1, lit);
			this.vertex(x1, from, z1, low * 0.88F, low * 0.97F, low * 1.1F, 1, lit);
			this.vertex(x1, top, z1, high * 0.9F, high * 0.98F, high * 1.08F, 1, lit);
			this.vertex(x0, top, z0, high * 0.9F, high * 0.98F, high * 1.08F, 1, lit);
		}

		/** Near black underneath, catching the light on top. */
		private float tone(float y) {
			return Mth.lerp(Mth.clamp((y - BASE) / 130, 0F, 1F), 0.17F, 0.56F);
		}

		// ---- Lightning

		/** How strongly the flash inside the cloud shows here. */
		private float lit(double px, double pz) {
			return this.flare <= 0 ? 0 : this.flare * (float) Math.max(0, 1 - Math.hypot(px - this.flashX, pz - this.flashZ) / 85);
		}

		private void bolt() {
			RandomSource random = RandomSource.create(this.flash.shape());
			double px = this.flashX;
			double pz = this.flashZ;
			double dx = this.camera.x - px;
			double dz = this.camera.z - pz;
			double away = Math.max(1, Math.hypot(dx, dz));
			// Turned to face whoever is looking, and never thinner than can be seen from there.
			double wide = Math.max(0.7, away * 0.0016);
			double sideX = -dz / away * wide;
			double sideZ = dx / away * wide;
			float top = BASE;
			for (int i = 0; i < 9; i++) {
				float next = Math.max(this.sea, top - (BASE - this.sea) / 9);
				double nx = px + (random.nextDouble() - 0.5) * 17;
				double nz = pz + (random.nextDouble() - 0.5) * 17;
				this.vertex(px - sideX, top, pz - sideZ, 0.88F, 0.92F, 1, this.flare, 1);
				this.vertex(px + sideX, top, pz + sideZ, 0.88F, 0.92F, 1, this.flare, 1);
				this.vertex(nx + sideX, next, nz + sideZ, 0.88F, 0.92F, 1, this.flare, 1);
				this.vertex(nx - sideX, next, nz - sideZ, 0.88F, 0.92F, 1, this.flare, 1);
				px = nx;
				pz = nz;
				top = next;
			}
		}

		private void vertex(double px, double py, double pz, float r, float g, float b, float alpha, float lit) {
			double dx = px - this.camera.x;
			double dy = py - this.camera.y;
			double dz = pz - this.camera.z;
			double nearer = this.nearer(Math.hypot(dx, dz));
			this.buffer.vertex(this.pose.pose(), (float) (dx * nearer), (float) (dy * nearer), (float) (dz * nearer))
				.color(this.mix(r, this.fog.x, 0.86F, lit), this.mix(g, this.fog.y, 0.9F, lit), this.mix(b, this.fog.z, 1, lit), Mth.clamp(alpha * this.shown, 0F, 1F))
				.endVertex();
		}

		private float mix(float color, float fog, float flash, float lit) {
			return Mth.clamp(Mth.lerp(lit, Mth.lerp(this.haze, color * this.light, fog), flash), 0F, 1F);
		}
	}
}
