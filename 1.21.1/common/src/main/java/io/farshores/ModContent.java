package io.farshores;

import io.farshores.bell.BellRopeBlock;
import io.farshores.bell.DivingBellBlock;
import io.farshores.bell.DivingBellBlockEntity;
import io.farshores.bell.DivingBellItem;
import io.farshores.deep.ColdLanternBlock;
import io.farshores.deep.ConchItem;
import io.farshores.deep.Lanternjaw;
import io.farshores.deep.Trenches;
import io.farshores.harbor.Cargo;
import io.farshores.harbor.CargoItem;
import io.farshores.harbor.HarborChartItem;
import io.farshores.harbor.Harbormaster;
import io.farshores.harbor.Harbors;
import io.farshores.harbor.LighthouseLampBlock;
import io.farshores.harbor.LighthouseLampBlockEntity;
import io.farshores.island.Islands;
import io.farshores.platform.Platform;
import io.farshores.platform.Registrar;
import io.farshores.ship.BosunsPipeItem;
import io.farshores.ship.KeelItem;
import io.farshores.ship.Ship;
import io.farshores.ship.ShipPlans;
import io.farshores.storm.GreatWave;
import io.farshores.storm.Hushwhale;
import io.farshores.storm.StormGlassItem;
import io.farshores.storm.StormPearlItem;
import io.farshores.voyage.HeartCompassItem;
import io.farshores.voyage.MessageBottleItem;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;

/**
 * Everything the mod adds. The fields are filled in when the game opens the registry they belong to, which some
 * mod loaders do late: nothing here may be used before that.
 */
public final class ModContent {
	/** In the order their contents need one another. */
	public static final List<ResourceKey<? extends Registry<?>>> REGISTRIES = List.of(
		Registries.DATA_COMPONENT_TYPE,
		Registries.MOB_EFFECT,
		Registries.BLOCK,
		Registries.ENTITY_TYPE,
		Registries.ITEM,
		Registries.BLOCK_ENTITY_TYPE,
		Registries.PARTICLE_TYPE,
		Registries.MAP_DECORATION_TYPE,
		Registries.STRUCTURE_TYPE,
		Registries.STRUCTURE_PIECE,
		Registries.CREATIVE_MODE_TAB
	);

	// Finds: each island type is the only source of one of these.
	public static Block DRIFTWOOD;
	public static Block DRIFTWOOD_PLANKS;
	public static Block DRIFTWOOD_STAIRS;
	public static Block DRIFTWOOD_SLAB;
	public static Block MOONBELL;
	public static Block SEA_GLASS;

	public static Block COLD_LANTERN;
	public static Block CRATE;
	public static Block LIGHTHOUSE_LAMP;
	public static Block DIVING_BELL;
	public static Block BELL_ROPE;

	public static Item DIVING_BELL_ITEM;
	public static Item MESSAGE_BOTTLE;
	public static Item BLACK_BOTTLE;
	public static Item HEART_COMPASS;
	/** Keeps the pressure off, and makes each breath last three times as long. */
	public static Item DIVERS_HELMET;
	public static Item CARGO;
	public static Item FRESH_CARGO;
	public static Item SEALED_CARGO;
	public static Item HARBOR_CHART;
	public static Item COLD_LURE;
	public static Item CONCH;
	public static Item STORM_GLASS;
	public static Item STORM_PEARL;
	public static Item KEEL;
	public static Item BOTTLED_SHIP;
	public static Item BOSUNS_PIPE;
	public static Item HARBORMASTER_SPAWN_EGG;
	public static Item LANTERNJAW_SPAWN_EGG;

	/** The writing on a crate of cargo. */
	public static final DataComponentType<Cargo> CARGO_LABEL = DataComponentType.<Cargo>builder().persistent(Cargo.CODEC).networkSynchronized(Cargo.STREAM_CODEC).build();
	/** What goes into the bottle with a ship: her woods, her sail, her name. */
	public static final DataComponentType<ShipPlans> SHIP_PLANS = DataComponentType.<ShipPlans>builder().persistent(ShipPlans.CODEC).build();

	public static EntityType<Harbormaster> HARBORMASTER;
	public static EntityType<Ship> SHIP;
	public static EntityType<GreatWave> GREAT_WAVE;
	public static EntityType<Hushwhale> HUSHWHALE;
	public static EntityType<Lanternjaw> LANTERNJAW;

	/** What a conch raises. */
	public static Holder<MobEffect> FOLLOWING_SEA;
	/** What a storm pearl gives: no wind, no wave, no rain, for a while. */
	public static Holder<MobEffect> STILLNESS;

