package io.farshores.storm;

import io.farshores.ModContent;
import io.farshores.ship.Ship;
import io.farshores.voyage.VoyageGoals;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lives in the eye of a storm and goes where it goes. It swims slow rings under whoever has come in, a pale
 * shape going round in the dark water, and by and by it comes up to look at them. It cannot be hurt.
 */
public class Hushwhale extends WaterAnimal {
	private static final EntityDataAccessor<Boolean> RESTING = SynchedEntityData.defineId(Hushwhale.class, EntityDataSerializers.BOOLEAN);
	private static final double RING = 11.5;
	private static final int RINGS_FOR = 20 * 14;
	private static final int RISES_FOR = 70;
	private static final int RESTS_FOR = 20 * 26;
	private static final int SINKS_FOR = 80;
	/** Depth of its keel below the calm sea: going round, and lying at the surface. */
	private static final double DEEP = 5.4;
	private static final double SHALLOW = 1.75;

	private long storm;
	private int clock;
	private double speed = 0.15;

	public Hushwhale(EntityType<? extends Hushwhale> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	static void surface(ServerLevel level, Storm storm) {
		long time = level.getGameTime();
		Hushwhale whale = new Hushwhale(ModContent.HUSHWHALE, level);
		whale.storm = storm.id();
		whale.moveTo(storm.x(time) + RING, level.getSeaLevel() - DEEP - 3, storm.z(time), level.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(whale);
	}

	long storm() {
		return this.storm;
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		this.entityData.define(RESTING, false);
	}

	@Override
	protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
		return 1.4F;
	}

	/** Lying at the surface, where it can be reached. */
	public boolean isResting() {
		return this.entityData.get(RESTING);
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		ServerLevel level = (ServerLevel) this.level();
		long time = level.getGameTime();
		Storm home = null;
		for (Storm storm : Gales.known(level)) {
			home = storm.id() == this.storm && storm.isBlowing(time) ? storm : home;
		}
		if (level.players().stream().noneMatch(player -> player.distanceTo(this) < 130)) {
			this.discard();
			return;
		}

		// When its storm is over it goes down, and is not seen again.
		if (home == null || home.vigor(time) < 0.3) {
			this.entityData.set(RESTING, false);
			this.steer(this.position().add(this.getForward().scale(10)), 0.2);
			this.sink(level.getSeaLevel() - 24, 0.08);
			if (this.getY() < level.getSeaLevel() - 20 || !this.isInWater()) {
				this.discard();
			}
			return;
		}

		this.clock++;
		Player guest = level.getNearestPlayer(home.x(time), this.getY(), home.z(time), Storm.EYE + 6, player -> !player.isSpectator());
		Vec3 middle = new Vec3(home.x(time), 0, home.z(time));
		if (guest != null) {
			// Rings them, but never strays out of the eye.
			Vec3 out = guest.position().multiply(1, 0, 1).subtract(middle);
			middle = middle.add(out.length() > 14 ? out.normalize().scale(14) : out);
		}

		double sea = level.getSeaLevel() - 1 + GreatWave.SURFACE;
		if (this.clock < RINGS_FOR || guest == null) {
			this.clock = guest == null ? Math.min(this.clock, RINGS_FOR / 2) : this.clock;
			this.ring(middle, 0.17);
			this.sink(sea - DEEP, 0.06);
			if (this.clock == RINGS_FOR / 2) {
				this.sing(level, 0.62F);
			}
		} else if (this.clock < RINGS_FOR + RISES_FOR) {
			// Not under anyone's boat.
			boolean underShip = Ship.about(level).stream().anyMatch(ship -> ship.distanceToSqr(this.getX(), ship.getY(), this.getZ()) < 11 * 11);
			if (underShip || !level.getEntitiesOfClass(Boat.class, this.getBoundingBox().inflate(2.5, 6, 2.5)).isEmpty()) {
				this.clock = RINGS_FOR - 20;
			}
			this.ring(middle, 0.09);
			this.sink(sea - SHALLOW, 0.075);
			if (this.clock == RINGS_FOR + RISES_FOR - 12) {
				this.blow(level);
			}
		} else if (this.clock < RINGS_FOR + RISES_FOR + RESTS_FOR) {
			this.entityData.set(RESTING, true);
			this.speed = Mth.lerp(0.05, this.speed, 0);
			// Rides with its eye.
			this.setPos(this.getX() + home.driftX(), sea - SHALLOW + Math.sin(this.clock * 0.05) * 0.12, this.getZ() + home.driftZ());
			if (this.clock == RINGS_FOR + RISES_FOR + RESTS_FOR / 2) {
				this.blow(level);
				this.sing(level, 0.72F);
			}
		} else {
			this.entityData.set(RESTING, false);
			this.steer(this.position().add(this.getForward().scale(10)), 0.13);
			this.sink(sea - DEEP - 1, 0.07);
			if (this.clock > RINGS_FOR + RISES_FOR + RESTS_FOR + SINKS_FOR) {
				this.clock = 0;
			}
		}
	}

	private void ring(Vec3 middle, double pace) {
		double angle = Math.atan2(this.getZ() - middle.z, this.getX() - middle.x) + 0.45;
		this.steer(new Vec3(middle.x + Math.cos(angle) * RING, 0, middle.z + Math.sin(angle) * RING), pace);
	}

	/** Comes round slowly, the way something that size has to. */
	private void steer(Vec3 to, double pace) {
		float wanted = (float) Math.toDegrees(Math.atan2(this.getX() - to.x, to.z - this.getZ()));
		this.setYRot(Mth.approachDegrees(this.getYRot(), wanted, 1.7F));
		this.yBodyRot = this.getYRot();
		this.yHeadRot = this.getYRot();
		this.speed = Mth.lerp(0.04, this.speed, pace);
		Vec3 ahead = Vec3.directionFromRotation(0, this.getYRot()).scale(this.speed);
		this.setPos(this.getX() + ahead.x, this.getY(), this.getZ() + ahead.z);
	}

	private void sink(double to, double pace) {
		double step = Mth.clamp((to - this.getY()) * 0.08, -pace, pace);
		this.setPos(this.getX(), this.getY() + step, this.getZ());
		this.setXRot((float) Mth.clamp(-step * 160, -12, 12));
	}

	private void sing(ServerLevel level, float pitch) {
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_RARE, SoundSource.NEUTRAL, 2.5F, pitch);
	}

