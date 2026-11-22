package com.kivotosrailway.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

/** Optional Mod Menu entry point; Minecraft can run without Mod Menu installed. */
public final class KrModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return FabricLoader.getInstance().isModLoaded("mtr") ? KrSettingsScreen::new : null;
	}
}
