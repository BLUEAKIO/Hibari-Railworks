package dev.hibari.door.number;

import net.minecraft.world.item.Item;

/** Loader interaction callbacks select door groups before YMTR consumes the click. */
public final class DoorNumberToolItem extends Item {
	public DoorNumberToolItem() {
		super(new Properties().stacksTo(1));
	}
}
