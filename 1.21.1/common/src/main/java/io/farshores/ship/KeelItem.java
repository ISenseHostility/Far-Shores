package io.farshores.ship;

import io.farshores.ModContent;
import io.farshores.voyage.VoyageGoals;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Laid on the water, it is the beginning of a ship. A ship in a bottle is let out on the water the same way, all of her at once. */
public class KeelItem extends Item {
	private final boolean bottled;

	public KeelItem(Item.Properties properties, boolean bottled) {
		super(properties);
		this.bottled = bottled;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
		if (hit.getType() == HitResult.Type.MISS || Ship.under(player) != null) {
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		}

		Vec3 at = hit.getLocation();
		Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
		double water = Ship.surfaceAt(level, at.x + look.x * 0.4, at.y, at.z + look.z * 0.4);
		if (Double.isNaN(water)) {
			return InteractionResultHolder.pass(player.getItemInHand(hand));
		}

		// Lying across in front of whoever launches her if she can, so that they can step aboard; otherwise bow out.
		for (float turn : new float[] {90, -90, 0, 45, -45}) {
			float heading = player.getYRot() + turn;
			for (double off = 0.5; off <= 7; off += 1.3) {
				double x = at.x + look.x * off;
				double z = at.z + look.z * off;
				if (clearOf(player, x, water, z, heading) && Ship.fits(level, x, water, z, heading)) {
					if (level instanceof ServerLevel serverLevel) {
						this.launch(serverLevel, player, stack, new Vec3(x, water, z), heading);
					}
					player.awardStat(Stats.ITEM_USED.get(this));
					stack.consume(1, player);
					return InteractionResultHolder.success(this.bottled && stack.isEmpty() ? new ItemStack(Items.GLASS_BOTTLE) : stack);
				}
			}
		}

		if (!level.isClientSide()) {
			player.displayClientMessage(Component.translatable("item.farshores.keel.no_room"), true);
		}
		return InteractionResultHolder.fail(player.getItemInHand(hand));
	}

	private static boolean clearOf(Player player, double x, double y, double z, float heading) {
		Vec3 at = new ShipPose(x, y, z, heading, 0, 0).toLocal(player.position());
		return Math.abs(at.x) > Hull.beam(Math.clamp(at.z, Hull.STERN, Hull.STEM)) + 0.4 || at.z < Hull.STERN - 0.4 || at.z > Hull.STEM + 0.4;
	}

	private void launch(ServerLevel level, Player player, ItemStack stack, Vec3 at, float heading) {
		Ship ship = new Ship(ModContent.SHIP, level);
		if (this.bottled) {
			ShipPlans plans = ShipPlans.of(stack);
			ship.launch(plans == null ? ShipPlans.PLAIN : plans);
		}
		ship.setAfloat(at.x, at.y, at.z, heading, player);
		level.addFreshEntity(ship);
		level.gameEvent(player, GameEvent.ENTITY_PLACE, BlockPos.containing(at));
		ship.playSound(SoundEvents.GENERIC_SPLASH, 1.2F, 0.6F);
		if (this.bottled) {
			io.farshores.voyage.Voyages.get(level).callsShip(player.getUUID(), ship.getUUID(), ship.blockPosition(), ship.getName().getString());
		} else {
			player.displayClientMessage(Component.translatable("ship.farshores.needs.planks", Ship.PLANKS), true);
			if (player instanceof ServerPlayer builder) {
				VoyageGoals.award(builder, "keel");
			}
		}
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
		if (this.bottled && !level.isClientSide()) {
			ShipPlans.carried(stack);
		}
	}

	@Override
	public Component getName(ItemStack stack) {
		ShipPlans plans = ShipPlans.of(stack);
		return this.bottled && plans != null && plans.name().isPresent() ? Component.translatable("item.farshores.ship_in_a_bottle.named", plans.name().get()) : super.getName(stack);
	}
}
