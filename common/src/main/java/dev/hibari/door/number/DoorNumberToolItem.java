package dev.hibari.door.number;

import net.minecraft.world.item.Item;

/** Selection is handled before YMTR block interaction by UseBlockCallback. */
public final class DoorNumberToolItem extends Item {
	public DoorNumberToolItem() {
		super(new Properties().stacksTo(1));
	}
}
