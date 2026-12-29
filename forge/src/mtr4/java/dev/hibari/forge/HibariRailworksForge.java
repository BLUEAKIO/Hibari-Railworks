package dev.hibari.forge;

import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.forge.blocks.ForgeBuildingBlocks;
import dev.hibari.forge.network.ForgeDoorNumberNetwork;
import dev.hibari.forge.network.ForgeStationCodeNetwork;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
//? if >=1.20.4 {
/*
import dev.hibari.forge.network.compat.SimpleChannel;
*/
//? } else {
import net.minecraftforge.network.NetworkRegistry;
//? }
import net.minecraftforge.registries.RegisterEvent;

@Mod("hibarirail")
public final class HibariRailworksForge {
	public HibariRailworksForge() {
		var bus = FMLJavaModLoadingContext.get().getModEventBus();
		ForgeBuildingBlocks.register(bus);
		bus.addListener(HibariRailworksForge::register);
		ForgeCreativeTabs.register(bus);
		String version = "3";
		//? if >=1.20.4 {
		/*
		ForgeDoorNumberNetwork.register(SimpleChannel.create(new ResourceLocation("hibarirail", "door_numbers"),
				version));
		*/
		//? } else {
		ForgeDoorNumberNetwork.register(NetworkRegistry.newSimpleChannel(new ResourceLocation("hibarirail", "door_numbers"),
				() -> version, version::equals, version::equals));
		//? }
		String stationVersion = "1";
		//? if >=1.20.4 {
		/*
		ForgeStationCodeNetwork.register(SimpleChannel.create(new ResourceLocation("hibarirail", "station_codes"),
				stationVersion));
		*/
		//? } else {
		ForgeStationCodeNetwork.register(NetworkRegistry.newSimpleChannel(new ResourceLocation("hibarirail", "station_codes"),
				() -> stationVersion, stationVersion::equals, stationVersion::equals));
		//? }
	}

	private static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, helper -> HibariRailworksFacilities.blocks(helper::register));
		event.register(Registries.ITEM, helper -> HibariRailworksFacilities.items(helper::register));
		event.register(Registries.BLOCK_ENTITY_TYPE, helper -> HibariRailworksFacilities.types(helper::register));
	}
}
