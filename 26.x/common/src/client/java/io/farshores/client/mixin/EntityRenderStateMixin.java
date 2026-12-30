package io.farshores.client.mixin;

import io.farshores.client.Afloat;
import io.farshores.client.BoatRock;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements Afloat {
	@Unique
	private BoatRock farshores$rock = BoatRock.STILL;
	@Unique
	private boolean farshores$steers;

	@Override
	public BoatRock farshores$rock() {
		return this.farshores$rock;
	}

	@Override
	public void farshores$rock(BoatRock rock) {
		this.farshores$rock = rock;
	}

	@Override
	public boolean farshores$steers() {
		return this.farshores$steers;
	}

	@Override
	public void farshores$steers(boolean steers) {
		this.farshores$steers = steers;
	}
}
