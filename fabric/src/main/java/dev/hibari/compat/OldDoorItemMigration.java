package dev.hibari.compat;

import dev.hibari.door.HibariRailworksFacilities;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Converts legacy shared item stacks when they enter the world or a saved player inventory. */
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
			normalizeContainer(handler.player.getEnderChestInventory());
			normalizePlayerInventory(handler.player);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) normalizePlayerInventory(player);
		});
	}

	static void normalizePlayerInventory(ServerPlayer player) {
		boolean changed = normalizeInventory(player.getInventory());
		var menu = player.containerMenu;
		ItemStack carried = menu.getCarried();
		ItemStack replacement = HibariRailworksFacilities.publicStackForOld(carried);
		if (replacement != carried) { menu.setCarried(replacement); changed = true; }
		for (var slot : menu.slots) {
			ItemStack original = slot.getItem();
			ItemStack normalized = HibariRailworksFacilities.publicStackForOld(original);
			if (normalized != original) { slot.set(normalized); changed = true; }
		}
		if (changed) {
			menu.broadcastChanges();
			if (menu != player.inventoryMenu) player.inventoryMenu.broadcastChanges();
		}
	}

	private static void normalizeContainer(Container inventory) {
		boolean changed = false;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack original = inventory.getItem(slot);
			ItemStack normalized = HibariRailworksFacilities.publicStackForOld(original);
			if (normalized != original) { inventory.setItem(slot, normalized); changed = true; }
		}
		if (changed) inventory.setChanged();
	}

	public static boolean normalizeInventory(Inventory inventory) {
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
		}
		return changed;
	}
}
