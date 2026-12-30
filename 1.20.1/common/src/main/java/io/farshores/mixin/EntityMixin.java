package io.farshores.mixin;

import io.farshores.ship.Deck;
import io.farshores.ship.Seat;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public abstract class EntityMixin implements Seat.Holder {
	@Unique
	private @Nullable Seat farshores$seat;

	@Override
	public @Nullable Seat farshores$seat() {
		return this.farshores$seat;
	}

	@Override
	public void farshores$seat(@Nullable Seat seat) {
		this.farshores$seat = seat;
	}

	/** A ship's deck is as solid underfoot as any block. */
	@ModifyVariable(method = "collide", at = @At("STORE"), ordinal = 0)
	private List<VoxelShape> farshores$deckUnderfoot(List<VoxelShape> others) {
		return Deck.underfoot((Entity) (Object) this, others);
	}
}
