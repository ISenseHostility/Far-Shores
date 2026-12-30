package io.farshores.forge.mixin;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Forge has no way of its own to add particles that are drawn with textures. */
@Mixin(ParticleResources.class)
public interface ParticleResourcesAccess {
	@Invoker("register")
	static <T extends ParticleOptions> void farshores$register(WritableRegistry<ParticleProvider<?>> registry, ParticleType<T> type, ParticleResources.SpriteParticleRegistration<T> provider) {
		throw new AssertionError();
	}
}
