package io.farshores.deep;

import io.farshores.voyage.VoyageGoals;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hangs in the dark with a light that looks like a sunken lamp. It never chases: it waits for someone to
 * come and look. Then the light goes out, and about a second later it strikes at where they were. The
 * light going out is the whole warning, and moving is the whole answer.
 */
public class Lanternjaw extends Monster {
	private static final EntityDataAccessor<Byte> MOOD = SynchedEntityData.defineId(Lanternjaw.class, EntityDataSerializers.BYTE);
	private static final double NOTICE = 9;
	private static final int WIND_UP = 22;
	private static final int STRIKE_TICKS = 14;
	private static final double STRIKE_SPEED = 1.15;
	/** Most trenches hold a handful, spread out, not a shoal. */
	private static final double ELBOW_ROOM = 30;

	public enum Mood {
		/** Light on, drifting, waiting. */
		LURKING,
		/** Light out, turning to face its prey. */
		POISED,
		STRIKING,
		/** Light still out, making for somewhere else to wait. */
		SLIPPING_AWAY;

		private static final IntFunction<Mood> BY_ID = id -> values()[Math.floorMod(id, values().length)];
	}

	private int moodTicks;
	private @Nullable Vec3 perch;
	private Vec3 aim = Vec3.ZERO;
	private @Nullable Player prey;
	private boolean bitten;
	/** Client only: how far open the jaw is drawn. */
	private float gape;
	private float oldGape;

	public Lanternjaw(EntityType<? extends Lanternjaw> type, Level level) {
		super(type, level);
		this.xpReward = 10;
		this.setNoGravity(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
	}

	public static boolean canSpawn(EntityType<Lanternjaw> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
		if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getFluidState(pos).is(FluidTags.WATER) || !level.getFluidState(pos.above()).is(FluidTags.WATER)) {
			return false;
		}

		return reason == MobSpawnType.SPAWNER
			|| pos.getY() < level.getLevel().getSeaLevel() - Trenches.DARK + 6
				// Not in some flooded cave beside it.
				&& Trenches.at(level.getLevel(), pos) != null
				&& level.getEntitiesOfClass(Lanternjaw.class, new AABB(pos).inflate(ELBOW_ROOM)).isEmpty()
				&& SafeLight.near(level.getLevel(), Vec3.atCenterOf(pos)) == null;
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		this.entityData.define(MOOD, (byte) 0);
	}

