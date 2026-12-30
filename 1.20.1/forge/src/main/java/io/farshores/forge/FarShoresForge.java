package io.farshores.forge;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.deep.Lanternjaw;
import io.farshores.platform.Registrar;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;

@Mod(FarShores.MOD_ID)
public class FarShoresForge {
	public FarShoresForge() {
		FarShores.begin();
		Messages.open();
		IEventBus mod = FMLJavaModLoadingContext.get().getModEventBus();
		mod.addListener(FarShoresForge::register);
		mod.addListener((EntityAttributeCreationEvent event) -> ModContent.attributes((type, attributes) -> event.put(type, attributes.build())));
		mod.addListener((SpawnPlacementRegisterEvent event) -> event.register(
			ModContent.LANTERNJAW, SpawnPlacements.Type.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Lanternjaw::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE
		));

		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> FarShores.joined((ServerPlayer) event.getEntity()));
		MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> FarShores.left((ServerPlayer) event.getEntity()));
		MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
				FarShores.ticked(level);
			}
		});
		MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> FarShores.commands(event.getDispatcher()));
		MinecraftForge.EVENT_BUS.addListener((LootTableLoadEvent event) -> {
			if (event.getName().equals(BuiltInLootTables.FISHING_TREASURE) && event.getTable() != null) {
				FarShores.addBottleCatch(event.getTable().getPool("main"));
			}
		});

		if (FMLEnvironment.dist == Dist.CLIENT) {
			FarShoresForgeClient.start(mod);
		}
	}

	private static void register(RegisterEvent event) {
		ModContent.register(event.getRegistryKey(), new Registrar() {
			@Override
			public <T> void put(ResourceKey<? extends Registry<T>> registry, String name, T thing) {
				event.register(registry, FarShores.id(name), () -> thing);
			}
		});
	}
}
