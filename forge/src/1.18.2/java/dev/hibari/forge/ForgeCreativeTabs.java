package dev.hibari.forge;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.forge.blocks.ForgeBuildingBlocks;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ForgeCreativeTabs {
	private ForgeCreativeTabs() { }

	public static void register(IEventBus bus) {
		register("building_blocks", ForgeBuildingBlocks::buildingBlocksIconBlock, ForgeBuildingBlocks::appendBuildingItems);
		register("platform_screen_doors", () -> HibariRailworksFacilities.MAIN_PSD_DOOR, HibariRailworksFacilities::appendItems);
	}

	private static void register(String name, Supplier<ItemLike> icon, Consumer<Consumer<ItemLike>> items) {
		new CreativeModeTab("hibarirail.kr_minecraft_" + name) {
			@Override public ItemStack makeIcon() { return new ItemStack(icon.get()); }
			@Override public void fillItemList(NonNullList<ItemStack> stacks) {
				items.accept(item -> stacks.add(new ItemStack(item)));
			}
		};
	}
}
