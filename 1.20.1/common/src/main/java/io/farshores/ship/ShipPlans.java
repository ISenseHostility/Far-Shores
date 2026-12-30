package io.farshores.ship;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.farshores.platform.Label;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Everything about a finished ship that goes with her into a bottle. */
public record ShipPlans(ResourceLocation planks, ResourceLocation logs, DyeColor sail, boolean hold, boolean lamp, Optional<Component> name) {
	public static final ShipPlans PLAIN = new ShipPlans(new ResourceLocation("oak_planks"), new ResourceLocation("spruce_log"), DyeColor.WHITE, true, true, Optional.empty());
	public static final Codec<ShipPlans> CODEC = RecordCodecBuilder.create(
		i -> i.group(
			ResourceLocation.CODEC.fieldOf("planks").forGetter(ShipPlans::planks),
			ResourceLocation.CODEC.fieldOf("logs").forGetter(ShipPlans::logs),
			DyeColor.CODEC.fieldOf("sail").forGetter(ShipPlans::sail),
			Codec.BOOL.optionalFieldOf("hold", false).forGetter(ShipPlans::hold),
			Codec.BOOL.optionalFieldOf("lamp", false).forGetter(ShipPlans::lamp),
			ExtraCodecs.FLAT_COMPONENT.optionalFieldOf("name").forGetter(ShipPlans::name)
		).apply(i, ShipPlans::new)
	);

	private static final String KEY = "ShipPlans";

	/** The ship in this bottle. */
	public static @Nullable ShipPlans of(ItemStack bottle) {
		return Label.read(bottle, KEY, CODEC);
	}

	public void writeOn(ItemStack bottle) {
		Label.put(bottle, KEY, CODEC, this);
	}
}
