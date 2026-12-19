package dev.hibari.testing;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Optional development-only Fabric client checks. This test mod is never included in a distributable jar. */
public final class FabricRuntimeChecks implements ClientModInitializer {
	@Override public void onInitializeClient() {
		var checks = new Mtr4RuntimeChecks(FabricLoader.getInstance().getModContainer("mtr").orElseThrow().getMetadata().getVersion().getFriendlyString());
		ClientTickEvents.END_CLIENT_TICK.register(client -> checks.tick());
	}
}