	@Override
	protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
		return 0.75F;
	}

	public Mood mood() {
		return Mood.BY_ID.apply(this.entityData.get(MOOD));
	}

	public boolean isLit() {
		return this.mood() == Mood.LURKING;
	}

	public float gape(float partialTick) {
		return Mth.lerp(partialTick, this.oldGape, this.gape);
	}

	private void enter(Mood mood) {
		this.entityData.set(MOOD, (byte) mood.ordinal());
		this.moodTicks = 0;
		this.bitten = false;
	}

	/** Holds a mood for a picture; only lasts while it has no AI. */
	public void pose(Mood mood) {
		this.enter(mood);
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		ServerLevel level = (ServerLevel) this.level();
		if (!this.isInWater()) {
			return;
		}

		this.moodTicks++;
		Vec3 light = this.tickCount % 10 == 0 && this.mood() != Mood.SLIPPING_AWAY ? SafeLight.near(level, this.position()) : null;
		if (light != null) {
			this.slipAwayFrom(light);
		}

		switch (this.mood()) {
			case LURKING -> this.lurk(level);
			case POISED -> this.poise();
			case STRIKING -> this.strike(level);
			case SLIPPING_AWAY -> this.slipAway();
		}
	}

	private void lurk(ServerLevel level) {
		if (this.perch == null || this.moodTicks % 260 == 0) {
			this.perch = this.position().add(this.random.nextInt(9) - 4, this.random.nextInt(5) - 2, this.random.nextInt(9) - 4);
		}

		// A slow sway about its perch. Real lamps do not do this.
		double sway = this.tickCount * 0.045 + this.getId();
		this.swimTowards(this.perch.add(Math.sin(sway) * 1.2, Math.sin(sway * 0.7) * 0.7, Math.cos(sway) * 1.2), 0.012);
		if (this.tickCount % 5 == 0 && this.moodTicks > 30) {
			Player player = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), NOTICE, entity -> entity instanceof Player p && this.isPrey(p));
			if (player != null) {
				this.poiseAt(player);
			}
		}
	}

	private boolean isPrey(Player player) {
		return this.canAttack(player) && !player.isCreative() && !player.isSpectator() && player.isInWater() && this.hasLineOfSight(player) && SafeLight.near(this.level(), player.position()) == null;
	}

	private void poiseAt(Player player) {
		this.prey = player;
		this.enter(Mood.POISED);
		this.playSound(SoundEvents.CONDUIT_DEACTIVATE, 1.6F, 0.6F);
	}

	private void poise() {
		if (this.prey == null || !this.prey.isAlive() || this.prey.isRemoved()) {
			this.enter(Mood.LURKING);
			return;
		}

		this.aim = this.prey.getEyePosition().add(0, -0.4, 0);
		this.face(this.aim, 14);
		// Draws back a little, as anything does before it jumps.
		this.setDeltaMovement(this.getDeltaMovement().add(this.position().subtract(this.aim).normalize().scale(0.004)));
		if (this.moodTicks >= WIND_UP) {
			this.enter(Mood.STRIKING);
			this.playSound(SoundEvents.DOLPHIN_ATTACK, 1.4F, 0.5F);
			this.setDeltaMovement(this.aim.subtract(this.getEyePosition()).normalize().scale(STRIKE_SPEED));
		}
	}

	private void strike(ServerLevel level) {
		if (!this.bitten) {
			for (Player player : level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(0.35), p -> this.canAttack(p) && !p.isCreative() && !p.isSpectator())) {
				this.bitten = true;
				this.doHurtTarget(player);
				this.playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.0F, 0.7F);
			}
		}

		if (this.moodTicks >= STRIKE_TICKS || this.bitten || this.horizontalCollision && this.moodTicks > 2) {
			this.slipAwayFrom(this.prey == null ? this.position().add(this.getForward()) : this.prey.position());
		}
	}

	private void slipAwayFrom(Vec3 from) {
		Vec3 away = this.position().subtract(from).multiply(1, 0, 1);
		if (away.lengthSqr() < 0.01) {
			away = this.getForward().multiply(1, 0, 1).add(0.1, 0, 0);
		}

		// Off to one side as much as straight back.
		away = away.normalize().yRot((this.random.nextFloat() - 0.5F) * 1.6F).scale(13 + this.random.nextInt(6));
		this.perch = this.position().add(away.x, this.random.nextInt(5) - 2, away.z);
		this.prey = null;
		this.enter(Mood.SLIPPING_AWAY);
	}

	private void slipAway() {
		this.swimTowards(this.perch, 0.03);
		if (this.moodTicks > 70 + this.getId() % 30 || this.moodTicks > 30 && this.horizontalCollision) {
			this.perch = this.position();
			this.enter(Mood.LURKING);
		}
	}

	private void swimTowards(Vec3 point, double push) {
		Vec3 way = point.subtract(this.position());
		if (way.lengthSqr() > 0.05) {
			this.setDeltaMovement(this.getDeltaMovement().add(way.normalize().scale(Math.min(push, way.length() * 0.02))));
		}
		if (way.horizontalDistanceSqr() > 2.5) {
			this.face(point, 5);
		}
	}

	private void face(Vec3 point, float fastest) {
		Vec3 way = point.subtract(this.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		float pitch = (float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()));
		this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, fastest));
		this.setXRot(Mth.approachDegrees(this.getXRot(), Mth.clamp(pitch, -60F, 60F), fastest));
	}

	@Override
	public boolean hurt(DamageSource source, float damage) {
		boolean hurt = super.hurt(source, damage);
		if (hurt && this.isAlive() && this.mood() == Mood.LURKING && source.getEntity() instanceof Player player && !player.isCreative()) {
			this.poiseAt(player);
		}

		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (source.getEntity() instanceof ServerPlayer player) {
			VoyageGoals.award(player, "lanternjaw");
		}
	}

	@Override
	public void aiStep() {
		this.setNoGravity(this.isInWater());
		super.aiStep();
		if (this.level().isClientSide()) {
			this.oldGape = this.gape;
			float wanted = switch (this.mood()) {
				case LURKING -> 0.18F + 0.05F * Mth.sin(this.tickCount * 0.08F);
				case POISED -> 0.55F;
				case STRIKING -> 1;
				case SLIPPING_AWAY -> 0;
			};
			this.gape += (wanted - this.gape) * (this.mood() == Mood.STRIKING ? 0.6F : 0.2F);
			if (this.isLit() && this.random.nextInt(14) == 0) {
				Vec3 lure = this.lurePosition();
				this.level().addParticle(ParticleTypes.GLOW, lure.x, lure.y, lure.z, 0, 0.01, 0);
			}
		}
	}

	public Vec3 lurePosition() {
		return this.position().add(this.getForward().multiply(1, 0, 1).normalize().scale(1.25)).add(0, 1.75, 0);
	}

	@Override
	public void travel(Vec3 input) {
		if (!this.isInWater()) {
			super.travel(input);
			return;
		}
		this.move(MoverType.SELF, this.getDeltaMovement());
		this.setDeltaMovement(this.getDeltaMovement().scale(this.mood() == Mood.STRIKING ? 0.97 : 0.9));
	}

	/** Swims where it points, all in one piece. */
	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				Lanternjaw.this.yHeadRot = Lanternjaw.this.getYRot();
				Lanternjaw.this.yBodyRot = Lanternjaw.this.getYRot();
			}
		};
	}

	@Override
	public int getMaxHeadXRot() {
		return 60;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return true;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	/** It stays out of the vents. */
	@Override
	public void onInsideBubbleColumn(boolean dragDown) {
	}

	@Override
	public boolean checkSpawnObstruction(LevelReader level) {
		return level.isUnobstructed(this);
	}

	@Override
	public float getWalkTargetValue(BlockPos pos, LevelReader level) {
		return 0;
	}

	/** Says nothing at all while its light is on. */
	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.GUARDIAN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.GUARDIAN_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.6F + this.random.nextFloat() * 0.1F;
	}
}
