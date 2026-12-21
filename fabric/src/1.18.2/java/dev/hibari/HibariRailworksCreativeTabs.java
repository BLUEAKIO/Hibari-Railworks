package dev.hibari;

import dev.hibari.blocks.HibariRailworksBlocks;
import dev.hibari.door.HibariRailworksFacilities;
import net.fabricmc.fabric.api.client.itemgroup.FabricItemGroupBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.function.Consumer;

public final class HibariRailworksCreativeTabs {

	private HibariRailworksCreativeTabs() { }

	public static void registerAll() {
		register("building_blocks", HibariRailworksBlocks.buildingBlocksIconBlock(), HibariRailworksBlocks::appendBuildingItems);
		register("platform_screen_doors", HibariRailworksFacilities.MAIN_PSD_DOOR, HibariRailworksFacilities::appendItems);
	}

	private static net.minecraft.world.item.CreativeModeTab register(String name, ItemLike icon, Consumer<Consumer<ItemLike>> items) {
		return FabricItemGroupBuilder.create(new ResourceLocation("hibarirail", "kr_minecraft_" + name))
				.icon(() -> new ItemStack(icon))
				.appendItems(stacks -> items.accept(item -> stacks.add(new ItemStack(item))))
				.build();
	}
}
