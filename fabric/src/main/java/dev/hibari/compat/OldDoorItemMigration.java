package dev.hibari.compat;

import dev.hibari.door.HibariRailworksFacilities;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Replace saved and dropped door items that use the previous public path. */
public final class OldDoorItemMigration {
	private OldDoorItemMigration() {
	}

	public static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof ItemEntity dropped) {
				final ItemStack original = dropped.getItem();
				final ItemStack replacement = HibariRailworksFacilities.publicStackForOld(original);
				if (replacement != original) dropped.setItem(replacement);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			final Inventory inventory = handler.player.getInventory();
			boolean changed = false;
			for (int slot = 0; slot < inventory.items.size(); slot++) {
				final ItemStack original = inventory.items.get(slot);
				final ItemStack replacement = HibariRailworksFacilities.publicStackForOld(original);
				if (replacement != original) {
					inventory.items.set(slot, replacement);
					changed = true;
				}
			}
			for (int slot = 0; slot < inventory.offhand.size(); slot++) {
				final ItemStack original = inventory.offhand.get(slot);
				final ItemStack replacement = HibariRailworksFacilities.publicStackForOld(original);
				if (replacement != original) {
					inventory.offhand.set(slot, replacement);
					changed = true;
				}
			}
			if (changed) {
				inventory.setChanged();
				handler.player.inventoryMenu.broadcastChanges();
			}
		});
	}
}
