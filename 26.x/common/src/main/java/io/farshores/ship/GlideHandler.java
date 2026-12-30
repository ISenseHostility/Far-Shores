package io.farshores.ship;

import net.minecraft.core.PositionAndRotation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AbstractInterpolationHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionPath;

/** As the game does it for most things, but with the time a {@link Glide} takes. */
final class GlideHandler extends AbstractInterpolationHandler {
	private final PositionAndRotation.Mutable bound = new PositionAndRotation.Mutable();
	private int left;

	GlideHandler(Entity entity) {
		super(entity, Glide.ticks(0));
	}

	@Override
	protected PositionAndRotation.Mutable interpolationData() {
		return this.bound;
	}

	@Override
	protected void startInterpolating(PositionPath position, float yRot, float xRot) {
		this.bound.set(position.endPosition(), yRot, xRot);
		this.left = Glide.ticks(this.left);
	}

	@Override
	protected void doInterpolate() {
		float step = 1F / this.left--;
		this.entity.setPos(this.entity.position().lerp(this.bound.position(), step));
		this.entity.setYRot(Mth.rotLerp(step, this.entity.getYRot(), this.bound.yRot()));
		this.entity.setXRot(Mth.lerp(step, this.entity.getXRot(), this.bound.xRot()));
	}

	@Override
	public boolean hasActiveInterpolation() {
		return this.left > 0;
	}

	@Override
	public void cancel() {
		this.left = 0;
	}
}
