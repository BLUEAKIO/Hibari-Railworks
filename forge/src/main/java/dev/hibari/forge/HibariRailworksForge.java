package dev.hibari.forge;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.forge.blocks.ForgeBuildingBlocks;
import dev.hibari.forge.network.ForgeDoorLampNetwork;
import dev.hibari.forge.network.ForgeDisplayNetwork;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.nio.file.Files;

/** Forge registration for Hibari's shared blocks and platform doors. */
@Mod("hibarirail")
public final class HibariRailworksForge {
	public HibariRailworksForge() {
		var owner = ModList.get().getModFileById("hibarirail");
		if (ModList.get().getModFiles().stream().anyMatch(file -> file != owner
				&& Files.isRegularFile(file.getFile().findResource("hibari-public-ids.txt")))) {
			throw new IllegalStateException("Another mod already provides the Hibari Railworks registry IDs");
		}
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		ForgeBuildingBlocks.register(bus);
		HibariRailworksFacilities.register(bus);
		ForgeCreativeTabs.register(bus);
		ForgeDisplayNetwork.register();
		ForgeDoorLampNetwork.register();
		//? if <1.20 {
		/*

		*/
		//? } else {
		bus.addListener(ForgeYmtrFontPack::addPack);
		//? }
		MinecraftForge.EVENT_BUS.addListener(LegacyExtshapeRecipeMigration::onServerAboutToStart);
	}
}
