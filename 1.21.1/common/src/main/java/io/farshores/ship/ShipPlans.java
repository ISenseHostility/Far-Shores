package io.farshores.ship;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.farshores.ModContent;
import io.farshores.platform.OldTag;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Everything about a finished ship that goes with her into a bottle. */
public record ShipPlans(ResourceLocation planks, ResourceLocation logs, DyeColor sail, boolean hold, boolean lamp, Optional<Component> name) {
	public static final ShipPlans PLAIN = new ShipPlans(ResourceLocation.withDefaultNamespace("oak_planks"), ResourceLocation.withDefaultNamespace("spruce_log"), DyeColor.WHITE, true, true, Optional.empty());
	public static final Codec<ShipPlans> CODEC = codec(ComponentSerialization.CODEC);

	private static final String OLD_KEY = "ShipPlans";
	/** As 1.20.1 wrote them: with the name as JSON in a string. */
	private static final Codec<ShipPlans> OLD_CODEC = codec(Codec.STRING.xmap(ShipPlans::readName, Component::getString));

	private static Codec<ShipPlans> codec(Codec<Component> name) {
		return RecordCodecBuilder.create(i -> i.group(
			ResourceLocation.CODEC.fieldOf("planks").forGetter(ShipPlans::planks),
			ResourceLocation.CODEC.fieldOf("logs").forGetter(ShipPlans::logs),
			DyeColor.CODEC.fieldOf("sail").forGetter(ShipPlans::sail),
			Codec.BOOL.optionalFieldOf("hold", false).forGetter(ShipPlans::hold),
			Codec.BOOL.optionalFieldOf("lamp", false).forGetter(ShipPlans::lamp),
			name.optionalFieldOf("name").forGetter(ShipPlans::name)
		).apply(i, ShipPlans::new));
	}

	private static Component readName(String json) {
		try {
			return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElseGet(() -> Component.literal(json));
		} catch (JsonParseException notJson) {
			return Component.literal(json);
		}
	}

	/** The ship in this bottle. */
	public static @Nullable ShipPlans of(ItemStack bottle) {
		return OldTag.read(bottle, ModContent.SHIP_PLANS, OLD_KEY, OLD_CODEC);
	}

	/** One from an older world gets a new label. */
	static void carried(ItemStack bottle) {
		OldTag.settle(bottle, ModContent.SHIP_PLANS, OLD_KEY, OLD_CODEC);
	}
}
