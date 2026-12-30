package io.farshores.harbor;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.platform.Nbt;
import io.farshores.storm.Gales;
import io.farshores.storm.Storm;
import io.farshores.voyage.Logbook;
import io.farshores.voyage.VoyageGoals;
import io.farshores.voyage.VoyageTicker;
import io.farshores.voyage.Voyages;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.InteractGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jspecify.annotations.Nullable;

/** Keeps the harbor's book. Hands out crates for other harbors, and pays for the ones that arrive. */
public class Harbormaster extends AbstractVillager {
	private static final ResourceLocation SEALED_GIFT = FarShores.id("gameplay/sealed_cargo");
	private static final int DAY = 24000;
	/** How near the desk a chest boat has to be moored for its crates to count as landed. */
	private static final double MOORING = 48;
	private static final int WARNS_WITHIN = 1200;

	/** The day, and the moment, today's page was written. */
	private long bookedOn = -1;
	private long bookedAt;

	public Harbormaster(EntityType<? extends Harbormaster> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.5);
	}

	@Override
	protected float getStandingEyeHeight(Pose pose, EntityDimensions size) {
		return 1.62F;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
		this.goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
		this.goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 0.5));
		this.goalSelector.addGoal(3, new InteractGoal(this, Player.class, 6.0F, 1.0F));
		this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Mob.class, 8.0F));
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!this.isAlive() || this.isTrading() || hand != InteractionHand.MAIN_HAND) {
			return super.mobInteract(player, hand);
		}

		if (this.level() instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer) {
			player.awardStat(Stats.TALKED_TO_VILLAGER);
			Harbors.Harbor here = Harbors.at(level, this.blockPosition());
			// Crates that have arrived come first. Ask again to see what is going out.
			if (here == null || !this.takeDelivery(level, serverPlayer, here)) {
				this.openBook(level, here);
				this.warn(level, serverPlayer);
				this.setTradingPlayer(player);
				this.openTradingScreen(player, this.getDisplayName(), 1);
			}
		}

		return InteractionResult.sidedSuccess(this.level().isClientSide());
	}

	/** Nobody leaves a harbor without being told about the weather. */
	private void warn(ServerLevel level, ServerPlayer player) {
		Storm storm = Gales.nearest(level, this.getX(), this.getZ());
		if (storm == null) {
			return;
		}

		long time = level.getGameTime();
		int off = (int) (storm.distance(time, this.getX(), this.getZ()) - Storm.EDGE);
		if (off < WARNS_WITHIN) {
			BlockPos middle = BlockPos.containing(storm.x(time), this.getY(), storm.z(time));
			Component where = Logbook.bearing(this.blockPosition(), middle);
			player.sendSystemMessage(
				(off > 60 ? Component.translatable("harbor.farshores.weather", where, off / 50 * 50) : Component.translatable("harbor.farshores.weather.here", where)).withStyle(ChatFormatting.GRAY)
			);
		}
	}

	// ---- Crates coming in

	private boolean takeDelivery(ServerLevel level, ServerPlayer player, Harbors.Harbor here) {
		Landed landed = new Landed();
		this.unload(player.getInventory(), here, landed);
		ContainerEntity boat = VoyageTicker.holdOf(level, player);
		if (boat != null && boat.position().distanceTo(this.position()) < MOORING) {
			this.unload(boat, here, landed);
		}
		if (landed.crates == 0) {
			return false;
		}

		Voyages voyages = Voyages.get(level);
		Rank before = Rank.of(voyages.of(player.getUUID()).deliveries());
		int pay = Mth.ceil(landed.pay * before.pay);
		Rank after = Rank.of(voyages.delivered(player.getUUID(), landed.crates));
		give(player, new ItemStack(Items.EMERALD), pay);
		for (int i = 0; i < landed.sealed; i++) {
			LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, this.position()).withParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.GIFT);
			level.getServer().getLootData().getLootTable(SEALED_GIFT).getRandomItems(params, gift -> player.getInventory().placeItemBackInInventory(gift));
		}
		player.giveExperiencePoints(landed.crates * 6);

		MutableComponent message = Component.translatable(landed.crates == 1 ? "harbor.farshores.delivered.one" : "harbor.farshores.delivered", landed.crates, here.name(level), pay);
		if (landed.late) {
			message.append(" ").append(Component.translatable("harbor.farshores.delivered.late"));
		}
		if (landed.sealed > 0) {
			message.append(" ").append(Component.translatable("harbor.farshores.delivered.sealed"));
		}
		player.sendSystemMessage(message.withStyle(ChatFormatting.GRAY));
		if (after != before) {
			player.sendSystemMessage(Component.translatable("harbor.farshores.rank", after.title()).withStyle(ChatFormatting.AQUA));
		}

		VoyageGoals.award(player, "cargo");
		if (landed.fresh) {
			VoyageGoals.award(player, "fresh_cargo");
		}
		if (landed.sealed > 0) {
			VoyageGoals.award(player, "sealed_cargo");
		}
		if (after.ordinal() >= Rank.CAPTAIN.ordinal()) {
			VoyageGoals.award(player, "captain");
		}
		this.playSound(this.getNotifyTradeSound(), this.getSoundVolume(), this.getVoicePitch());
		return true;
	}

	private static final class Landed {
		private int crates;
		private int pay;
		private int sealed;
		private boolean fresh;
		private boolean late;
	}

	private void unload(Container hold, Harbors.Harbor here, Landed landed) {
		long now = this.level().getGameTime();
		for (int slot = 0; slot < hold.getContainerSize(); slot++) {
			ItemStack stack = hold.getItem(slot);
			Cargo cargo = Cargo.of(stack);
			if (cargo == null || cargo.destination() != here.chunk().toLong() || !(stack.getItem() instanceof CargoItem crate)) {
				continue;
			}

			landed.crates += stack.getCount();
			landed.pay += cargo.payAt(now) * stack.getCount();
			landed.sealed += crate.kind == CargoItem.Kind.SEALED ? stack.getCount() : 0;
			boolean stillFresh = cargo.freshFor() > 0 && cargo.freshLeft(now) >= 0;
			landed.fresh |= stillFresh;
			landed.late |= cargo.freshFor() > 0 && !stillFresh;
			hold.setItem(slot, ItemStack.EMPTY);
		}
	}

	private static void give(ServerPlayer player, ItemStack coin, int amount) {
		for (int left = amount; left > 0; left -= coin.getMaxStackSize()) {
			player.getInventory().placeItemBackInInventory(coin.copyWithCount(Math.min(left, coin.getMaxStackSize())));
		}
	}

	/** How well known a sailor is in the harbors, and what that is worth. */
	public enum Rank {
		DECKHAND(0, 1), MATE(5, 1.1), CAPTAIN(15, 1.2), OLD_HAND(40, 1.35);

		private final int deliveries;
		private final double pay;

		Rank(int deliveries, double pay) {
			this.deliveries = deliveries;
			this.pay = pay;
		}

		static Rank of(int deliveries) {
			Rank rank = DECKHAND;
			for (Rank next : values()) {
				rank = deliveries >= next.deliveries ? next : rank;
			}

			return rank;
		}

		Component title() {
			return Component.translatable("harbor.farshores.rank." + this.name().toLowerCase(Locale.ROOT));
		}
	}

	// ---- Crates going out

	/** Starts a new page each day. */
	private void openBook(ServerLevel level, Harbors.@Nullable Harbor here) {
		long now = level.getGameTime();
		long today = level.getDayTime() / DAY;
		// Sleeping brings the next page as surely as waiting does, and so does waiting where the sun stands still.
		if (this.offers == null || this.bookedOn != today || now - this.bookedAt >= DAY) {
			this.bookedOn = today;
			this.bookedAt = now;
			this.offers = new MerchantOffers();
			this.write(level, here, this.offers);
		}
	}

	@Override
	protected void updateTrades() {
		if (this.level() instanceof ServerLevel level) {
			this.openBook(level, Harbors.at(level, this.blockPosition()));
		}
	}

	private void write(ServerLevel level, Harbors.@Nullable Harbor here, MerchantOffers page) {
		if (here != null) {
			List<Harbors.Harbor> others = Harbors.nearest(level, here.dock(), Set.of(here.chunk().toLong()), Harbors.NEIGHBOURS);
			if (!others.isEmpty()) {
				CargoItem.Kind special = this.random.nextBoolean() ? CargoItem.Kind.FRESH : CargoItem.Kind.SEALED;
				// Fresh goods go to one of the nearer harbors, sealed ones to the farthest.
				Harbors.Harbor far = special == CargoItem.Kind.FRESH ? others.get(this.random.nextInt(Math.min(2, others.size()))) : others.get(others.size() - 1);
				this.consign(level, page, CargoItem.Kind.ORDINARY, here, others.get(0));
				this.consign(level, page, CargoItem.Kind.ORDINARY, here, others.get(this.random.nextInt(others.size())));
				this.consign(level, page, special, here, far);
			}
		}

		page.add(offer(Items.EMERALD, 2, new ItemStack(ModContent.HARBOR_CHART), 4));
		page.add(offer(Items.EMERALD, 7, new ItemStack(ModContent.MESSAGE_BOTTLE), 1));
		page.add(offer(Items.COD, 6, new ItemStack(Items.EMERALD), 8));
		page.add(offer(Items.NAUTILUS_SHELL, 1, new ItemStack(Items.EMERALD, 3), 6));
		page.add(offer(Items.EMERALD, 4, new ItemStack(ModContent.STORM_GLASS), 2));
		page.add(offer(ModContent.COLD_LURE, 1, new ItemStack(Items.EMERALD, 7), 4));
		page.add(offer(ModContent.STORM_PEARL, 1, new ItemStack(Items.EMERALD, 10), 4));
	}

	private void consign(ServerLevel level, MerchantOffers page, CargoItem.Kind kind, Harbors.Harbor here, Harbors.Harbor there) {
		page.add(offer(Items.EMERALD, kind.deposit, CargoItem.pack(level, kind, here, there, this.random), 1));
	}

	private static MerchantOffer offer(Item cost, int count, ItemStack result, int uses) {
		return new MerchantOffer(new ItemStack(cost, count), result, uses, 2, 0);
	}

	@Override
	protected void rewardTradeXp(MerchantOffer offer) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag output) {
		// The game opens a trader's book to write it down. This one looks for other harbors when it opens, and that must not
		// happen while a harbor is being built or the world is closing: both would wait for each other forever.
		boolean closed = this.offers == null;
		if (closed) {
			this.offers = new MerchantOffers();
		}

		super.addAdditionalSaveData(output);
		if (closed) {
			this.offers = null;
		}

		output.putLong("BookedOn", this.bookedOn);
		output.putLong("BookedAt", this.bookedAt);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag input) {
		super.readAdditionalSaveData(input);
		this.bookedOn = Nbt.longOr(input, "BookedOn", -1);
		this.bookedAt = Nbt.longOr(input, "BookedAt", 0);
	}

	// ---- A fixture of the place

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return super.isInvulnerableTo(source) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !source.isCreativePlayer();
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		return null;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return this.isTrading() ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VILLAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VILLAGER_DEATH;
	}

	/** An old, slow voice. */
	@Override
	public float getVoicePitch() {
		return 0.78F + this.random.nextFloat() * 0.08F;
	}
}
