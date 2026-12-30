package io.farshores.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A gull wheeling around the point it was spawned at. Scenery, not a mob, so it costs the server nothing. */
final class GullParticle extends TextureSheetParticle {
	private static final int FADE = 30;
	private static final int FRAMES = 4;
	private final SpriteSet sprites;
	private final double centerX;
	private final double centerZ;
	private final double height;
	private final double radius;
	private final double turn;
	private final double startAngle;
	private final int beat;

	private GullParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
		super(level, x, y, z);
		this.setSprite(sprites.get(0, FRAMES));
		this.sprites = sprites;
		this.centerX = x;
		this.centerZ = z;
		this.height = y;
		this.radius = 7 + this.random.nextDouble() * 13;
		this.turn = (this.random.nextBoolean() ? 1 : -1) * (0.016 + this.random.nextDouble() * 0.012);
		this.startAngle = this.random.nextDouble() * Math.PI * 2;
		this.beat = this.random.nextInt(40);
		this.lifetime = 320 + this.random.nextInt(160);
		this.quadSize = 0.9F;
		this.alpha = 0;
		this.hasPhysics = false;
		this.place();
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
	}

	private void place() {
		double angle = this.startAngle + this.age * this.turn;
		this.setPos(this.centerX + Math.cos(angle) * this.radius, this.height + Math.sin(this.age * 0.03 + this.beat) * 1.5, this.centerZ + Math.sin(angle) * this.radius);
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (this.age++ >= this.lifetime) {
			this.remove();
			return;
		}

		this.place();
		this.alpha = Mth.clamp(Math.min(this.age, this.lifetime - this.age) / (float) FADE, 0F, 1F);
		// Mostly gliding, with a few wingbeats now and then.
		int moment = (this.age + this.beat) % 70;
		this.setSprite(this.sprites.get(moment < 24 ? moment / 3 % FRAMES : 0, FRAMES - 1));
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
			return new GullParticle(level, x, y, z, this.sprites);
		}
	}
}
