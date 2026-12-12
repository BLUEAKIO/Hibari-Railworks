package dev.hibari.forge;

import dev.hibari.door.HibariRailworksFacilities;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Converts retained KR item aliases in old player inventories to Hibari IDs. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeLegacyItemMigration {
	private ForgeLegacyItemMigration() { }

	@SubscribeEvent
	public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity().level().isClientSide) return;
		convert(event.getEntity().getInventory());
		convert(event.getEntity().getEnderChestInventory());
	}

	@SubscribeEvent
	public static void pickup(EntityItemPickupEvent event) {
		if (event.getEntity().level().isClientSide) return;
		ItemStack stack = event.getItem().getItem();
		ItemStack replacement = HibariRailworksFacilities.publicStackForOld(stack);
		if (replacement != stack) event.getItem().setItem(replacement);
	}

	private static void convert(Container inventory) {
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			ItemStack replacement = HibariRailworksFacilities.publicStackForOld(stack);
			if (replacement != stack) inventory.setItem(slot, replacement);
		}
		inventory.setChanged();
	}
}
