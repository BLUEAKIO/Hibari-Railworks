package dev.hibari;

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
		HibariRailworksBlocks.registerAll();
		HibariRailworksFacilities.registerAll();
		OldDoorItemMigration.register();
		HibariRailworksCreativeTabs.registerAll();
		LOGGER.info("Hibari Railworks initialized");
	}
}
