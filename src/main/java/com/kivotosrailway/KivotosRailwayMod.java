package com.kivotosrailway;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KivotosRailwayMod implements ModInitializer {
	public static final String MOD_ID = "hibarirail";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		KrWorldDataStore.register();
		KivotosRailwayBlocks.registerAll();
		if (FabricLoader.getInstance().isModLoaded("mtr")) {
			KrStationCodeNetworking.register();
			KrPsdDisplayNetworking.register();
			KrConfigBackup.register();
			KivotosRailwayFacilities.registerAll();
			UseBlockCallback.EVENT.register((player, level, hand, hit) ->
					!level.isClientSide && !player.isSpectator()
							&& player.getItemInHand(hand).is(KivotosRailwayFacilities.KR_CONSOLE)
							? InteractionResult.SUCCESS : InteractionResult.PASS);
			KivotosRailwayCreativeTabs.registerAll();
		} else {
			KivotosRailwayCreativeTabs.registerStandalone();
		}
		LOGGER.info("Hibari Railworks initialized");
	}
}
