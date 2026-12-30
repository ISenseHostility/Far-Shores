package io.farshores.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;

/** A dash of water going by on the wind, stretched out along the way it flies. */
final class SprayParticle extends SingleQuadParticle {
	private static final int FADE = 5;
	private final Quaternionf rotation;
	private final float strongest;

	private SprayParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.xd = dx;
		this.yd = dy;
		this.zd = dz;
		this.friction = 1;
		this.gravity = 0;
		this.hasPhysics = false;
		this.lifetime = 14 + this.random.nextInt(12);
		this.quadSize = 0.28F + this.random.nextFloat() * 0.35F;
		this.strongest = 0.25F + this.random.nextFloat() * 0.4F;
		this.alpha = 0;
		// Standing on edge, pointing downwind.
		this.rotation = new Quaternionf().rotationY((float) Math.atan2(-dz, dx));
	}

	@Override
	public void tick() {
		super.tick();
		this.alpha = this.strongest * Math.min(1, Math.min(this.age, this.lifetime - this.age) / (float) FADE);
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
		this.extractRotatedQuad(state, camera, this.rotation, partialTick);
		// And its other face.
		this.extractRotatedQuad(state, camera, new Quaternionf(this.rotation).rotateY((float) Math.PI), partialTick);
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.TRANSLUCENT;
	}

	record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz, RandomSource random) {
			return new SprayParticle(level, x, y, z, dx, dy, dz, this.sprites.get(random));
		}
	}
}
