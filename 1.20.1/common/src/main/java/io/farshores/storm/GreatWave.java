package io.farshores.storm;

import io.farshores.ModContent;
import io.farshores.ship.Ship;
import io.farshores.voyage.VoyageGoals;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One great sea, running before the wind. Where it is and how high it stands follow from where and when it
 * rose, so the boat's own client can ride it without waiting to be told.
 */
public class GreatWave extends Entity {
	/** Where a boat's keel sits below the water's surface, and where that surface is within its block. */
	public static final double SURFACE = 8 / 9D;
	private static final double DRAUGHT = 0.366;

	/** Blocks a tick: a little faster than a boat can row. */
	public static final double SPEED = 0.5;
	public static final double HEIGHT = 3.4;
	/** The face is steeper than the back. */
	public static final double FACE = 7.5;
	public static final double BACK = 11;
	/** From the middle to where the crest runs out, on either side. */
	public static final double REACH = 24;
	private static final double LEAN = 1.1;
	private static final int RISES = 40;
	private static final int FALLS = 36;
	private static final int LASTS = 260;
	/** Within about fifty degrees of head-on, or of running straight before it, is good enough. */
	private static final double BOW_ON = 0.64;

	private static final EntityDataAccessor<BlockPos> ORIGIN = SynchedEntityData.defineId(GreatWave.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Float> WAY = SynchedEntityData.defineId(GreatWave.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(GreatWave.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> ENDS = SynchedEntityData.defineId(GreatWave.class, EntityDataSerializers.LONG);

	private final Set<Integer> met = new HashSet<>();

	public GreatWave(EntityType<? extends GreatWave> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Raises a wave there, running that way. */
	public static GreatWave raise(ServerLevel level, double x, double z, Vec3 way) {
		GreatWave wave = new GreatWave(ModContent.GREAT_WAVE, level);
		BlockPos origin = BlockPos.containing(x, level.getSeaLevel() - 1, z);
		wave.entityData.set(ORIGIN, origin);
		wave.entityData.set(WAY, (float) Math.atan2(way.z, way.x));
		wave.entityData.set(BORN, level.getGameTime());
		wave.entityData.set(ENDS, level.getGameTime() + LASTS);
		wave.follow();
		level.addFreshEntity(wave);
		return wave;
	}

	@Override
	protected void defineSynchedData() {
		this.entityData.define(ORIGIN, BlockPos.ZERO);
		this.entityData.define(WAY, 0F);
		this.entityData.define(BORN, 0L);
		this.entityData.define(ENDS, 0L);
	}

	/** The way it runs. */
	public Vec3 way() {
		float angle = this.entityData.get(WAY);
		return new Vec3(Math.cos(angle), 0, Math.sin(angle));
	}

	/** The middle of the crest, at the level of the calm sea. */
	public Vec3 crest(double time) {
		BlockPos origin = this.entityData.get(ORIGIN);
		return new Vec3(origin.getX() + 0.5, origin.getY() + SURFACE, origin.getZ() + 0.5).add(this.way().scale(SPEED * (time - this.entityData.get(BORN))));
	}

	/** 0 to 1: how far it has risen. */
	public double standing(double time) {
		return Storm.smooth((time - this.entityData.get(BORN)) / RISES) * Storm.smooth((this.entityData.get(ENDS) - time) / FALLS);
	}

	/** How high the water stands there, over the calm sea. */
	public static double profile(double along, double across) {
		double reach = along > 0 ? FACE : BACK;
		if (Math.abs(along) >= reach || Math.abs(across) >= REACH) {
			return 0;
		}

		double slope = Math.cos(Math.PI / 2 * along / reach);
		return HEIGHT * slope * slope * Storm.smooth((REACH - Math.abs(across)) / 11);
	}

	/** The top leans forward, as if about to go over: by this much, where the water stands that high. */
	public static double lean(double height) {
		return LEAN * (height / HEIGHT) * (height / HEIGHT);
	}

	private double along(Vec3 from, double x, double z) {
		return new Vec3(x - from.x, 0, z - from.z).dot(this.way());
	}

	private double across(Vec3 from, double x, double z) {
		Vec3 way = this.way();
		return (z - from.z) * way.x - (x - from.x) * way.z;
	}

	public double heightAt(double time, double x, double z) {
		Vec3 crest = this.crest(time);
		double along = this.along(crest, x, z);
		double across = this.across(crest, x, z);
		double standing = this.standing(time);
		// Undoes the lean: closes in on the part of the wave that has come forward to here.
		double height = 0;
		for (int i = 0; i < 4; i++) {
			height = profile(along - lean(height), across) * standing;
		}

		return height;
	}

	private static List<GreatWave> about(Level level, double x, double z) {
		return level.getEntitiesOfClass(GreatWave.class, new AABB(x - 32, level.getSeaLevel() - 8, z - 32, x + 32, level.getSeaLevel() + 8, z + 32));
	}

	/** How high the highest wave stands there. */
	public static double heightAt(Level level, double time, double x, double z) {
		double height = 0;
		for (GreatWave wave : about(level, x, z)) {
			height = Math.max(height, wave.heightAt(time, x, z));
		}

		return height;
	}

	/** How fast a boat has to rise or fall to stay on the water's back. NaN when the sea is flat enough to leave to the game. */
	public static double lift(Boat boat) {
		Level level = boat.level();
		// Where the water will be when the move has been made.
		double height = heightAt(level, SeaClock.now(level) + 1, boat.getX() + boat.getDeltaMovement().x, boat.getZ() + boat.getDeltaMovement().z);
		if (height < 0.08) {
			return Double.NaN;
		}

		// Rides higher on a wave than on flat water, so that the crest does not fill it.
		double keel = level.getSeaLevel() - 1 + SURFACE - DRAUGHT * (1 - 0.85 * Math.min(1, height)) + height;
		// All of the way at once: any less, and on a steep face the boat trails behind, under water.
		return Mth.clamp(keel - boat.getY(), -0.6, 0.8);
	}

	private void follow() {
		Vec3 crest = this.crest(SeaClock.now(this.level()));
		this.setPos(crest.x, crest.y, crest.z);
	}

	@Override
	public void tick() {
		super.tick();
		long time = this.level().getGameTime();
		if (this.entityData.get(ENDS) == 0) {
			return;
		}

		this.follow();
		if (this.level() instanceof ServerLevel level) {
			if (time >= this.entityData.get(ENDS)) {
				this.discard();
				return;
			}

			this.breakOnShoals(level, time);
			this.meetBoats(level, time);
			if (time % 14 == 0) {
				float loud = (float) this.standing(time);
				level.playSound(null, this.getX(), this.getY() + 2, this.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.WEATHER, 3.5F * loud, 0.35F + this.random.nextFloat() * 0.12F);
			}
		} else {
			this.spindrift(SeaClock.now(this.level()));
		}
	}

	/** It belongs to deep water and wild weather, and is gone before it reaches a shore or a harbor light. */
	private void breakOnShoals(ServerLevel level, long time) {
		Vec3 way = this.way();
		Vec3 ahead = this.position().add(way.scale(FALLS * SPEED * 0.7));
		boolean breaks = Lamps.shelter(level, ahead.x, ahead.z) > 0.5;
		for (int side = -1; side <= 1; side++) {
			BlockPos pos = BlockPos.containing(ahead.x - way.z * side * 14, level.getSeaLevel() - 1, ahead.z + way.x * side * 14);
			breaks |= level.isLoaded(pos) && (!level.getFluidState(pos).is(FluidTags.WATER) || !level.getBiome(pos).is(BiomeTags.IS_OCEAN));
		}
		if (breaks) {
			this.entityData.set(ENDS, Math.min(this.entityData.get(ENDS), time + FALLS));
		}
	}

	private void meetBoats(ServerLevel level, long time) {
		if (this.standing(time) < 0.6) {
			return;
		}

		this.meetShips(level);
		Vec3 crest = this.position();
		for (Boat boat : level.getEntitiesOfClass(Boat.class, new AABB(crest, crest).inflate(REACH, 8, REACH))) {
			double along = this.along(crest, boat.getX(), boat.getZ());
			boolean underCrest = along <= 0.75 && along > -3 && Math.abs(this.across(crest, boat.getX(), boat.getZ())) < REACH - 5;
			if (underCrest && boat.getControllingPassenger() instanceof Player && this.met.add(boat.getId())) {
				double bow = Math.abs(boat.getForward().multiply(1, 0, 1).normalize().dot(this.way()));
				if (bow >= BOW_ON) {
					this.carry(level, boat);
				} else {
					this.overturn(level, boat);
				}
			}
		}
	}

	private void meetShips(ServerLevel level) {
		Vec3 crest = this.position();
		for (Ship ship : Ship.about(level)) {
			double along = this.along(crest, ship.getX(), ship.getZ());
			if (along <= 0.75 && along > -3 && Math.abs(this.across(crest, ship.getX(), ship.getZ())) < REACH - 5 && !ship.crew().isEmpty() && this.met.add(ship.getId())) {
				ship.meet(level, this.way());
			}
		}
	}

	private void carry(ServerLevel level, Boat boat) {
		level.playSound(null, boat.blockPosition(), SoundEvents.DOLPHIN_JUMP, SoundSource.WEATHER, 1.2F, 0.6F);
		level.sendParticles(ParticleTypes.SPLASH, boat.getX(), boat.getY() + 0.6, boat.getZ(), 60, 1.6, 0.3, 1.6, 0.3);
		for (Entity sailor : boat.getPassengers()) {
			if (sailor instanceof ServerPlayer player) {
				VoyageGoals.award(player, "bow_on");
			}
		}
	}

	/** Over it goes. The boat rights itself; the crew has to swim for it. */
	private void overturn(ServerLevel level, Boat boat) {
		List<Entity> crew = List.copyOf(boat.getPassengers());
		boat.ejectPassengers();
		boat.setHurtDir(-boat.getHurtDir());
		boat.setHurtTime(10);
		boat.setDamage(36);
		level.playSound(null, boat.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.WEATHER, 2.0F, 0.55F);
		level.sendParticles(ParticleTypes.SPLASH, boat.getX(), boat.getY() + 0.6, boat.getZ(), 140, 2, 0.5, 2, 0.4);
		for (Entity sailor : crew) {
			sailor.setDeltaMovement(this.way().scale(0.55).add(0, 0.3, 0));
			sailor.hurtMarked = true;
			if (sailor instanceof ServerPlayer player) {
				player.displayClientMessage(Component.translatable("storm.farshores.broadside"), true);
			}
		}
	}

	/** Blown off the crest. */
	private void spindrift(double time) {
		double standing = this.standing(time);
		Vec3 crest = this.crest(time);
		Vec3 way = this.way();
		for (int i = 0; i < 9 * standing; i++) {
			double across = (this.random.nextDouble() * 2 - 1) * (REACH - 3);
			double y = crest.y + profile(0, across) * standing;
			double x = crest.x - way.z * across;
			double z = crest.z + way.x * across;
			this.level().addParticle(ParticleTypes.SPLASH, x, y + 0.1, z, way.x * 0.4, 0.2, way.z * 0.4);
			if (this.random.nextInt(3) == 0) {
				this.level().addParticle(ModContent.SPRAY, x, y + 0.3 + this.random.nextDouble() * 0.7, z, way.x * 0.7, 0.02, way.z * 0.7);
			}
		}
	}

	/** All of the crest, from end to end: mods that leave out what is hidden go by this. */
	@Override
	public AABB getBoundingBoxForCulling() {
		return new AABB(this.position(), this.position()).inflate(REACH + 4, 6, REACH + 4);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}

	@Override
	public boolean hurt(DamageSource source, float damage) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag input) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag output) {
	}
}
