package io.farshores.harbor;

import io.farshores.ModContent;
import io.farshores.storm.Lamps;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Holds nothing. It is here so that the beam has something to be drawn from, and storms something to keep clear of. */
public class LighthouseLampBlockEntity extends BlockEntity {
	public LighthouseLampBlockEntity(BlockPos pos, BlockState state) {
		super(ModContent.LIGHTHOUSE_LAMP_ENTITY, pos, state);
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		Lamps.light(level, this.getBlockPos());
	}

	@Override
	public void clearRemoved() {
		super.clearRemoved();
		if (this.level != null) {
			Lamps.light(this.level, this.getBlockPos());
		}
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (this.level != null) {
			Lamps.douse(this.level, this.getBlockPos());
		}
	}

	/** As far as the beam reaches. Forge asks for this, and draws nothing of a lamp whose box is out of sight. */
	public AABB getRenderBoundingBox() {
		return new AABB(this.getBlockPos()).inflate(120, 12, 120);
	}
}
