package io.farshores.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;

/** A streak lying flat on the water, pointing the way it moves. */
final class CurrentParticle extends SingleQuadParticle {
	private static final int FADE = 12;
	private final Quaternionf rotation;
	private final float strongest;

	private CurrentParticle(ClientLevel level, double x, double y, double z, double dx, double dz, TextureAtlasSprite sprite) {
		// Slightly different heights, so overlapping streaks never flicker against each other.
		super(level, x, y + level.getRandom().nextFloat() * 0.04, z, sprite);
		this.xd = dx;
		this.yd = 0;
		this.zd = dz;
		this.friction = 1;
		this.gravity = 0;
		this.hasPhysics = false;
		this.lifetime = 34 + this.random.nextInt(18);
		this.quadSize = 0.7F + this.random.nextFloat() * 0.7F;
		this.strongest = 0.55F + this.random.nextFloat() * 0.35F;
		this.alpha = 0;
		this.rotation = new Quaternionf().rotationY((float) Math.atan2(-dz, dx)).rotateX((float) (-Math.PI / 2));
	}

	@Override
	public void tick() {
		super.tick();
		this.alpha = this.isInsideBoat() ? 0 : this.strongest * Math.min(1, Math.min(this.age, this.lifetime - this.age) / (float) FADE);
	}

	/** The water inside a boat is only hidden, so streaks passing under one have to hide themselves. */
	private boolean isInsideBoat() {
		Entity vehicle = Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getVehicle();
		return vehicle != null && vehicle.getBoundingBox().inflate(this.quadSize * 0.8, 1, this.quadSize * 0.8).contains(this.x, this.y, this.z);
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
		this.extractRotatedQuad(state, camera, this.rotation, partialTick);
	}

	/** Never quite dark, so a lane can be followed at night. */
	@Override
	public int getLightCoords(float partialTick) {
		return LightCoordsUtil.withBlock(super.getLightCoords(partialTick), 11);
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.TRANSLUCENT;
	}

	record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz, RandomSource random) {
			return new CurrentParticle(level, x, y, z, dx, dz, this.sprites.get(random));
		}
	}
}
