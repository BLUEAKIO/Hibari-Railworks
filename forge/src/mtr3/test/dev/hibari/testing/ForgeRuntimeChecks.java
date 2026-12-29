package dev.hibari.testing;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod("hibari_runtime_checks")
public final class ForgeRuntimeChecks {
	public ForgeRuntimeChecks() {
		var tick = MtrTestWorld.checks(ModList.get().getModContainerById("mtr").orElseThrow().getModInfo().getVersion().toString(), MtrRecolorChecks::run);
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) tick.run();
		});
	}
}
