package com.kivotosrailway;

import net.minecraft.world.item.Item;

/** Selection is handled before YMTR block interaction by UseBlockCallback. */
public final class KrDoorNumberToolItem extends Item {
	public KrDoorNumberToolItem() {
		super(new Properties().stacksTo(1));
	}
}
