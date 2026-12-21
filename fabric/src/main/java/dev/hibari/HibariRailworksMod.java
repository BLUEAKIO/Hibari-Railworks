package dev.hibari;

import dev.hibari.blocks.HibariRailworksBlocks;
import dev.hibari.compat.OldDoorItemMigration;
import dev.hibari.door.HibariRailworksFacilities;
import dev.hibari.door.lamp.DoorLampNetworking;
import dev.hibari.door.number.DoorNumberNetworking;
import dev.hibari.station.StationCodeNetworking;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HibariRailworksMod implements ModInitializer {
	public static final String MOD_ID = "hibarirail";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		StationCodeNetworking.register();
		DoorNumberNetworking.register();
		DoorLampNetworking.register();
		HibariRailworksBlocks.registerAll();
		HibariRailworksFacilities.registerAll();
		OldDoorItemMigration.register();
		HibariRailworksCreativeTabs.registerAll();
		LOGGER.info("Hibari Railworks initialized");
	}
}
