package com.kivotosrailway;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Defines every KR creative-mode tab in one place. */
public final class KivotosRailwayCreativeTabs {

	private KivotosRailwayCreativeTabs() {
	}

	public static void registerAll() {
		register("kr_minecraft_building_blocks", "itemGroup.hibarirail.kr_minecraft_building_blocks", KivotosRailwayBlocks.buildingBlocksIconBlock().asItem(), KivotosRailwayBlocks::appendBuildingItems);
		register("kr_minecraft_railway_facilities", "itemGroup.hibarirail.kr_minecraft_railway_facilities", KivotosRailwayFacilities.MAIN_PSD_DOOR, KivotosRailwayFacilities::appendItems);
	}

	public static void registerStandalone() {
		register("kr_minecraft_building_blocks", "itemGroup.hibarirail.kr_minecraft_building_blocks", KivotosRailwayBlocks.buildingBlocksIconBlock().asItem(), KivotosRailwayBlocks::appendBuildingItems);
		register("kr_minecraft_railway_facilities", "itemGroup.hibarirail.kr_minecraft_railway_facilities", KrStandalonePsd.DOOR_ITEM, KrStandalonePsd::appendItems);
	}

	private static void register(String id, String translationKey, Item icon, java.util.function.Consumer<CreativeModeTab.Output> items) {
		register(id, translationKey, icon, items, false);
	}

	private static CreativeModeTab register(String id, String translationKey, Item icon, java.util.function.Consumer<CreativeModeTab.Output> items, boolean searchable) {
		CreativeModeTab.Builder builder = FabricItemGroup.builder();
		if (searchable) {
			// Keep the tab a CATEGORY so its items remain in Minecraft's global search index.
			builder.backgroundSuffix("item_search.png");
		}
		return Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, new ResourceLocation(KivotosRailwayMod.MOD_ID, id), builder
				.icon(() -> new ItemStack(icon))
				.title(Component.translatable(translationKey))
				.displayItems((parameters, output) -> items.accept(output))
				.build());
	}
}