	public static BlockEntityType<DivingBellBlockEntity> DIVING_BELL_ENTITY;
	public static BlockEntityType<LighthouseLampBlockEntity> LIGHTHOUSE_LAMP_ENTITY;

	/** A streak of light on the water; its velocity is the direction of the current. */
	public static final SimpleParticleType CURRENT = new SimpleParticleType(true) { };
	/** Water torn off the sea by the wind; its velocity is the wind's. */
	public static final SimpleParticleType SPRAY = new SimpleParticleType(true) { };
	/** A gull circling the point it is spawned at. */
	public static final SimpleParticleType GULL = new SimpleParticleType(true) { };

	public static Holder<MapDecorationType> ISLAND_MARK;
	public static Holder<MapDecorationType> TRENCH_MARK;
	public static Holder<MapDecorationType> HARBOR_MARK;

	private static final Map<String, Block> WITH_ITEMS = new LinkedHashMap<>();
	private static Registrar registrar;

	private ModContent() {
	}

	/** Called once for each of the registries above, while it is open. */
	public static void register(ResourceKey<? extends Registry<?>> registry, Registrar to) {
		registrar = to;
		if (registry.equals(Registries.DATA_COMPONENT_TYPE)) {
			to.put(Registries.DATA_COMPONENT_TYPE, "cargo", CARGO_LABEL);
			to.put(Registries.DATA_COMPONENT_TYPE, "ship_plans", SHIP_PLANS);
		} else if (registry.equals(Registries.MOB_EFFECT)) {
			FOLLOWING_SEA = effect("following_sea", 0x7FD6C7);
			STILLNESS = effect("stillness", 0xDCEFF2);
		} else if (registry.equals(Registries.BLOCK)) {
			blocks();
		} else if (registry.equals(Registries.ENTITY_TYPE)) {
			entities();
		} else if (registry.equals(Registries.ITEM)) {
			items();
		} else if (registry.equals(Registries.BLOCK_ENTITY_TYPE)) {
			DIVING_BELL_ENTITY = Platform.HERE.blockEntity(DivingBellBlockEntity::new, DIVING_BELL);
			to.put(Registries.BLOCK_ENTITY_TYPE, "diving_bell", DIVING_BELL_ENTITY);
			LIGHTHOUSE_LAMP_ENTITY = Platform.HERE.blockEntity(LighthouseLampBlockEntity::new, LIGHTHOUSE_LAMP);
			to.put(Registries.BLOCK_ENTITY_TYPE, "lighthouse_lamp", LIGHTHOUSE_LAMP_ENTITY);
		} else if (registry.equals(Registries.PARTICLE_TYPE)) {
			to.put(Registries.PARTICLE_TYPE, "current", CURRENT);
			to.put(Registries.PARTICLE_TYPE, "spray", SPRAY);
			to.put(Registries.PARTICLE_TYPE, "gull", GULL);
		} else if (registry.equals(Registries.MAP_DECORATION_TYPE)) {
			ISLAND_MARK = mark("island");
			TRENCH_MARK = mark("trench");
			HARBOR_MARK = mark("harbor");
		} else if (registry.equals(Registries.STRUCTURE_TYPE)) {
			to.put(Registries.STRUCTURE_TYPE, "island", Islands.TYPE);
			to.put(Registries.STRUCTURE_TYPE, "trench", Trenches.TYPE);
			to.put(Registries.STRUCTURE_TYPE, "harbor", Harbors.TYPE);
		} else if (registry.equals(Registries.STRUCTURE_PIECE)) {
			to.put(Registries.STRUCTURE_PIECE, "island", Islands.ISLAND_PIECE);
			to.put(Registries.STRUCTURE_PIECE, "sunken_cache", Islands.CACHE_PIECE);
			to.put(Registries.STRUCTURE_PIECE, "trench", Trenches.PIECE);
			to.put(Registries.STRUCTURE_PIECE, "harbor", Harbors.PIECE);
		} else if (registry.equals(Registries.CREATIVE_MODE_TAB)) {
			to.put(Registries.CREATIVE_MODE_TAB, "far_shores", tab());
		}
		registrar = null;
	}

	/** How strong and how fast the living things are. */
	public static void attributes(BiConsumer<EntityType<? extends LivingEntity>, AttributeSupplier.Builder> to) {
		to.accept(HARBORMASTER, Harbormaster.createAttributes());
		to.accept(HUSHWHALE, Hushwhale.createAttributes());
		to.accept(LANTERNJAW, Lanternjaw.createAttributes());
	}

