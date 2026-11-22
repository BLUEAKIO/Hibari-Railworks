package com.kivotosrailway;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KivotosRailwayMod implements ModInitializer {
	public static final String MOD_ID = "hibarirail";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		KrWorldDataStore.register();
		KivotosRailwayBlocks.registerAll();
		KrStandalonePsd.registerAll();
		if (FabricLoader.getInstance().isModLoaded("mtr")) {
			KrStationCodeNetworking.register();
			KrPsdDisplayNetworking.register();
			KrConfigBackup.register();
			KivotosRailwayFacilities.registerAll();
			KivotosRailwayCreativeTabs.registerAll();
		} else {
			KivotosRailwayCreativeTabs.registerStandalone();
		}
		LOGGER.info("Hibari Railworks initialized");
	}
}
