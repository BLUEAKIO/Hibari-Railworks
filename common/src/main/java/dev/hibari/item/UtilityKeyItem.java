package dev.hibari.item;

import net.minecraft.world.item.Item;

/** Devices decide how to use the key; it has no modes or consumable state. */
public final class UtilityKeyItem extends Item {
	public UtilityKeyItem() {
		super(new Properties().stacksTo(1));
	}
}
