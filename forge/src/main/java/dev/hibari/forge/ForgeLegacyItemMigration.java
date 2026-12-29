package dev.hibari.forge;

import dev.hibari.door.HibariRailworksFacilities;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
//? if <1.19 {
/*
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
*/
//? } else {
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
//? }
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Normalize retained item aliases in inventories, open containers, cursor stacks and drops. */
@Mod.EventBusSubscriber(modid = "hibarirail", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeLegacyItemMigration {
	private ForgeLegacyItemMigration() { }

	@SubscribeEvent
	public static void loggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		//? if <1.19 {
		/*
		if (!(event.getPlayer() instanceof ServerPlayer player)) return;
		*/
		//? } else {
		if (!(event.getEntity() instanceof ServerPlayer player)) return;
		//? }
		convert(player.getEnderChestInventory());
		normalizePlayer(player);
	}

	@SubscribeEvent
	public static void opened(PlayerContainerEvent.Open event) {
		//? if <1.19 {
		/*
		if (event.getPlayer() instanceof ServerPlayer player) normalizePlayer(player);
		*/
		//? } else {
		if (event.getEntity() instanceof ServerPlayer player) normalizePlayer(player);
		//? }
	}

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.START && event.player instanceof ServerPlayer) normalizePlayer(event.player);
	}

	public static void normalizePlayer(Player player) {
		boolean changed = convert(player.getInventory());
		var menu = player.containerMenu;
		ItemStack carried = menu.getCarried();
		ItemStack replacement = HibariRailworksFacilities.publicStackForOld(carried);
		if (replacement != carried) { menu.setCarried(replacement); changed = true; }
		if (player instanceof ServerPlayer) {
			for (var slot : menu.slots) {
				ItemStack stack = slot.getItem();
				ItemStack normalized = HibariRailworksFacilities.publicStackForOld(stack);
				if (normalized != stack) { slot.set(normalized); changed = true; }
			}
			if (changed) {
				menu.broadcastChanges();
				if (menu != player.inventoryMenu) player.inventoryMenu.broadcastChanges();
			}
		}
	}

	@SubscribeEvent
	//? if <1.19 {
	/*
	public static void loaded(EntityJoinWorldEvent event) {
		if (!event.getWorld().isClientSide && event.getEntity() instanceof ItemEntity dropped) normalizeDrop(dropped);
	*/
	//? } else {
	public static void loaded(EntityJoinLevelEvent event) {
		if (!event.getLevel().isClientSide && event.getEntity() instanceof ItemEntity dropped) normalizeDrop(dropped);
	//? }
	}

	@SubscribeEvent
	public static void pickup(EntityItemPickupEvent event) {
		//? if <1.19 {
		/*
		if (!event.getPlayer().level.isClientSide) normalizeDrop(event.getItem());
		*/
		//? } else if 1.19.4 {
		/*
		if (!event.getEntity().level.isClientSide) normalizeDrop(event.getItem());
		*/
		//? } else {
		if (!event.getEntity().level().isClientSide) normalizeDrop(event.getItem());
		//? }
	}

	private static void normalizeDrop(ItemEntity entity) {
		ItemStack original = entity.getItem();
		ItemStack replacement = HibariRailworksFacilities.publicStackForOld(original);
		if (replacement != original) entity.setItem(replacement);
	}

	private static boolean convert(Container inventory) {
		boolean changed = false;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			ItemStack replacement = HibariRailworksFacilities.publicStackForOld(stack);
			if (replacement != stack) { inventory.setItem(slot, replacement); changed = true; }
		}
		if (changed) inventory.setChanged();
		return changed;
	}
}
