package io.farshores.deep;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** What a diver's helmet is made of. There is nothing else in the set. */
public enum DivingGear implements ArmorMaterial {
	COPPER;

	@Override
	public int getDurabilityForType(ArmorItem.Type type) {
		return 154;
	}

	@Override
	public int getDefenseForType(ArmorItem.Type type) {
		return 2;
	}

	@Override
	public int getEnchantmentValue() {
		return 8;
	}

	@Override
	public SoundEvent getEquipSound() {
		return SoundEvents.ARMOR_EQUIP_IRON;
	}

	@Override
	public Ingredient getRepairIngredient() {
		return Ingredient.of(Items.COPPER_INGOT);
	}

	/** Where the texture is found: the game looks for it among its own. */
	@Override
	public String getName() {
		return "farshores_divers";
	}

	@Override
	public float getToughness() {
		return 0;
	}

	@Override
	public float getKnockbackResistance() {
		return 0;
	}
}
