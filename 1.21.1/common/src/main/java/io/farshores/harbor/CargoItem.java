package io.farshores.harbor;

import io.farshores.ModContent;
import io.farshores.voyage.Heading;
import io.farshores.voyage.Logbook;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** A crate addressed to another harbor. While it is in your hand it tells you which way to go. */
public class CargoItem extends Item {
	public enum Kind {
		/** Pays for the distance and nothing else. */
		ORDINARY(3, 140, 1),
		/** Pays well, for as long as it stays fresh. */
		FRESH(5, 95, 2),
		/** Pays modestly, and in something else besides. */
		SEALED(6, 170, 3);

		private final int base;
		private final int blocksPerEmerald;
		/** What the harbormaster wants up front. */
		public final int deposit;

		Kind(int base, int blocksPerEmerald, int deposit) {
			this.base = base;
			this.blocksPerEmerald = blocksPerEmerald;
			this.deposit = deposit;
		}

		public int pay(double distance) {
			return this.base + (int) Math.round(distance / this.blocksPerEmerald);
		}

		public Item item() {
			return switch (this) {
				case ORDINARY -> ModContent.CARGO;
				case FRESH -> ModContent.FRESH_CARGO;
				case SEALED -> ModContent.SEALED_CARGO;
			};
		}
	}

	private static final int GOODS = 6;
	/** Blocks a tick that keeps fresh goods fresh: a little less than a boat makes in still water, plus some grace. */
	private static final double FAIR_SPEED = 0.36;
	private static final int GRACE = 20 * 45;
	private static final int REMIND_EVERY = 5;

	public final Kind kind;

	public CargoItem(Item.Properties properties, Kind kind) {
		super(properties);
		this.kind = kind;
	}

	/** A crate packed at one harbor for another. */
	public static ItemStack pack(ServerLevel level, Kind kind, Harbors.Harbor from, Harbors.Harbor to, RandomSource random) {
		double distance = to.distance(from.dock());
		int freshFor = kind == Kind.FRESH ? (int) (distance / FAIR_SPEED) + GRACE : 0;
		int pay = kind.pay(distance);
		ItemStack crate = new ItemStack(kind.item());
		crate.set(ModContent.CARGO_LABEL, new Cargo(from.chunk().toLong(), to.chunk().toLong(), to.dock(), pay, freshFor, 0));
		String goods = "cargo.farshores." + kind.name().toLowerCase(Locale.ROOT) + ".";
		crate.set(DataComponents.CUSTOM_NAME, Component.translatable(goods + random.nextInt(GOODS)).withStyle(style -> style.withItalic(false)));
		List<Component> label = new ArrayList<>();
		// Numbers go in as text. As numbers they come back from a saved world as something not quite equal, and so would the crate.
		label.add(line("cargo.farshores.label.to", to.name(level).copy().withStyle(ChatFormatting.AQUA)));
		label.add(line("cargo.farshores.label.where", String.valueOf((int) distance), Logbook.bearing(from.dock(), to.dock()), from.name(level)));
		label.add(line("cargo.farshores.label.pays", String.valueOf(pay)));
		if (kind == Kind.FRESH) {
			label.add(line("cargo.farshores.label.fresh", clock(freshFor)));
		} else if (kind == Kind.SEALED) {
			label.add(line("cargo.farshores.label.sealed"));
		}
		crate.set(DataComponents.LORE, new ItemLore(label));
		return crate;
	}

	private static Component line(String key, Object... args) {
		return Component.translatable(key, args).withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY));
	}

	private static String clock(long ticks) {
		long seconds = Math.max(0, ticks / 20);
		return "%d:%02d".formatted(seconds / 60, seconds % 60);
	}

	@Override
	public void inventoryTick(ItemStack crate, Level world, Entity owner, int slot, boolean selected) {
		if (!(world instanceof ServerLevel level)) {
			return;
		}

		Cargo cargo = crate.get(ModContent.CARGO_LABEL);
		if (cargo == null || !(owner instanceof ServerPlayer player)) {
			return;
		}

		if (cargo.freshFor() > 0 && cargo.since() == 0) {
			cargo = cargo.pickedUp(level.getGameTime());
			crate.set(ModContent.CARGO_LABEL, cargo);
		}
		if (selected && level.getGameTime() % REMIND_EVERY == 0) {
			player.displayClientMessage(this.directions(level, player, cargo), true);
		}
	}

	/** An arrow that turns as you do, and how far there is to go. */
	private Component directions(ServerLevel level, ServerPlayer player, Cargo cargo) {
		BlockPos dock = cargo.dock();
		double dx = dock.getX() + 0.5 - player.getX();
		double dz = dock.getZ() + 0.5 - player.getZ();
		String arrow = Heading.arrow(player, dock.getX() + 0.5, dock.getZ() + 0.5);
		Component harbor = Harbors.name(level.getSeed(), new ChunkPos(cargo.destination()));
		MutableComponent message = Component.translatable("cargo.farshores.heading", arrow, harbor, (int) Math.hypot(dx, dz));
		if (cargo.freshFor() > 0) {
			long left = cargo.freshLeft(level.getGameTime());
			message.append(left > 0 ? Component.translatable("cargo.farshores.heading.fresh", clock(left)) : Component.translatable("cargo.farshores.heading.stale"));
		}

		return message;
	}
}
