package com.kivotosrailway;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KivotosRailwayMod implements ModInitializer {
	public static final String MOD_ID = "hibarirail";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		KrStationCodeNetworking.register();
		KrPsdDisplayNetworking.register();
		KrConfigBackup.register();
		KivotosRailwayBlocks.registerAll();
		KivotosRailwayFacilities.registerAll();
		KivotosRailwayCreativeTabs.registerAll();
		LOGGER.info("Hibari Railworks initialized");
	}
}