	private static void blocks() {
		DRIFTWOOD = block("driftwood", RotatedPillarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_BIRCH_LOG).mapColor(MapColor.WOOL));
		DRIFTWOOD_PLANKS = block("driftwood_planks", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_PLANKS).mapColor(MapColor.WOOL));
		DRIFTWOOD_STAIRS = block("driftwood_stairs", p -> new StairBlock(DRIFTWOOD_PLANKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(DRIFTWOOD_PLANKS));
		DRIFTWOOD_SLAB = block("driftwood_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(DRIFTWOOD_PLANKS));
		MOONBELL = block(
			"moonbell",
			MoonbellBlock::new,
			BlockBehaviour.Properties.ofFullCopy(Blocks.CORNFLOWER).randomTicks().lightLevel(state -> state.getValue(MoonbellBlock.OPEN) ? 9 : 0)
		);
		SEA_GLASS = block("sea_glass", TransparentBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).mapColor(MapColor.WARPED_WART_BLOCK));
		COLD_LANTERN = block(
			"cold_lantern",
			ColdLanternBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(0.8F).sound(SoundType.LANTERN).noOcclusion().lightLevel(state -> 15).pushReaction(PushReaction.DESTROY)
		);
		CRATE = block("crate", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.SPRUCE_PLANKS));
		LIGHTHOUSE_LAMP = block(
			"lighthouse_lamp",
			LighthouseLampBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5F).sound(SoundType.LANTERN).noOcclusion().lightLevel(state -> 15)
		);
		DIVING_BELL = blockOnly(
			"diving_bell",
			DivingBellBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F, 6.0F).sound(SoundType.COPPER).noOcclusion().lightLevel(state -> 13).pushReaction(PushReaction.BLOCK)
		);
		BELL_ROPE = blockOnly(
			"bell_rope",
			BellRopeBlock::new,
			BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instabreak().sound(SoundType.WOOL).noCollission().noOcclusion().noLootTable()
		);
	}

	private static void entities() {
		HARBORMASTER = entity("harbormaster", EntityType.Builder.<Harbormaster>of(Harbormaster::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10));
		SHIP = entity("ship", EntityType.Builder.<Ship>of(Ship::new, MobCategory.MISC).sized(3.7F, 2.4F).eyeHeight(2.2F).clientTrackingRange(12).updateInterval(1).fireImmune());
		GREAT_WAVE = entity("great_wave", EntityType.Builder.<GreatWave>of(GreatWave::new, MobCategory.MISC).sized(4, 3).clientTrackingRange(10).updateInterval(20).noSave().noSummon().fireImmune());
		HUSHWHALE = entity("hushwhale", EntityType.Builder.<Hushwhale>of(Hushwhale::new, MobCategory.MISC).sized(5, 3).eyeHeight(1.4F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune());
		LANTERNJAW = entity("lanternjaw", EntityType.Builder.<Lanternjaw>of(Lanternjaw::new, MobCategory.MONSTER).sized(1.4F, 1.3F).eyeHeight(0.75F).clientTrackingRange(8).updateInterval(2));
	}

	private static void items() {
		WITH_ITEMS.forEach((name, block) -> item(name, p -> new BlockItem(block, p), new Item.Properties()));

		DIVING_BELL_ITEM = item("diving_bell", DivingBellItem::new, new Item.Properties().stacksTo(1));
		MESSAGE_BOTTLE = item("message_in_a_bottle", p -> new MessageBottleItem(p, Islands.SET), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
		BLACK_BOTTLE = item("black_bottle", p -> new MessageBottleItem(p, Trenches.SET), new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
		HEART_COMPASS = item("heart_compass", HeartCompassItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
		DIVERS_HELMET = item(
			"divers_helmet",
			p -> new ArmorItem(divingGear(), ArmorItem.Type.HELMET, p),
			new Item.Properties()
				.durability(ArmorItem.Type.HELMET.getDurability(14))
				.attributes(
					ItemAttributeModifiers.builder()
						.add(Attributes.ARMOR, new AttributeModifier(ResourceLocation.withDefaultNamespace("armor.helmet"), 2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
						.add(Attributes.OXYGEN_BONUS, new AttributeModifier(FarShores.id("divers_helmet"), 2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
						.build()
				)
		);
		CARGO = item("cargo", p -> new CargoItem(p, CargoItem.Kind.ORDINARY), new Item.Properties().stacksTo(1));
		FRESH_CARGO = item("fresh_cargo", p -> new CargoItem(p, CargoItem.Kind.FRESH), new Item.Properties().stacksTo(1));
		SEALED_CARGO = item("sealed_cargo", p -> new CargoItem(p, CargoItem.Kind.SEALED), new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
		HARBOR_CHART = item("harbor_chart", HarborChartItem::new, new Item.Properties().stacksTo(16));
		HARBORMASTER_SPAWN_EGG = item("harbormaster_spawn_egg", p -> new SpawnEggItem(HARBORMASTER, 0xFFFFFF, 0xFFFFFF, p), new Item.Properties());
		COLD_LURE = item("cold_lure", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
		CONCH = item("conch", ConchItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
		STORM_GLASS = item("storm_glass", StormGlassItem::new, new Item.Properties().stacksTo(1));
		STORM_PEARL = item("storm_pearl", StormPearlItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
		KEEL = item("keel", p -> new KeelItem(p, false), new Item.Properties().stacksTo(1));
		BOTTLED_SHIP = item("ship_in_a_bottle", p -> new KeelItem(p, true), new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
		BOSUNS_PIPE = item("bosuns_pipe", BosunsPipeItem::new, new Item.Properties().stacksTo(1));
		LANTERNJAW_SPAWN_EGG = item("lanternjaw_spawn_egg", p -> new SpawnEggItem(LANTERNJAW, 0xFFFFFF, 0xFFFFFF, p), new Item.Properties());
	}

	/** Not registered: Forge only gets to armor materials after the items that are made of them. */
	private static Holder<ArmorMaterial> divingGear() {
		return Holder.direct(new ArmorMaterial(
			Map.of(ArmorItem.Type.HELMET, 2), 8, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(Items.COPPER_INGOT), List.of(new ArmorMaterial.Layer(FarShores.id("divers"))), 0, 0
		));
	}

	private static CreativeModeTab tab() {
		return Platform.HERE.tab()
			.title(Component.translatable("itemGroup.farshores"))
			.icon(() -> new ItemStack(MESSAGE_BOTTLE))
			.displayItems((parameters, output) -> {
				output.accept(MESSAGE_BOTTLE);
				output.accept(BLACK_BOTTLE);
				output.accept(HARBOR_CHART);
				output.accept(HEART_COMPASS);
				output.accept(CONCH);
				output.accept(STORM_GLASS);
				output.accept(STORM_PEARL);
				output.accept(KEEL);
				output.accept(BOTTLED_SHIP);
				output.accept(BOSUNS_PIPE);
				output.accept(DIVING_BELL_ITEM);
				output.accept(DIVERS_HELMET);
				output.accept(COLD_LURE);
				output.accept(COLD_LANTERN);
				output.accept(LIGHTHOUSE_LAMP);
				output.accept(CRATE);
				output.accept(DRIFTWOOD);
				output.accept(DRIFTWOOD_PLANKS);
				output.accept(DRIFTWOOD_STAIRS);
				output.accept(DRIFTWOOD_SLAB);
				output.accept(SEA_GLASS);
				output.accept(MOONBELL);
				output.accept(HARBORMASTER_SPAWN_EGG);
				output.accept(LANTERNJAW_SPAWN_EGG);
			})
			.build();
	}

	private static Block blockOnly(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Block block = factory.apply(properties);
		registrar.put(Registries.BLOCK, name, block);
		return block;
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Block block = blockOnly(name, factory, properties);
		WITH_ITEMS.put(name, block);
		return block;
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		Item item = factory.apply(properties);
		if (item instanceof BlockItem blockItem) {
			blockItem.registerBlocks(Item.BY_BLOCK, item);
		}
		registrar.put(Registries.ITEM, name, item);
		return item;
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		EntityType<T> type = builder.build("farshores:" + name);
		registrar.put(Registries.ENTITY_TYPE, name, type);
		return type;
	}

	private static Holder<MobEffect> effect(String name, int color) {
		MobEffect effect = new PlainEffect(color);
		registrar.put(Registries.MOB_EFFECT, name, effect);
		return BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
	}

	private static Holder<MapDecorationType> mark(String name) {
		MapDecorationType mark = new MapDecorationType(FarShores.id(name), true, -1, true, false);
		registrar.put(Registries.MAP_DECORATION_TYPE, name, mark);
		return BuiltInRegistries.MAP_DECORATION_TYPE.wrapAsHolder(mark);
	}

	/**
	 * An effect that does nothing by itself. It has a name because an anonymous class does not compile against the game's
	 * own class files, which is what a build server uses: two parameters have the same name there.
	 */
	private static final class PlainEffect extends MobEffect {
		private PlainEffect(int color) {
			super(MobEffectCategory.BENEFICIAL, color);
		}
	}
}