	/** The spout: one tall breath, standing in the still air. */
	private void blow(ServerLevel level) {
		Vec3 crown = this.position().add(Vec3.directionFromRotation(0, this.getYRot()).scale(3.6));
		level.playSound(null, crown.x, crown.y + 3, crown.z, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.NEUTRAL, 3.0F, 0.45F);
		for (int i = 0; i < 46; i++) {
			double rise = 0.18 + this.random.nextDouble() * 0.5;
			double aside = this.random.nextGaussian() * 0.05;
			double along = this.random.nextGaussian() * 0.05;
			level.players().forEach(player -> level.sendParticles(player, ParticleTypes.CLOUD, true, crown.x, crown.y + 3.2, crown.z, 0, aside, rise, along, 1));
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		// Whatever is in the hand stays in it, or a second touch would use up the pearl from the first.
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.SUCCESS;
		}

		if (this.level() instanceof ServerLevel level && player instanceof ServerPlayer sailor) {
			this.sing(level, 0.85F);
			if (Storms.get(level).givePearl(this.storm, player.getUUID())) {
				player.getInventory().placeItemBackInInventory(new ItemStack(ModContent.STORM_PEARL));
				level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 0.7F);
				player.displayClientMessage(Component.translatable("entity.farshores.hushwhale.gift"), true);
				VoyageGoals.award(sailor, "hushwhale");
			} else {
				player.displayClientMessage(Component.translatable("entity.farshores.hushwhale.touched"), true);
			}
		}

		return InteractionResult.SUCCESS;
	}

	/** It puts itself where it wants to be. */
	@Override
	public void travel(Vec3 input) {
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	/** At the surface a boat can lie alongside it. */
	@Override
	public boolean canBeCollidedWith() {
		return this.isResting();
	}

	@Override
	public boolean hurt(DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean canBeLeashed(Player player) {
		return false;
	}

	@Override
	public void checkDespawn() {
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				Hushwhale.this.yBodyRot = Hushwhale.this.getYRot();
				Hushwhale.this.yHeadRot = Hushwhale.this.getYRot();
			}
		};
	}

	/** With its fins and its tail: mods that leave out what is hidden go by this. */
	@Override
	public AABB getBoundingBoxForCulling() {
		return this.getBoundingBox().inflate(6, 1, 6);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}
}
