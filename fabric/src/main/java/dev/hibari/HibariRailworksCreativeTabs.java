package dev.hibari;

import dev.hibari.blocks.HibariRailworksBlocks;
import dev.hibari.door.HibariRailworksFacilities;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Defines every Hibari creative-mode tab in one place. */
public final class HibariRailworksCreativeTabs {

	private HibariRailworksCreativeTabs() {
	}

	public static void registerAll() {
		register("minecraft_building_blocks", "itemGroup.hibarirail.minecraft_building_blocks", HibariRailworksBlocks.buildingBlocksIconBlock().asItem(), HibariRailworksBlocks::appendBuildingItems);
		register("minecraft_platform_screen_doors", "itemGroup.hibarirail.minecraft_platform_screen_doors", HibariRailworksFacilities.MAIN_PSD_DOOR, HibariRailworksFacilities::appendItems);
	}

	private static void register(String id, String translationKey, Item icon, java.util.function.Consumer<CreativeModeTab.Output> items) {
		register(id, translationKey, icon, items, false);
	}

	private static CreativeModeTab register(String id, String translationKey, Item icon, java.util.function.Consumer<CreativeModeTab.Output> items, boolean searchable) {
		//? if 1.19.4 {
		/*
		CreativeModeTab.Builder builder = FabricItemGroup.builder(new ResourceLocation(HibariRailworksMod.MOD_ID, id));
		*/
		//? } else {
		CreativeModeTab.Builder builder = FabricItemGroup.builder();
		//? }
		if (searchable) {
			// Keep the tab a CATEGORY so its items remain in Minecraft's global search index.
			builder.backgroundSuffix("item_search.png");
		}
		//? if 1.19.4 {
		/*
		return builder
		*/
		//? } else {
		return Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, new ResourceLocation(HibariRailworksMod.MOD_ID, id), builder
		//? }
				.icon(() -> new ItemStack(icon))
				.title(Component.translatable(translationKey))
				.displayItems((parameters, output) -> items.accept(output))
				//? if 1.19.4 {
				/*
				.build();
				*/
				//? } else {
				.build());
				//? }
	}
}
