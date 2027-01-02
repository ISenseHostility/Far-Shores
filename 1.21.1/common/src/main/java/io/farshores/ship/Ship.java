package io.farshores.ship;

import io.farshores.ModContent;
import io.farshores.current.CurrentRider;
import io.farshores.platform.Nbt;
import io.farshores.storm.Gales;
import io.farshores.storm.GreatWave;
import io.farshores.storm.SeaClock;
import io.farshores.storm.Storm;
import io.farshores.voyage.VoyageGoals;
import io.farshores.voyage.Voyages;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A sloop, built on the water a piece at a time. The server sails her, whoever is at the wheel; everyone's
 * own game works out how she heaves and heels from the same sea and the same wind.
 */
public class Ship extends Entity implements ContainerEntity {
	public static final int PLANKS = 48;
	public static final int LOGS = 6;
	public static final int WOOL = 16;
	private static final int HOLD = 54;
	/** One a second, for as long as a slow game may take to load. */
	private static final int WELCOMES = 30;

	private static final EntityDataAccessor<Integer> DATA_PLANKS = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LOGS = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_WOOL = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_HULL_TONE = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SPAR_TONE = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_SAIL_COLOR = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_HOLD = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_LAMP = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> DATA_HEADING = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.FLOAT);
	/** How much sail is set: none, half or all of it. */
	private static final EntityDataAccessor<Integer> DATA_SAIL = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_RUDDER = SynchedEntityData.defineId(Ship.class, EntityDataSerializers.INT);

	/** Blocks a tick with everything set and a fair wind: about twelve a second. */
	private static final double PACE = 0.6;
	/** However much wind, current and following sea there is. */
	private static final double FASTEST = 0.85;
	private static final double FOLLOWING_SEA = 0.32;
	private static final double BACKING = -0.1;
	private static final double BOW_ON = 0.64;

	private static final Map<Level, List<Ship>> SHIPS = Collections.synchronizedMap(new WeakHashMap<>());

	private ResourceLocation planksOf = ShipPlans.PLAIN.planks();
	private ResourceLocation logsOf = ShipPlans.PLAIN.logs();
	private @Nullable UUID owner;
	private NonNullList<ItemStack> hold = NonNullList.withSize(HOLD, ItemStack.EMPTY);
	private final Map<UUID, Vec3> places = new HashMap<>();
	/** How often each of those has been put back there, without an answer. */
	private final Map<UUID, Integer> welcomes = new HashMap<>();

	private float heading;
	private float headingBound;
	private int headingSteps;
	private Vec3 bound = Vec3.ZERO;
	private int boundSteps;
	private double speed;
	private float turning;
	private Vec3 drift = Vec3.ZERO;
	private double fall;
	private boolean aground;
	private boolean pushing;
	private boolean stopping;
	private int forSail;
	private boolean keyUp;
	private boolean keyDown;
	private int abandoned;
	private int blows;
	private int sinceBlow;
	private int handsOff;

	private ShipPose pose = new ShipPose(0, 0, 0, 0, 0, 0);
	private ShipPose poseBefore = this.pose;
	/** How she lay when everyone aboard was last moved along with her. */
	private ShipPose footing = this.pose;
	private float heel;
	private float lurch;
	/** The sail as it is drawn, following what has been ordered. */
	public float hoisted;
	public float hoistedBefore;
	/** Degrees the boom has swung out, to port if above nothing. */
	public float swing;
	public float swingBefore;
	/** Degrees the wheel has been turned, as it is drawn. */
	public float wheel;
	public float wheelBefore;
	private float leeward = 1;

	public Ship(EntityType<? extends Ship> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(DATA_PLANKS, 0).define(DATA_LOGS, 0).define(DATA_WOOL, 0).define(DATA_HULL_TONE, 0xFFFFFF).define(DATA_SPAR_TONE, 0xFFFFFF).define(DATA_SAIL_COLOR, DyeColor.WHITE.getId())
			.define(DATA_HOLD, false).define(DATA_LAMP, false).define(DATA_HEADING, 0F).define(DATA_SAIL, 0).define(DATA_RUDDER, 0);
	}

	// ---- What there is of her

	public int planks() {
		return this.entityData.get(DATA_PLANKS);
	}

	public int hullTone() {
		return this.entityData.get(DATA_HULL_TONE);
	}

	public int sparTone() {
		return this.entityData.get(DATA_SPAR_TONE);
	}

	public DyeColor sailColor() {
		return DyeColor.byId(this.entityData.get(DATA_SAIL_COLOR));
	}

	/** Planked all over, and fit to stand on. */
	public boolean isDecked() {
		return this.planks() >= PLANKS;
	}

	/** 0 to 1: how much of the planking is done. */
	public float planked() {
		return this.planks() / (float) PLANKS;
	}

	public float masted() {
		return this.entityData.get(DATA_LOGS) / (float) LOGS;
	}

	public float canvassed() {
		return this.entityData.get(DATA_WOOL) / (float) WOOL;
	}

	public boolean hasMast() {
		return this.entityData.get(DATA_LOGS) >= LOGS;
	}

	public boolean isBuilt() {
		return this.isDecked() && this.hasMast() && this.entityData.get(DATA_WOOL) >= WOOL;
	}

	public boolean hasHold() {
		return this.entityData.get(DATA_HOLD);
	}

	public boolean hasLamp() {
		return this.entityData.get(DATA_LAMP);
	}

	public int sail() {
		return this.entityData.get(DATA_SAIL);
	}

	public int rudder() {
		return this.entityData.get(DATA_RUDDER);
	}

	/** Blocks a tick, along the way she points. */
	public double speed() {
		return this.speed;
	}

	public @Nullable UUID owner() {
		return this.owner;
	}

	/** Whether this player may pack her up or rename her. */
	private boolean answersTo(Player player) {
		return this.owner == null || this.owner.equals(player.getUUID()) || player.hasInfiniteMaterials();
	}

	public void launch(ShipPlans plans) {
		this.planksOf = plans.planks();
		this.logsOf = plans.logs();
		this.entityData.set(DATA_PLANKS, PLANKS);
		this.entityData.set(DATA_LOGS, LOGS);
		this.entityData.set(DATA_WOOL, WOOL);
		this.entityData.set(DATA_SAIL_COLOR, plans.sail().getId());
		this.entityData.set(DATA_HOLD, plans.hold());
		this.entityData.set(DATA_LAMP, plans.lamp());
		this.setCustomName(plans.name().orElse(null));
		this.tone();
	}

	/** Takes her back to an earlier stage of her building. */
	public void unbuild(int planks, int logs, int wool) {
		this.entityData.set(DATA_PLANKS, planks);
		this.entityData.set(DATA_LOGS, logs);
		this.entityData.set(DATA_WOOL, wool);
		this.entityData.set(DATA_HOLD, false);
		this.entityData.set(DATA_LAMP, false);
	}

	public ShipPlans plans() {
		return new ShipPlans(this.planksOf, this.logsOf, this.sailColor(), this.hasHold(), this.hasLamp(), java.util.Optional.ofNullable(this.getCustomName()));
	}

	private void tone() {
		this.entityData.set(DATA_HULL_TONE, WoodTones.of(this.planksOf));
		this.entityData.set(DATA_SPAR_TONE, WoodTones.of(this.logsOf));
	}

	/** Sets her on the water. */
	public void setAfloat(double x, double y, double z, float heading, @Nullable Player owner) {
		this.setPos(x, y, z);
		this.setHeading(heading);
		this.setOldPosAndRot();
		this.owner = owner == null ? null : owner.getUUID();
		this.footing = this.pose = this.poseBefore = new ShipPose(x, y, z, heading, 0, 0);
	}

	private void setHeading(float heading) {
		this.heading = Mth.wrapDegrees(heading);
		this.setYRot(this.heading);
		if (!this.level().isClientSide()) {
			this.entityData.set(DATA_HEADING, this.heading);
		}
	}

	/** Every ship in this level that is loaded. */
	public static List<Ship> about(Level level) {
		List<Ship> ships = SHIPS.get(level);
		return ships == null ? List.of() : ships;
	}

	/** The ship this one is on, whether at the wheel or on deck. */
	public static @Nullable Ship under(Entity sailor) {
		if (sailor.getVehicle() instanceof Ship ship) {
			return ship;
		}
		Seat seat = Seat.of(sailor);
		return seat == null ? null : seat.ship;
	}

	public @Nullable Player helmsman() {
		return this.getFirstPassenger() instanceof Player player ? player : null;
	}

	/** Every player on board. */
	public List<Player> crew() {
		List<Player> crew = new ArrayList<>();
		for (Player player : this.level().players()) {
			if (under(player) == this) {
				crew.add(player);
			}
		}
		return crew;
	}

	public Vec3 ahead() {
		return Vec3.directionFromRotation(0, this.heading);
	}

	public ShipPose pose() {
		return this.pose;
	}

	public ShipPose pose(float partialTicks) {
		return partialTicks >= 1 ? this.pose : this.poseBefore.lerp(this.pose, partialTicks);
	}

	public ShipPose poseBefore() {
		return this.poseBefore;
	}

	public ShipPose footing() {
		return this.footing;
	}

	/** Called once everyone has been moved along to where she is now. */
	public void carriedAll() {
		this.footing = this.pose;
	}

	// ---- Afloat

	/** Where she is going, as the server last said. She gets there over a few ticks. */
	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		this.bound = new Vec3(x, y, z);
		this.boundSteps = Glide.ticks(this.boundSteps);
	}

	@Override
	public double lerpTargetX() {
		return this.boundSteps > 0 ? this.bound.x : this.getX();
	}

	@Override
	public double lerpTargetY() {
		return this.boundSteps > 0 ? this.bound.y : this.getY();
	}

	@Override
	public double lerpTargetZ() {
		return this.boundSteps > 0 ? this.bound.z : this.getZ();
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);
		if (DATA_HEADING.equals(data) && this.level().isClientSide()) {
			this.headingBound = this.entityData.get(DATA_HEADING);
			this.headingSteps = Glide.ticks(this.headingSteps);
			if (this.tickCount == 0) {
				this.heading = this.headingBound;
				this.headingSteps = 0;
			}
		}
	}

	@Override
	public void tick() {
		super.tick();
		List<Ship> ships = SHIPS.computeIfAbsent(this.level(), level -> new CopyOnWriteArrayList<>());
		if (!ships.contains(this)) {
			ships.removeIf(Entity::isRemoved);
			ships.add(this);
			this.footing = this.pose = this.poseBefore = new ShipPose(this.getX(), this.getY(), this.getZ(), this.heading, 0, 0);
			this.hoisted = this.hoistedBefore = this.sail() / 2F;
		}

		this.poseBefore = this.pose;
		this.hoistedBefore = this.hoisted;
		this.hoisted = Mth.approach(this.hoisted, this.sail() / 2F, 0.022F);
		if (this.level() instanceof ServerLevel level) {
			this.sail(level);
			this.pose = this.lie();
			Deck.carryAll(this, this.footing, this.pose);
			this.carriedAll();
			this.keepWatch(level);
		} else {
			if (this.boundSteps > 0) {
				this.setPos(this.position().lerp(this.bound, 1.0 / this.boundSteps--));
			}
			if (this.headingSteps > 0) {
				this.heading = Mth.wrapDegrees(this.heading + Mth.wrapDegrees(this.headingBound - this.heading) / this.headingSteps--);
			}
			this.setYRot(this.heading);
			Vec3 moved = new Vec3(this.getX() - this.xo, 0, this.getZ() - this.zo);
			this.speed = moved.dot(this.ahead());
			this.turning = Mth.wrapDegrees(this.heading - this.poseBefore.yaw);
			this.pose = this.lie();
			this.trim();
		}
	}

	/** Lets the boom swing with the wind. */
	private void trim() {
		Vec3 wind = this.pose.unturn(Breeze.at(this.level(), this.getX(), this.getZ())).normalize();
		if (Math.abs(wind.x) > 0.12) {
			this.leeward = (float) Math.signum(wind.x);
		}
		double out = wind.z >= 0 ? Mth.lerp(wind.z, 36, 62) : Mth.lerp(-wind.z, 36, 7);
		this.wheelBefore = this.wheel;
		this.wheel = Mth.lerp(0.12F, this.wheel, this.rudder() * -170);
		this.swingBefore = this.swing;
		this.swing = Mth.lerp(0.07F, this.swing, (float) (out * this.leeward * Math.min(1, 0.25 + this.hoisted)));
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && !this.level().isClientSide()) {
			Containers.dropContents(this.level(), this, this);
		}
		if (reason.shouldDestroy() && this.owner != null && this.level() instanceof ServerLevel level) {
			Voyages.get(level).lostShip(this.owner, this.getUUID());
		}
		super.remove(reason);
		List<Ship> ships = SHIPS.get(this.level());
		if (ships != null) {
			ships.remove(this);
		}
	}

	/** How she lies on the sea just now. The same sums come out the same everywhere, near enough, so nothing has to be sent. */
	private ShipPose lie() {
		Level level = this.level();
		// Where everything will be when this tick has been drawn.
		double time = SeaClock.now(level) + 1;
		Vec3 ahead = this.ahead();
		Vec3 port = new Vec3(ahead.z, 0, -ahead.x);
		double rough = Gales.at(level, this.getX(), this.getZ()).strength();
		double lively = 1 + 1.8 * rough;
		double roll = Math.sin(time * 0.057 + this.getId()) * 0.9 * lively;
		double pitch = Math.sin(time * 0.041 + this.getId() * 2) * 0.55 * lively;
		double rise = Math.sin(time * 0.049 + this.getId() * 3) * 0.02 * lively;

		// The wind leans her over, and so does turning.
		Vec3 wind = Breeze.at(level, this.getX(), this.getZ());
		float press = (float) (-wind.dot(port) * -4.5 * this.hoisted - this.turning * 1.6 * Math.min(1, Math.abs(this.speed) / 0.4));
		this.heel = Mth.lerp(0.06F, this.heel, press);
		this.lurch *= 0.95F;
		roll += this.heel + this.lurch * Math.sin(time * 0.35);

		if (rough > 0.05) {
			double[] along = {-4.6, -3.2, -1.6, 0, 1.6, 3.2, 4.6};
			double[] height = new double[along.length];
			double highest = 0;
			for (int i = 0; i < along.length; i++) {
				height[i] = GreatWave.heightAt(level, time, this.getX() + ahead.x * along[i], this.getZ() + ahead.z * along[i]);
				highest = Math.max(highest, height[i]);
			}
			double toPort = GreatWave.heightAt(level, time, this.getX() + port.x * 2.2, this.getZ() + port.z * 2.2);
			double toStarboard = GreatWave.heightAt(level, time, this.getX() - port.x * 2.2, this.getZ() - port.z * 2.2);
			highest = Math.max(highest, Math.max(toPort, toStarboard));
			if (highest > 0.01) {
				double slope = (height[5] - height[1]) / (along[5] - along[1]);
				double across = Math.clamp((toPort - toStarboard) / 4.4, -0.45, 0.45);
				// As high as it takes for no part of the crest to come over the rail.
				double lift = 0;
				for (int i = 0; i < along.length; i++) {
					lift = Math.max(lift, height[i] - slope * along[i]);
				}
				rise += Math.max(0, Math.max(lift, Math.max(toPort, toStarboard) - Math.abs(across) * 2.2) - 0.3 * Math.min(1, highest));
				pitch += Math.toDegrees(Math.atan(slope));
				roll -= Math.toDegrees(Math.atan(across));
			}
		}

		return new ShipPose(this.getX(), this.getY() + rise, this.getZ(), this.heading, (float) pitch, (float) roll);
	}

	// ---- Under sail, on the server

	private void sail(ServerLevel level) {
		Player helmsman = this.helmsman();
		boolean backing = this.takeOrders(helmsman);
		Vec3 ahead = this.ahead();
		Vec3 wind = Breeze.at(level, this.getX(), this.getZ());
		boolean calm = helmsman != null && helmsman.hasEffect(ModContent.STILLNESS);

		double strength = Math.min(1.35, wind.length());
		double wanted = this.sail() / 2.0 * PACE * strength * Breeze.drive(wind.normalize().dot(ahead));
		if (backing) {
			wanted = BACKING;
		}
		if (helmsman != null && helmsman.hasEffect(ModContent.FOLLOWING_SEA)) {
			wanted += FOLLOWING_SEA;
		}
		if (this.aground) {
			wanted = 0;
		}
		this.speed += (wanted - this.speed) * (this.stopping ? 0.09 : wanted > this.speed ? 0.022 : 0.032);

		float full = (float) (0.5 + 1.4 * Math.min(1, Math.abs(this.speed) / 0.35));
		this.turning = Mth.lerp(0.1F, this.turning, this.aground ? 0 : this.rudder() * full);
		if (Math.abs(this.turning) < 0.01F) {
			this.turning = 0;
		}

		// Currents and storms carry her too, but only while someone is sailing her. Left alone she stays put.
		Vec3 carried = Vec3.ZERO;
		if (helmsman != null || this.sail() > 0) {
			// Whichever is stronger, never both, as it is for boats.
			Vec3 current = CurrentRider.push(CurrentRider.flowAt(level, this.getX(), this.getY() - 0.2, this.getZ()), ahead).scale(8);
			Vec3 storm = calm ? Vec3.ZERO : Gales.push(Gales.at(level, this.getX(), this.getZ()), ahead).scale(4);
			carried = current.lengthSqr() > storm.lengthSqr() ? current : storm;
		}
		this.drift = this.drift.lerp(carried, 0.035);

		Vec3 way = ahead.scale(this.speed).add(this.drift);
		if (way.horizontalDistance() > FASTEST) {
			way = way.normalize().scale(FASTEST);
		} else if (way.horizontalDistance() < 0.0015) {
			way = Vec3.ZERO;
		}
		this.moveBy(level, way.x, way.z, this.turning);
		this.floats(level);
		this.setDeltaMovement(this.getX() - this.xo, 0, this.getZ() - this.zo);
	}

	/** Reads the helmsman's keys. Returns whether to back her off. */
	private boolean takeOrders(@Nullable Player helmsman) {
		// Which keys are held: the game sends the way they push.
		float across = helmsman == null ? 0 : helmsman.xxa;
		float along = helmsman == null ? 0 : helmsman.zza;
		int rudder = across < -0.01F ? 1 : across > 0.01F ? -1 : 0;
		this.entityData.set(DATA_RUDDER, rudder);
		boolean up = along > 0.01F;
		boolean down = along < -0.01F;
		// Each press is one step; holding it goes on to the next.
		this.forSail = up && this.keyUp || down && this.keyDown ? this.forSail + 1 : 0;
		boolean step = up && !this.keyUp || down && !this.keyDown || this.forSail >= 16;
		boolean backing = down && this.sail() == 0 && (this.keyDown || !step);
		if (step) {
			this.forSail = 0;
			int sail = this.sail() + (up ? 1 : -1);
			if (sail >= 0 && sail <= 2) {
				this.setSail(sail);
				this.report(helmsman);
			}
		}
		this.keyUp = up;
		this.keyDown = down;
		return backing;
	}

	public void setSail(int sail) {
		if (sail == this.sail() || !this.isBuilt()) {
			return;
		}
		boolean more = sail > this.sail();
		this.entityData.set(DATA_SAIL, sail);
		this.stopping = false;
		this.playSound(more ? SoundEvents.ARMOR_EQUIP_ELYTRA.value() : Knocks.WOOL_PLACE, 1.6F, more ? 0.55F : 0.6F);
		this.playSound(SoundEvents.WOODEN_TRAPDOOR_OPEN, 0.5F, 0.5F);
	}

	private void report(Player player) {
		Component sail = Component.translatable("ship.farshores.sail." + this.sail());
		if (this.sail() == 0) {
			player.displayClientMessage(sail, true);
			return;
		}

		Vec3 wind = Breeze.at(this.level(), this.getX(), this.getZ());
		double with = wind.normalize().dot(this.ahead());
		String from = with > 0.6 ? "astern" : with > -0.35 ? "abeam" : "ahead";
		player.displayClientMessage(Component.translatable("ship.farshores.sail.wind", sail, Component.translatable("ship.farshores.wind." + from)), true);
	}

	private void floats(ServerLevel level) {
		double surface = Double.NEGATIVE_INFINITY;
		int wet = 0;
		double[] spots = {0, 3.2, -3.2};
		for (double along : spots) {
			Vec3 spot = this.position().add(this.ahead().scale(along));
			double there = surfaceAt(level, spot.x, this.getY(), spot.z);
			if (!Double.isNaN(there)) {
				surface = Math.max(surface, there);
				wet++;
			}
		}

		if (wet == 0) {
			this.fall = Math.max(this.fall - 0.04, -1.2);
			double down = this.fall;
			while (down < -0.01 && this.touching(level, this.getX(), this.getY() + down, this.getZ(), this.heading) > 0) {
				down *= 0.5;
			}
			if (down >= -0.01) {
				this.fall = 0;
				down = 0;
			}
			this.aground = down == 0;
			this.setPos(this.getX(), this.getY() + down, this.getZ());
			return;
		}

		this.aground = false;
		this.fall = 0;
		double rise = Math.clamp((surface - this.getY()) * 0.3, -0.4, 0.3);
		if (Math.abs(rise) > 1.0E-4) {
			this.setPos(this.getX(), this.getY() + rise, this.getZ());
		}
	}

	/** The top of the water there, or NaN. */
	static double surfaceAt(Level level, double x, double y, double z) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dy = 2; dy >= -2; dy--) {
			pos.set(Mth.floor(x), Mth.floor(y) + dy, Mth.floor(z));
			FluidState fluid = level.getFluidState(pos);
			if (fluid.is(FluidTags.WATER) && !level.getFluidState(pos.above()).is(FluidTags.WATER)) {
				return pos.getY() + fluid.getHeight(level, pos);
			}
		}
		return Double.NaN;
	}

	// ---- Hull against land

	/** How many places along her hull would be inside something solid. */
	private int touching(Level level, double x, double y, double z, float heading) {
		// Most of the time there is nothing anywhere near.
		AABB all = new AABB(x - 5.6, y - 0.55, z - 5.6, x + 5.6, y + 1.3, z + 5.6);
		if (level.noBlockCollision(null, all)) {
			return 0;
		}

		int hits = 0;
		Vec3 ahead = Vec3.directionFromRotation(0, heading);
		for (int along = -5; along <= 5; along++) {
			double beam = Math.max(0, Hull.beam(along) - 0.35);
			for (int side = beam < 0.4 ? 0 : -1; side <= (beam < 0.4 ? 0 : 1); side++) {
				double px = x + ahead.x * along + ahead.z * side * beam;
				double pz = z + ahead.z * along - ahead.x * side * beam;
				AABB box = new AABB(px - 0.35, y - 0.55, pz - 0.35, px + 0.35, y + 1.3, pz + 0.35);
				if (!level.noBlockCollision(null, box) && !this.brushesAside(level, box)) {
					hits++;
				}
			}
		}
		return hits;
	}

	/** Lily pads do not stop a ship. */
	private boolean brushesAside(Level level, AABB box) {
		List<BlockPos> pads = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			if (level.getBlockState(pos).getBlock() instanceof WaterlilyBlock) {
				pads.add(pos.immutable());
			} else if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				return false;
			}
		}
		if (this.pushing) {
			pads.forEach(pad -> level.destroyBlock(pad, true, this));
		}
		return !pads.isEmpty();
	}

	/** Whether there is water enough for her there, and nothing in the way. */
	public static boolean fits(Level level, double x, double y, double z, float heading) {
		Vec3 ahead = Vec3.directionFromRotation(0, heading);
		for (double along : new double[] {-4.5, -2, 0, 2, 4.5}) {
			if (Double.isNaN(surfaceAt(level, x + ahead.x * along, y, z + ahead.z * along))) {
				return false;
			}
		}
		return new Ship(ModContent.SHIP, level).touching(level, x, y, z, heading) == 0;
	}

	private void moveBy(ServerLevel level, double dx, double dz, float turn) {
		if (dx != 0 || dz != 0 || turn != 0) {
			this.pushing = true;
			this.tryToMove(level, dx, dz, turn);
			this.pushing = false;
		}
	}

	private void tryToMove(ServerLevel level, double dx, double dz, float turn) {

		double x = this.getX();
		double y = this.getY();
		double z = this.getZ();
		float turned = this.heading + turn;
		int now = -1;
		// All of it; else only along; else only round; else sideways past whatever it is.
		double[][] tries = {{dx, dz, 1}, {dx, dz, 0}, {0, 0, 1}, {dx, 0, 0}, {0, dz, 0}};
		for (int i = 0; i < tries.length; i++) {
			float to = tries[i][2] > 0 ? turned : this.heading;
			int hits = this.touching(level, x + tries[i][0], y, z + tries[i][1], to);
			if (hits > 0 && now < 0) {
				now = this.touching(level, x, y, z, this.heading);
			}
			// Already stuck in something, she may still work her way out of it.
			if (hits == 0 || hits < now || hits == now && i == 0) {
				this.setPos(x + tries[i][0], y, z + tries[i][1]);
				this.setHeading(to);
				if (i > 0) {
					this.bump(i == 1 ? 1 : 0.6, tries[i][2] > 0);
				}
				return;
			}
		}
		this.bump(0, false);
	}

	private void bump(double keeps, boolean turns) {
		if (keeps < 1 && Math.abs(this.speed) > 0.12) {
			this.playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.7F, 0.6F);
			this.lurch += (float) (this.speed * 6);
		}
		this.speed *= keeps;
		this.drift = this.drift.scale(keeps);
		if (!turns) {
			this.turning = 0;
		}
	}

	// ---- Looking after herself

	private void keepWatch(ServerLevel level) {
		if (this.blows > 0 && ++this.sinceBlow > 60) {
			this.blows = 0;
		}
		List<Player> crew = this.crew();
		// She never sails off without anyone.
		this.abandoned = crew.isEmpty() ? this.abandoned + 1 : 0;
		if (this.sail() > 0 && this.abandoned > 40) {
			this.setSail(0);
			this.stopping = true;
		}

		if (this.sail() > 0 && this.helmsman() == null) {
			if (this.tickCount % 4 == 0 && this.landAhead(level)) {
				this.setSail(0);
				this.stopping = true;
				this.playSound(SoundEvents.BELL_BLOCK, 1.5F, 1.2F);
				for (Player player : crew) {
					player.displayClientMessage(Component.translatable("ship.farshores.land"), true);
				}
			}
			this.handsOff = crew.isEmpty() ? 0 : this.handsOff + 1;
			if (this.handsOff == 200) {
				for (Player player : crew) {
					VoyageGoals.award((ServerPlayer) player, "hands_off");
				}
			}
		} else {
			this.handsOff = 0;
		}

		if (this.tickCount % 20 == 0) {
			if (this.hasHold()) {
				crew.forEach(player -> Voyages.get(level).sailed(player.getUUID(), this.getUUID()));
			}
			if (this.owner != null) {
				Voyages voyages = Voyages.get(level);
				if (this.helmsman() != null && this.owner.equals(this.helmsman().getUUID())) {
					voyages.callsShip(this.owner, this.getUUID(), this.blockPosition(), this.getName().getString());
				}
				voyages.sawShip(this.owner, this.getUUID(), this.blockPosition(), this.getName().getString());
			}
			if (!this.places.isEmpty()) {
				this.welcomeBack(level);
			}
		}
	}

	private boolean landAhead(ServerLevel level) {
		Vec3 way = this.getDeltaMovement();
		if (way.horizontalDistance() < 0.03) {
			way = this.ahead().scale(0.05);
		}
		double reach = 5 + way.horizontalDistance() * 16;
		Vec3 on = way.normalize();
		for (double off = 3; off <= reach; off += 3) {
			if (this.touching(level, this.getX() + on.x * off, this.getY(), this.getZ() + on.z * off, this.heading) > 0) {
				return true;
			}
		}
		return false;
	}

	void keepPlaceFor(Player player, Vec3 at) {
		this.places.put(player.getUUID(), at);
	}

	/** Puts those who left the game on board back in their place. Their own game may still be loading and miss it, so not just once. */
	private void welcomeBack(ServerLevel level) {
		this.places.entrySet().removeIf(place -> {
			if (!(level.getPlayerByUUID(place.getKey()) instanceof ServerPlayer player) || player.tickCount <= 20) {
				return false;
			}
			if (!player.isAlive() || player.isPassenger() || player.isSpectator() || player.distanceToSqr(this) >= 128 * 128) {
				return true;
			}

			Seat seat = Seat.of(player);
			if (seat != null && (seat.ship != this || seat.answered) || this.welcomes.merge(place.getKey(), 1, Integer::sum) > WELCOMES) {
				return true;
			}
			Deck.board(player, this, place.getValue());
			return false;
		});
		this.welcomes.keySet().retainAll(this.places.keySet());
	}

	/** A great wave has reached her. Bow or stern to it, she goes over the top. */
	public void meet(ServerLevel level, Vec3 way) {
		boolean bowOn = Math.abs(this.ahead().dot(way)) >= BOW_ON;
		level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 2, this.getZ(), 120, 3.5, 0.6, 3.5, 0.3);
		level.playSound(null, this.blockPosition(), bowOn ? SoundEvents.DOLPHIN_JUMP : SoundEvents.GENERIC_SPLASH, SoundSource.WEATHER, bowOn ? 1.4F : 2, bowOn ? 0.5F : 0.55F);
		if (!bowOn) {
			// Knocked down, but not over: she is too heavy for that.
			this.speed *= 0.2;
			this.lurch = 14;
			if (this.sail() > 0) {
				this.setSail(0);
			}
		}
		for (Player player : this.crew()) {
			if (bowOn) {
				VoyageGoals.award((ServerPlayer) player, "bow_on");
			} else {
				player.displayClientMessage(Component.translatable("storm.farshores.broadside.ship"), true);
			}
		}
	}

	// ---- Hands on her

	@Override
	public InteractionResult interactAt(Player player, Vec3 location, InteractionHand hand) {
		if (player.isSpectator()) {
			return InteractionResult.PASS;
		}

		ItemStack held = player.getItemInHand(hand);
		if (!this.isBuilt()) {
			return this.build(player, held, hand);
		}

		InteractionResult fitted = this.fitOut(player, held);
		if (fitted != InteractionResult.PASS) {
			return fitted;
		}

		Vec3 at = this.pose.toLocal(this.position().add(location));
		boolean aboard = under(player) == this;
		Hull.Part part = nearest(at);
		if (!aboard) {
			if (player instanceof ServerPlayer sailor) {
				Deck.board(sailor, this, Hull.inside(at));
				this.playSound(Knocks.WOOD_STEP, 0.6F, 0.9F);
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isPassenger() || part == Hull.Part.HULL) {
			return InteractionResult.PASS;
		}
		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		switch (part) {
			case HELM -> this.takeHelm(player);
			case HATCH -> {
				if (this.hasHold()) {
					player.openMenu(this);
					this.playSound(SoundEvents.BARREL_OPEN, 0.6F, 0.8F);
				} else {
					player.displayClientMessage(Component.translatable("ship.farshores.wants.barrel"), true);
				}
			}
			case MAST -> {
				this.setSail(this.sail() == 0 ? 2 : 0);
				this.report(player);
			}
			default -> {
			}
		}
		return InteractionResult.SUCCESS;
	}

	/** What was meant by touching her there: a hand near the wheel is on the wheel. */
	private static Hull.Part nearest(Vec3 at) {
		Hull.Part part = Hull.at(at, true);
		if (part != null && part != Hull.Part.HULL) {
			return part;
		}
		if (Math.abs(at.x) < 0.75 && Math.abs(at.z - Hull.WHEEL) < 0.5 && at.y > Hull.DECK + 0.15) {
			return Hull.Part.HELM;
		}
		if (Math.abs(at.x) < Hull.HATCH_WIDTH + 0.15 && at.z > Hull.HATCH_AFT - 0.15 && at.z < Hull.HATCH_FORE + 0.15 && at.y > Hull.DECK - 0.2) {
			return Hull.Part.HATCH;
		}
		return Math.abs(at.x) < 0.45 && Math.abs(at.z - Hull.MAST) < 0.45 && at.y > Hull.DECK + 0.1 ? Hull.Part.MAST : Hull.Part.HULL;
	}

	private void takeHelm(Player player) {
		if (this.helmsman() != null) {
			player.displayClientMessage(Component.translatable("ship.farshores.helm.taken"), true);
		} else if (player.startRiding(this)) {
			player.setYRot(this.heading);
			player.setYHeadRot(this.heading);
			player.displayClientMessage(
				Component.translatable(
					"ship.farshores.helm", Component.keybind("key.forward"), Component.keybind("key.back"), Component.keybind("key.left"), Component.keybind("key.right"), Component.keybind("key.sneak")
				), true
			);
		}
	}

	private InteractionResult build(Player player, ItemStack held, InteractionHand hand) {
		boolean client = this.level().isClientSide();
		EntityDataAccessor<Integer> stage;
		int needed;
		SoundEvent sound;
		if (!this.isDecked()) {
			if (!held.is(ItemTags.PLANKS)) {
				return this.wants(player, hand, "planks", PLANKS - this.planks());
			}
			if (this.planks() == 0 && !client) {
				this.planksOf = BuiltInRegistries.ITEM.getKey(held.getItem());
			}
			stage = DATA_PLANKS;
			needed = PLANKS;
			sound = Knocks.WOOD_PLACE;
		} else if (!this.hasMast()) {
			if (!held.is(ItemTags.LOGS)) {
				return this.wants(player, hand, "logs", LOGS - this.entityData.get(DATA_LOGS));
			}
			if (this.entityData.get(DATA_LOGS) == 0 && !client) {
				this.logsOf = BuiltInRegistries.ITEM.getKey(held.getItem());
			}
			stage = DATA_LOGS;
			needed = LOGS;
			sound = Knocks.WOOD_PLACE;
		} else {
			if (!held.is(ItemTags.WOOL)) {
				return this.wants(player, hand, "wool", WOOL - this.entityData.get(DATA_WOOL));
			}
			if (this.entityData.get(DATA_WOOL) == 0 && !client) {
				DyeColor color = DyeColor.byName(BuiltInRegistries.ITEM.getKey(held.getItem()).getPath().replace("_wool", ""), DyeColor.WHITE);
				this.entityData.set(DATA_SAIL_COLOR, color.getId());
			}
			stage = DATA_WOOL;
			needed = WOOL;
			sound = Knocks.WOOL_PLACE;
		}

		if (!client) {
			int had = this.entityData.get(stage);
			int used = Math.min(needed - had, player.hasInfiniteMaterials() ? needed : held.getCount());
			held.consume(used, player);
			this.entityData.set(stage, had + used);
			this.tone();
			this.playSound(sound, 1.2F, 0.7F + 0.3F * (had + used) / needed);
			if (this.isBuilt()) {
				this.playSound(SoundEvents.BELL_BLOCK, 1.5F, 1);
				player.displayClientMessage(Component.translatable("ship.farshores.built"), true);
				if (player instanceof ServerPlayer builder) {
					VoyageGoals.award(builder, "ship");
				}
			} else {
				String next = !this.isDecked() ? "planks" : !this.hasMast() ? "logs" : "wool";
				int left = !this.isDecked() ? PLANKS - this.planks() : !this.hasMast() ? LOGS - this.entityData.get(DATA_LOGS) : WOOL - this.entityData.get(DATA_WOOL);
				player.displayClientMessage(Component.translatable("ship.farshores.needs." + next, left), true);
			}
		}
		return InteractionResult.SUCCESS;
	}

	private InteractionResult wants(Player player, InteractionHand hand, String what, int count) {
		if (hand == InteractionHand.OFF_HAND || !player.getOffhandItem().isEmpty() && hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (!this.level().isClientSide()) {
			player.displayClientMessage(Component.translatable("ship.farshores.needs." + what, count), true);
		}
		return InteractionResult.PASS;
	}

	/** Everything there is to add or change once she floats. */
	private InteractionResult fitOut(Player player, ItemStack held) {
		boolean client = this.level().isClientSide();
		if (held.is(Items.BARREL) && !this.hasHold()) {
			if (!client) {
				held.consume(1, player);
				this.entityData.set(DATA_HOLD, true);
				this.playSound(SoundEvents.BARREL_CLOSE, 1, 0.8F);
				player.displayClientMessage(Component.translatable("ship.farshores.fitted.hold"), true);
			}
			return InteractionResult.SUCCESS;
		}
		if ((held.is(Items.LANTERN) || held.is(Items.SOUL_LANTERN)) && !this.hasLamp()) {
			if (!client) {
				held.consume(1, player);
				this.entityData.set(DATA_LAMP, true);
				this.playSound(Knocks.LANTERN_PLACE, 1, 1);
				player.displayClientMessage(Component.translatable("ship.farshores.fitted.lamp"), true);
			}
			return InteractionResult.SUCCESS;
		}

		DyeColor dye = held.getItem() instanceof DyeItem pigment ? pigment.getDyeColor() : null;
		if (dye != null && dye != this.sailColor()) {
			if (!client) {
				held.consume(1, player);
				this.entityData.set(DATA_SAIL_COLOR, dye.getId());
				this.playSound(SoundEvents.DYE_USE, 1, 1);
			}
			return InteractionResult.SUCCESS;
		}

		if (held.is(Items.NAME_TAG) && held.has(DataComponents.CUSTOM_NAME)) {
			if (!client) {
				if (this.answersTo(player)) {
					this.setCustomName(held.get(DataComponents.CUSTOM_NAME));
					held.consume(1, player);
					this.playSound(Knocks.WOOD_PLACE, 1, 1.2F);
					player.displayClientMessage(Component.translatable("ship.farshores.named", this.getCustomName()), true);
				} else {
					player.displayClientMessage(Component.translatable("ship.farshores.not_yours"), true);
				}
			}
			return InteractionResult.SUCCESS;
		}

		if (held.is(Items.GLASS_BOTTLE) && player.isSecondaryUseActive()) {
			if (player instanceof ServerPlayer sailor) {
				this.bottle(sailor, held);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	private void bottle(ServerPlayer player, ItemStack held) {
		String refusal = !this.answersTo(player) ? "not_yours" : !this.isEmpty() ? "hold_full" : this.crew().stream().anyMatch(other -> other != player) ? "crew_aboard" : null;
		if (refusal != null) {
			player.displayClientMessage(Component.translatable("ship.farshores." + refusal), true);
			return;
		}

		ItemStack bottled = new ItemStack(ModContent.BOTTLED_SHIP);
		bottled.set(ModContent.SHIP_PLANS, this.plans());
		held.consume(1, player);
		player.getInventory().placeItemBackInInventory(bottled);
		ServerLevel level = player.serverLevel();
		level.playSound(null, this.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.2, this.getZ(), 160, 2.5, 0.2, 2.5, 0.2);
		VoyageGoals.award(player, "bottled_ship");
		this.discard();
	}

	@Override
	public boolean skipAttackInteraction(Entity source) {
		if (!(source instanceof Player player) || !(this.level() instanceof ServerLevel level)) {
			return true;
		}

		if (this.isBuilt()) {
			if (player.hasInfiniteMaterials() && player.isSecondaryUseActive()) {
				this.discard();
			} else {
				this.playSound(Knocks.WOOD_HIT, 0.8F, 0.7F);
				if (++this.blows == 4) {
					player.displayClientMessage(Component.translatable("ship.farshores.solid", Component.keybind("key.sneak")), true);
				}
				this.sinceBlow = 0;
			}
			return true;
		}

		// Not finished yet: knock her apart, and get everything back.
		this.playSound(Knocks.WOOD_HIT, 1, 0.8F);
		this.sinceBlow = 0;
		if (++this.blows >= 4 && this.answersTo(player)) {
			if (!player.hasInfiniteMaterials()) {
				this.giveBack(level, ModContent.KEEL, 1);
				this.giveBack(level, BuiltInRegistries.ITEM.get(this.planksOf), this.planks());
				this.giveBack(level, BuiltInRegistries.ITEM.get(this.logsOf), this.entityData.get(DATA_LOGS));
				this.giveBack(level, BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(this.sailColor().getSerializedName() + "_wool")), this.entityData.get(DATA_WOOL));
			}
			this.playSound(Knocks.WOOD_BREAK, 1.5F, 0.7F);
			this.discard();
		}
		return true;
	}

	private void giveBack(ServerLevel level, Item item, int count) {
		if (count > 0) {
			this.spawnAtLocation(new ItemStack(item, count), 1);
		}
	}

	// ---- At the wheel

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (passenger instanceof ServerPlayer player && player.isAlive() && !this.isRemoved()) {
			// Stays aboard, beside the wheel.
			Seat seat = new Seat(this, Hull.HELM);
			seat.relieved = true;
			Seat.set(player, seat);
		}
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.isBuilt() && passenger instanceof Player && this.getPassengers().isEmpty();
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction moveFunction) {
		if (this.hasPassenger(passenger)) {
			Vec3 at = this.pose.toWorld(Hull.HELM);
			moveFunction.accept(passenger, at.x, at.y, at.z);
			if (passenger instanceof Player player && player.isLocalPlayer()) {
				float by = Mth.wrapDegrees(this.pose.yaw - this.poseBefore.yaw);
				player.setYRot(player.getYRot() + by);
				player.setYHeadRot(player.getYHeadRot() + by);
			}
			passenger.setYBodyRot(this.pose.yaw);
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return this.pose.toWorld(Hull.HELM);
	}

	/** The ship does not leave the world with a player who logs off at the wheel: others may be aboard. */
	@Override
	public boolean hasExactlyOnePlayerPassenger() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) {
		return true;
	}

	@Override
	public ItemStack getPickResult() {
		return new ItemStack(ModContent.KEEL);
	}

	/** All that is drawn of her, not just her hull: mods that leave out what is hidden go by this. */
	@Override
	public AABB getBoundingBoxForCulling() {
		return new AABB(this.pose.x - 8, this.pose.y - 2, this.pose.z - 8, this.pose.x + 8, this.pose.y + 11, this.pose.z + 8);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		double far = 160 * getViewScale();
		return distance < far * far;
	}

	// ---- The hold

	@Override
	public int getContainerSize() {
		return HOLD;
	}

	@Override
	public NonNullList<ItemStack> getItemStacks() {
		return this.hold;
	}

	@Override
	public void clearItemStacks() {
		this.hold = NonNullList.withSize(HOLD, ItemStack.EMPTY);
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.getChestVehicleItem(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		return this.removeChestVehicleItem(slot, count);
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return this.removeChestVehicleItemNoUpdate(slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		this.setChestVehicleItem(slot, stack);
	}

	@Override
	public void setChanged() {
	}

	@Override
	public void clearContent() {
		this.clearChestVehicleContent();
	}

	@Override
	public boolean stillValid(Player player) {
		return this.isChestVehicleStillValid(player);
	}

	@Override
	public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return this.hasHold() && !player.isSpectator() ? ChestMenu.sixRows(id, inventory, this) : null;
	}

	@Override
	public void stopOpen(Player user) {
		this.level().gameEvent(GameEvent.CONTAINER_CLOSE, this.position(), GameEvent.Context.of(user));
	}

	@Override
	public @Nullable ResourceKey<LootTable> getLootTable() {
		return null;
	}

	@Override
	public void setLootTable(@Nullable ResourceKey<LootTable> table) {
	}

	@Override
	public long getLootTableSeed() {
		return 0;
	}

	@Override
	public void setLootTableSeed(long seed) {
	}

	// ---- Kept with the world

	@Override
	protected void addAdditionalSaveData(CompoundTag output) {
		output.putInt("Planks", this.planks());
		output.putInt("Logs", this.entityData.get(DATA_LOGS));
		output.putInt("Wool", this.entityData.get(DATA_WOOL));
		Nbt.store(output, "PlanksOf", ResourceLocation.CODEC, this.planksOf);
		Nbt.store(output, "LogsOf", ResourceLocation.CODEC, this.logsOf);
		Nbt.store(output, "SailColor", DyeColor.CODEC, this.sailColor());
		output.putBoolean("Hold", this.hasHold());
		output.putBoolean("Lamp", this.hasLamp());
		output.putInt("Sail", this.sail());
		output.putFloat("Heading", this.heading);
		output.putDouble("Speed", this.speed);
		if (this.owner != null) {
			output.putUUID("Owner", this.owner);
		}
		ListTag places = new ListTag();
		this.places.forEach((id, at) -> {
			CompoundTag place = new CompoundTag();
			Nbt.store(place, "Who", UUIDUtil.CODEC, id);
			Nbt.store(place, "At", Vec3.CODEC, at);
			places.add(place);
		});
		output.put("Places", places);
		this.addChestVehicleSaveData(output, this.registryAccess());
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag input) {
		this.entityData.set(DATA_PLANKS, Nbt.intOr(input, "Planks", 0));
		this.entityData.set(DATA_LOGS, Nbt.intOr(input, "Logs", 0));
		this.entityData.set(DATA_WOOL, Nbt.intOr(input, "Wool", 0));
		this.planksOf = Nbt.read(input, "PlanksOf", ResourceLocation.CODEC).orElse(ShipPlans.PLAIN.planks());
		this.logsOf = Nbt.read(input, "LogsOf", ResourceLocation.CODEC).orElse(ShipPlans.PLAIN.logs());
		this.entityData.set(DATA_SAIL_COLOR, Nbt.read(input, "SailColor", DyeColor.CODEC).orElse(DyeColor.WHITE).getId());
		this.entityData.set(DATA_HOLD, input.getBoolean("Hold"));
		this.entityData.set(DATA_LAMP, input.getBoolean("Lamp"));
		this.entityData.set(DATA_SAIL, Math.clamp(Nbt.intOr(input, "Sail", 0), 0, 2));
		this.setHeading(Nbt.floatOr(input, "Heading", this.getYRot()));
		this.speed = Nbt.doubleOr(input, "Speed", 0);
		this.owner = Nbt.read(input, "Owner", UUIDUtil.CODEC).orElse(null);
		this.places.clear();
		for (Tag kept : input.getList("Places", Tag.TAG_COMPOUND)) {
			CompoundTag place = (CompoundTag) kept;
			Nbt.read(place, "Who", UUIDUtil.CODEC).ifPresent(id -> this.places.put(id, Nbt.read(place, "At", Vec3.CODEC).orElse(Hull.HELM)));
		}
		this.readChestVehicleSaveData(input, this.registryAccess());
		this.tone();
		this.footing = this.pose = this.poseBefore = new ShipPose(this.getX(), this.getY(), this.getZ(), this.heading, 0, 0);
	}
}
