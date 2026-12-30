package io.farshores.forge;

import io.farshores.FarShores;
import io.farshores.ModContent;
import io.farshores.deep.Lanternjaw;
import io.farshores.platform.Registrar;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;

@Mod(FarShores.MOD_ID)
public class FarShoresForge {
	public FarShoresForge(FMLJavaModLoadingContext context) {
		Messages.open();
		RegisterEvent.getBus(context.getModBusGroup()).addListener(FarShoresForge::register);
		EntityAttributeCreationEvent.BUS.addListener(event -> ModContent.attributes((type, attributes) -> event.put(type, attributes.build())));
		SpawnPlacementRegisterEvent.BUS.addListener(event -> event.register(
			ModContent.LANTERNJAW, SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Lanternjaw::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE
		));

		PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> FarShores.joined((ServerPlayer) event.getEntity()));
		PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> FarShores.left((ServerPlayer) event.getEntity()));
		TickEvent.LevelTickEvent.Post.BUS.addListener(event -> {
			if (event.level() instanceof ServerLevel level) {
				FarShores.ticked(level);
			}
		});
		RegisterCommandsEvent.BUS.addListener(event -> FarShores.commands(event.getDispatcher()));
		LootTableLoadEvent.BUS.addListener(event -> {
			if (event.getName().equals(BuiltInLootTables.FISHING_TREASURE.identifier()) && event.getTable() != null) {
				FarShores.addBottleCatch(event.getTable());
			}
		});

		if (FMLEnvironment.dist == Dist.CLIENT) {
			FarShoresForgeClient.start(context.getModBusGroup());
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
