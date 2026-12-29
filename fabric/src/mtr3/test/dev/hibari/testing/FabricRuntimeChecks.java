package dev.hibari.testing;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricRuntimeChecks implements ClientModInitializer {
	@Override public void onInitializeClient() {
		var tick = MtrTestWorld.checks(FabricLoader.getInstance().getModContainer("mtr").orElseThrow().getMetadata().getVersion().getFriendlyString());
		ClientTickEvents.END_CLIENT_TICK.register(client -> tick.run());
	}
}
