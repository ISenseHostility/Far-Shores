package io.farshores.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.farshores.ship.Deck;
import io.farshores.ship.Seat;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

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
	@ModifyExpressionValue(
		method = "collide",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;")
	)
	private List<VoxelShape> farshores$deckUnderfoot(List<VoxelShape> others) {
		return Deck.underfoot((Entity) (Object) this, others);
	}
}
