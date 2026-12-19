package dev.hibari.testing;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Optional development-only client checks. This test mod is never included in a distributable jar. */
@Mod("kr_runtime_checks")
public final class ForgeRuntimeChecks {
	public ForgeRuntimeChecks() {
		var checks = new Mtr4RuntimeChecks(ModList.get().getModContainerById("mtr").orElseThrow().getModInfo().getVersion().toString());
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) checks.tick();
		});
	}
}
