package dev.hibari.forge;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.forge.blocks.ForgeBuildingBlocks;
import dev.hibari.forge.network.ForgeDoorLampNetwork;
import dev.hibari.forge.network.ForgeDisplayNetwork;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Forge registration for Hibari's shared blocks and platform doors. */
@Mod("hibarirail")
public final class HibariRailworksForge {
	public HibariRailworksForge() {
		if (ModList.get().isLoaded("kivotosrailway")) {
			throw new IllegalStateException("Hibari Railworks and KR-Mod share registry IDs and cannot be installed together");
		}
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		ForgeBuildingBlocks.register(bus);
		HibariRailworksFacilities.register(bus);
		ForgeCreativeTabs.register(bus);
		ForgeDisplayNetwork.register();
		ForgeDoorLampNetwork.register();
		bus.addListener(ForgeYmtrFontPack::addPack);
		MinecraftForge.EVENT_BUS.addListener(LegacyExtshapeRecipeMigration::onServerAboutToStart);
	}
}
