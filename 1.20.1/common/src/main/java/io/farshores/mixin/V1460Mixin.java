package io.farshores.mixin;

import com.mojang.datafixers.schemas.Schema;
import com.mojang.datafixers.types.templates.TypeTemplate;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.datafix.schemas.V1460;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells the game what our mobs and the ship carry, so that it brings that up to date as well when a world moves to a
 * newer version. Without this it gives up on them and on whatever they ride: a stack of 64 in the hold would come out as
 * one. Every later version of the game's data builds on this one.
 */
@Mixin(V1460.class)
public abstract class V1460Mixin {
	@Inject(method = "registerEntities", at = @At("RETURN"), remap = false)
	private void farshores$registerOurs(Schema schema, CallbackInfoReturnable<Map<String, Supplier<TypeTemplate>>> cir) {
		Map<String, Supplier<TypeTemplate>> known = cir.getReturnValue();
		known.put("farshores:ship", known.get("minecraft:chest_minecart"));
		known.put("farshores:harbormaster", known.get("minecraft:villager"));
		known.put("farshores:lanternjaw", known.get("minecraft:guardian"));
	}
}
