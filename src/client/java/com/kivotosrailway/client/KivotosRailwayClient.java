package com.kivotosrailway.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.RenderType;
import com.kivotosrailway.KrStandalonePsd;

/** Keep classes linked to YMTR out of the standalone client initialization path. */
public final class KivotosRailwayClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		BlockRenderLayerMap.INSTANCE.putBlock(KrStandalonePsd.DOOR, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(KrStandalonePsd.GLASS, RenderType.cutout());
		if (FabricLoader.getInstance().isModLoaded("mtr")) {
			new KrYmtrClientInitializer().onInitializeClient();
		}
	}
}
