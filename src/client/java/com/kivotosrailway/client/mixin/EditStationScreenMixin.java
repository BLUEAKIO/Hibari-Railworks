package com.kivotosrailway.client.mixin;

import com.kivotosrailway.client.KrStationCodeClient;
import com.kivotosrailway.client.KrStationNumberScreen;
import mtr.client.ClientData;
import mtr.data.Station;
import mtr.screen.DashboardList;
import mtr.screen.EditStationScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(EditStationScreen.class)
public abstract class EditStationScreenMixin extends Screen {
	@Shadow(remap = false) private DashboardList exitParentList;
	@Shadow(remap = false) private DashboardList exitDestinationList;
	@Invoker(value = "saveData", remap = false)
	public abstract void kivotosrailway$saveStationData();

	protected EditStationScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At(value = "INVOKE", target = "Lmtr/screen/DashboardList;init(Ljava/util/function/Consumer;)V", ordinal = 0, remap = false))
	private void kivotosrailway$moveExitLists(CallbackInfo ci) {
		exitParentList.y = 116;
		exitDestinationList.y = 116;
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void kivotosrailway$addStationNumbers(CallbackInfo ci) {
		KrStationCodeClient.request();
		final Button button = Button.builder(Component.translatable("gui.hibarirail.station_numbers"), ignored -> {
			kivotosrailway$saveStationData();
			final Station station = (Station) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
			minecraft.setScreen(new KrStationNumberScreen(this, station));
		}).bounds(width / 2 - 55, 97, 110, 16).build();
		button.active = ClientData.hasPermission();
		addRenderableWidget(button);
	}

	@Inject(method = "changeEditingExit", at = @At("TAIL"), remap = false)
	private void kivotosrailway$spaceForStationNumbers(String editingExit, int editingDestinationIndex, CallbackInfo ci) {
		exitParentList.height -= 20;
		exitDestinationList.height -= 20;
	}
}
