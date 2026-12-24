package dev.hibari.client.mixin;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.screen.StationNumberScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.mtr.core.data.Station;
import org.mtr.mapping.holder.ClickableWidget;
import org.mtr.mapping.mapper.ScreenExtension;
import org.mtr.mod.screen.DashboardList;
import org.mtr.mod.screen.EditStationScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EditStationScreen.class, remap = false)
abstract class TransitEditStationScreenMixin extends ScreenExtension {
	@Shadow(remap = false) private DashboardList exitParentList;
	@Shadow(remap = false) private DashboardList exitDestinationList;

	@Inject(method = "init2", at = @At("TAIL"))
	private void hibarirail$addStationCodeButton(CallbackInfo ci) {
		exitParentList.y += 26;
		exitDestinationList.y += 26;
		exitParentList.height = Math.max(20, exitParentList.height - 26);
		exitDestinationList.height = Math.max(20, exitDestinationList.height - 26);
		final int buttonWidth = Math.min(160, Math.max(80, width - 20));
		addChild(new ClickableWidget(Button.builder(Component.translatable("gui.hibarirail.station_numbers"), button -> {
			if (!StationCodeClient.isReady()) StationCodeClient.request();
			final Station station = (Station) ((TransitEditNameColorScreenBaseAccessor) (Object) this).hibarirail$data();
			Minecraft.getInstance().setScreen(new StationNumberScreen((Screen) (Object) this, station));
		}).bounds((width - buttonWidth) / 2, 70, buttonWidth, 20).build()));
	}
}
