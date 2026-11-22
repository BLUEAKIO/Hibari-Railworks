package com.kivotosrailway.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Keep classes linked to YMTR out of the standalone client initialization path. */
public final class KivotosRailwayClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (FabricLoader.getInstance().isModLoaded("mtr")) {
			new KrYmtrClientInitializer().onInitializeClient();
		}
	}
}
