package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;
import com.mojang.logging.LogUtils;
import mtr.data.Route;
import mtr.screen.EditNameColorScreenBase;
import mtr.screen.EditRouteScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;

/** Forge uses native screen events; only YMTR's unchanged, non-Minecraft data field is inspected. */
@Mod.EventBusSubscriber(modid = "hibarirail", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeLineSettings {
	private static final Map<Screen, LinePowerSupplyControl> CONTROLS = new WeakHashMap<>();
	private static Field routeData;

	private ForgeLineSettings() { }

	@SubscribeEvent
	public static void init(ScreenEvent.Init.Post event) {
		if (!(event.getScreen() instanceof EditRouteScreen screen)) return;
		try {
			// Verified against YMTR 3.6.7.1 and 3.6.7.2; Forge has no accessor Mixin infrastructure.
			if (routeData == null) {
				routeData = EditNameColorScreenBase.class.getDeclaredField("data");
				routeData.setAccessible(true);
			}
			final Route route = (Route) routeData.get(screen);
			final int x = Math.max(190, screen.width / 2);
			final LinePowerSupplyControl control = new LinePowerSupplyControl(route.id, x, 76,
					Math.max(80, screen.width - x - 20));
			event.addListener(control.button());
			CONTROLS.put(screen, control);
		} catch (ReflectiveOperationException exception) {
			LogUtils.getLogger().error("Unable to add Hibari line power-supply selector to YMTR route editor", exception);
		}
	}

	@SubscribeEvent
	public static void render(ScreenEvent.Render.Pre event) {
		final LinePowerSupplyControl control = CONTROLS.get(event.getScreen());
		if (control != null) control.refresh();
	}

	@SubscribeEvent
	public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
		CONTROLS.clear();
		StationCodeClient.clear();
	}
}
