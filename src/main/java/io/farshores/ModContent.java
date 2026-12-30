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
import io.farshores.harbor.LighthouseLampBlock;
import io.farshores.harbor.LighthouseLampBlockEntity;
import io.farshores.island.Islands;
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
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;

public final class ModContent {
	// Finds: each island type is the only source of one of these.
	public static final Block DRIFTWOOD = block("driftwood", RotatedPillarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_BIRCH_LOG).mapColor(MapColor.WOOL));
	public static final Block DRIFTWOOD_PLANKS = block("driftwood_planks", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_PLANKS).mapColor(MapColor.WOOL));
	public static final Block DRIFTWOOD_STAIRS = block("driftwood_stairs", p -> new StairBlock(DRIFTWOOD_PLANKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(DRIFTWOOD_PLANKS));
	public static final Block DRIFTWOOD_SLAB = block("driftwood_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(DRIFTWOOD_PLANKS));
	public static final Block MOONBELL = block(
		"moonbell",
		MoonbellBlock::new,
		BlockBehaviour.Properties.ofFullCopy(Blocks.CORNFLOWER).randomTicks().lightLevel(state -> state.getValue(MoonbellBlock.OPEN) ? 9 : 0)
	);
	public static final Block SEA_GLASS = block("sea_glass", TransparentBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).mapColor(MapColor.WARPED_WART_BLOCK));

	public static final Block COLD_LANTERN = block(
		"cold_lantern",
		ColdLanternBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(0.8F).sound(BlockSoundSets.LANTERN).noOcclusion().lightLevel(state -> 15).pushReaction(PushReaction.POPPED)
	);

	public static final Block CRATE = block("crate", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.SPRUCE_PLANKS));
	public static final Block LIGHTHOUSE_LAMP = block(
		"lighthouse_lamp",
		LighthouseLampBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5F).sound(BlockSoundSets.LANTERN).noOcclusion().lightLevel(state -> 15)
	);

	public static final Block DIVING_BELL = blockOnly(
		"diving_bell",
		DivingBellBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F, 6.0F).sound(BlockSoundSets.COPPER).noOcclusion().lightLevel(state -> 13).pushReaction(PushReaction.IMMOVEABLE)
	);
	public static final Block BELL_ROPE = blockOnly(
		"bell_rope",
		BellRopeBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instabreak().sound(BlockSoundSets.WOOL).noCollision().noOcclusion().noLootTable()
	);

	public static final Item DIVING_BELL_ITEM = item("diving_bell", DivingBellItem::new, new Item.Properties().stacksTo(1));
	public static final Item MESSAGE_BOTTLE = item("message_in_a_bottle", p -> new MessageBottleItem(p, Islands.SET), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item BLACK_BOTTLE = item("black_bottle", p -> new MessageBottleItem(p, Trenches.SET), new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
	public static final Item HEART_COMPASS = item("heart_compass", HeartCompassItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

	private static final ArmorMaterial DIVING_GEAR = new ArmorMaterial(
		14, Map.of(ArmorType.HELMET, 2), 8, SoundEvents.ARMOR_EQUIP_COPPER, 0.0F, 0.0F, ItemTags.REPAIRS_COPPER_ARMOR, ResourceKey.create(EquipmentAssets.ROOT_ID, FarShores.id("divers"))
	);
	/** Keeps the pressure off, and makes each breath last three times as long. */
	public static final Item DIVERS_HELMET = item(
		"divers_helmet",
		Item::new,
		new Item.Properties()
			.humanoidArmor(DIVING_GEAR, ArmorType.HELMET)
			.attributes(
				DIVING_GEAR.createAttributes(ArmorType.HELMET)
					.withModifierAdded(Attributes.OXYGEN_BONUS, new AttributeModifier(FarShores.id("divers_helmet"), 2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
			)
	);
	/** The writing on a crate of cargo. */
	public static final DataComponentType<Cargo> CARGO_LABEL = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE, FarShores.id("cargo"), DataComponentType.<Cargo>builder().persistent(Cargo.CODEC).networkSynchronized(Cargo.STREAM_CODEC).build()
	);
	public static final Item CARGO = item("cargo", p -> new CargoItem(p, CargoItem.Kind.ORDINARY), new Item.Properties().stacksTo(1));
	public static final Item FRESH_CARGO = item("fresh_cargo", p -> new CargoItem(p, CargoItem.Kind.FRESH), new Item.Properties().stacksTo(1));
	public static final Item SEALED_CARGO = item("sealed_cargo", p -> new CargoItem(p, CargoItem.Kind.SEALED), new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item HARBOR_CHART = item("harbor_chart", HarborChartItem::new, new Item.Properties().stacksTo(16));
	public static final ResourceKey<EntityType<?>> HARBORMASTER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, FarShores.id("harbormaster"));
	public static final EntityType<Harbormaster> HARBORMASTER = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		HARBORMASTER_KEY,
		FabricEntityType.Builder.<Harbormaster>createMob(Harbormaster::new, MobCategory.MISC, mob -> mob.defaultAttributes(Harbormaster::createAttributes))
			.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).build(HARBORMASTER_KEY)
	);
	public static final Item HARBORMASTER_SPAWN_EGG = item("harbormaster_spawn_egg", SpawnEggItem::new, new Item.Properties().spawns(HARBORMASTER).dispensed(DispenseBehaviorIds.SPAWN_EGG));

	public static final Item COLD_LURE = item("cold_lure", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item CONCH = item("conch", ConchItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

	public static final Item STORM_GLASS = item("storm_glass", StormGlassItem::new, new Item.Properties().stacksTo(1));
	public static final Item STORM_PEARL = item("storm_pearl", StormPearlItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

	/** What goes into the bottle with a ship: her woods, her sail, her name. */
	public static final DataComponentType<ShipPlans> SHIP_PLANS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, FarShores.id("ship_plans"), DataComponentType.<ShipPlans>builder().persistent(ShipPlans.CODEC).build());
	public static final Item KEEL = item("keel", p -> new KeelItem(p, false), new Item.Properties().stacksTo(1));
	public static final Item BOTTLED_SHIP = item("ship_in_a_bottle", p -> new KeelItem(p, true), new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item BOSUNS_PIPE = item("bosuns_pipe", BosunsPipeItem::new, new Item.Properties().stacksTo(1));
	private static final ResourceKey<EntityType<?>> SHIP_KEY = ResourceKey.create(Registries.ENTITY_TYPE, FarShores.id("ship"));
	public static final EntityType<Ship> SHIP = Registry.register(
		BuiltInRegistries.ENTITY_TYPE, SHIP_KEY, EntityType.Builder.<Ship>of(Ship::new, MobCategory.MISC).sized(3.7F, 2.4F).eyeHeight(2.2F).clientTrackingRange(12).updateInterval(1).fireImmune().build(SHIP_KEY)
	);

	private static final ResourceKey<EntityType<?>> GREAT_WAVE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, FarShores.id("great_wave"));
	public static final EntityType<GreatWave> GREAT_WAVE = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GREAT_WAVE_KEY,
		EntityType.Builder.<GreatWave>of(GreatWave::new, MobCategory.MISC).sized(4, 3).clientTrackingRange(10).updateInterval(20).noSave().noSummon().fireImmune().build(GREAT_WAVE_KEY)
	);
	private static final ResourceKey<EntityType<?>> HUSHWHALE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, FarShores.id("hushwhale"));
	public static final EntityType<Hushwhale> HUSHWHALE = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		HUSHWHALE_KEY,
		FabricEntityType.Builder.<Hushwhale>createMob(Hushwhale::new, MobCategory.MISC, mob -> mob.defaultAttributes(Hushwhale::createAttributes))
			.sized(5, 3).eyeHeight(1.4F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune().build(HUSHWHALE_KEY)
	);

	public static final ResourceKey<EntityType<?>> LANTERNJAW_KEY = ResourceKey.create(Registries.ENTITY_TYPE, FarShores.id("lanternjaw"));
	public static final EntityType<Lanternjaw> LANTERNJAW = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		LANTERNJAW_KEY,
		FabricEntityType.Builder.<Lanternjaw>createMob(
			Lanternjaw::new,
			MobCategory.MONSTER,
			mob -> mob.defaultAttributes(Lanternjaw::createAttributes).spawnPlacement(SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Lanternjaw::canSpawn)
		).sized(1.4F, 1.3F).eyeHeight(0.75F).clientTrackingRange(8).updateInterval(2).notInPeaceful().build(LANTERNJAW_KEY)
	);
	public static final Item LANTERNJAW_SPAWN_EGG = item("lanternjaw_spawn_egg", SpawnEggItem::new, new Item.Properties().spawns(LANTERNJAW).dispensed(DispenseBehaviorIds.SPAWN_EGG));

	public static final Holder<MobEffect> FOLLOWING_SEA = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT, FarShores.id("following_sea"), new MobEffect(MobEffectCategory.BENEFICIAL, 0x7FD6C7) { }
	);

	/** What a storm pearl gives: no wind, no wave, no rain, for a while. */
	public static final Holder<MobEffect> STILLNESS = Registry.registerForHolder(
		BuiltInRegistries.MOB_EFFECT, FarShores.id("stillness"), new MobEffect(MobEffectCategory.BENEFICIAL, 0xDCEFF2) { }
	);

	public static final BlockEntityType<DivingBellBlockEntity> DIVING_BELL_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, FarShores.id("diving_bell"), FabricBlockEntityTypeBuilder.create(DivingBellBlockEntity::new, DIVING_BELL).build()
	);

	public static final BlockEntityType<LighthouseLampBlockEntity> LIGHTHOUSE_LAMP_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, FarShores.id("lighthouse_lamp"), FabricBlockEntityTypeBuilder.create(LighthouseLampBlockEntity::new, LIGHTHOUSE_LAMP).build()
	);

	/** A streak of light on the water; its velocity is the direction of the current. */
	public static final SimpleParticleType CURRENT = Registry.register(BuiltInRegistries.PARTICLE_TYPE, FarShores.id("current"), FabricParticleTypes.simple(true));
	/** Water torn off the sea by the wind; its velocity is the wind's. */
	public static final SimpleParticleType SPRAY = Registry.register(BuiltInRegistries.PARTICLE_TYPE, FarShores.id("spray"), FabricParticleTypes.simple(true));
	/** A gull circling the point it is spawned at. */
	public static final SimpleParticleType GULL = Registry.register(BuiltInRegistries.PARTICLE_TYPE, FarShores.id("gull"), FabricParticleTypes.simple(true));

	public static final Holder<MapDecorationType> ISLAND_MARK = Registry.registerForHolder(
		BuiltInRegistries.MAP_DECORATION_TYPE, FarShores.id("island"), new MapDecorationType(FarShores.id("island"), true, false)
	);

	public static final Holder<MapDecorationType> TRENCH_MARK = Registry.registerForHolder(
		BuiltInRegistries.MAP_DECORATION_TYPE, FarShores.id("trench"), new MapDecorationType(FarShores.id("trench"), true, false)
	);

	public static final Holder<MapDecorationType> HARBOR_MARK = Registry.registerForHolder(
		BuiltInRegistries.MAP_DECORATION_TYPE, FarShores.id("harbor"), new MapDecorationType(FarShores.id("harbor"), true, false)
	);

	private ModContent() {
	}

	static void init() {
		Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB,
			FarShores.id("far_shores"),
			FabricCreativeModeTab.builder()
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
				.build()
		);
	}

	private static Block blockOnly(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, FarShores.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		Block block = blockOnly(name, factory, properties);
		item(name, p -> new BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix());
		return block;
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, FarShores.id(name));
		Item item = factory.apply(properties.setId(key));
		if (item instanceof BlockItem blockItem) {
			blockItem.registerBlocks(Item.BY_BLOCK, item);
		}

		return Registry.register(BuiltInRegistries.ITEM, key, item);
	}
}
