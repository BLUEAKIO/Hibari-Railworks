package dev.hibari.forge;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.forge.blocks.ForgeBuildingBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

/** Mirrors Fabric's public tabs and item ordering, including hidden Lanzhou doors. */
public final class ForgeCreativeTabs {
	private static final DeferredRegister<CreativeModeTab> TABS =
			DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "hibarirail");

	static {
		TABS.register("kr_minecraft_building_blocks", () -> CreativeModeTab.builder()
				.icon(() -> new ItemStack(ForgeBuildingBlocks.buildingBlocksIconBlock()))
				.title(Component.translatable("itemGroup.hibarirail.kr_minecraft_building_blocks"))
				.displayItems((parameters, output) -> ForgeBuildingBlocks.appendBuildingItems(output))
				.build());
		TABS.register("kr_minecraft_platform_screen_doors", () -> CreativeModeTab.builder()
				.icon(() -> new ItemStack(HibariRailworksFacilities.MAIN_PSD_DOOR))
				.title(Component.translatable("itemGroup.hibarirail.kr_minecraft_platform_screen_doors"))
				.displayItems((parameters, output) -> HibariRailworksFacilities.appendItems(output))
				.build());
	}

	private ForgeCreativeTabs() { }

	public static void register(IEventBus bus) {
		TABS.register(bus);
	}
}
