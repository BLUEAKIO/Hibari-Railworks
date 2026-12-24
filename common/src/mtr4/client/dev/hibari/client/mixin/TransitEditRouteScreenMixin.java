package dev.hibari.client.mixin;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.screen.RouteStationNumberScreen;
import dev.hibari.client.screen.RouteSettingsScreen;
import dev.hibari.client.screen.TransitStationData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.mtr.core.data.Route;
import org.mtr.mapping.holder.ClickableWidget;
import org.mtr.mapping.mapper.ScreenExtension;
import org.mtr.mod.screen.EditRouteScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EditRouteScreen.class, remap = false)
abstract class TransitEditRouteScreenMixin extends ScreenExtension {
	@Unique private int hibarirail$initialColor;
	@Unique private boolean hibarirail$colorCaptured;

	@Inject(method = "init2", at = @At("TAIL"))
	private void hibarirail$addStationCodeButton(CallbackInfo ci) {
		final Route route = (Route) ((TransitEditNameColorScreenBaseAccessor) (Object) this).hibarirail$data();
		if (!hibarirail$colorCaptured) {
			hibarirail$colorCaptured = true;
			hibarirail$initialColor = route.getColor();
		}
		final int buttonY = Math.max(208, Math.min(220, height - 28));
		final int gap = 8;
		final int buttonWidth = Math.min(160, Math.max(80, (width - 40 - gap) / 2));
		addChild(new ClickableWidget(Button.builder(Component.translatable("gui.hibarirail.station_numbers"), button -> {
			if (!StationCodeClient.isReady()) StationCodeClient.request();
			final int currentColor = route.getColor();
			final int selectedColor = ((TransitEditNameColorScreenBaseAccessor) (Object) this).hibarirail$colorSelector().getColor();
			final int color = selectedColor != currentColor
					&& !TransitStationData.usedByAnotherRoute(route, currentColor) ? currentColor : selectedColor;
			Minecraft.getInstance().setScreen(new RouteStationNumberScreen((Screen) (Object) this, route, color));
		}).bounds(20, buttonY, buttonWidth, 20).build()));
		addChild(new ClickableWidget(Button.builder(Component.translatable("gui.hibarirail.route_settings"), button -> {
			if (!StationCodeClient.isReady()) StationCodeClient.request();
			Minecraft.getInstance().setScreen(new RouteSettingsScreen((Screen) (Object) this, route));
		}).bounds(20 + buttonWidth + gap, buttonY, buttonWidth, 20).build()));
	}

	@Inject(method = "saveData", at = @At("TAIL"))
	private void hibarirail$migrateRouteColor(CallbackInfo ci) {
		final Route route = (Route) ((TransitEditNameColorScreenBaseAccessor) (Object) this).hibarirail$data();
		final int current = route.getColor();
		if (!hibarirail$colorCaptured || current == hibarirail$initialColor) return;
		final int previous = hibarirail$initialColor;
		hibarirail$initialColor = current;
		if (!TransitStationData.usedByAnotherRoute(route, previous)) {
			StationCodeClient.migrateColor(previous, current);
		}
	}
}
