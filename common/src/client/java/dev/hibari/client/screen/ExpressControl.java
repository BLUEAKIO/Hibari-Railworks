package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.ExpressEdit;
import mtr.client.ClientData;
import net.minecraft.client.gui.components.CycleButton;
//? if <1.19 {
//? } else {
import net.minecraft.client.gui.components.Tooltip;
//? }
import net.minecraft.network.chat.Component;

/** One service per MTR route, including separate settings for the return journey. */
public final class ExpressControl {
	private final long routeId;
	private final CycleButton<Boolean> button;
	private boolean waiting;
	private int receipt;
	private long submittedAt;

	public ExpressControl(long routeId, int x, int y, int width) {
		this.routeId = routeId;
		//? if <1.19 {
		/*
		button = CycleButton.<Boolean>builder(express -> new net.minecraft.network.chat.TranslatableComponent(express
		*/
		//? } else {
		button = CycleButton.<Boolean>builder(express -> Component.translatable(express
		//? }
				? "gui.hibarirail.service_express" : "gui.hibarirail.service_local"))
				.withValues(false, true).withInitialValue(StationCodeClient.codes().isExpress(routeId))
				//? if <1.19 {
				/*
				.withTooltip(value -> net.minecraft.client.Minecraft.getInstance().font.split(new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.service_hint"), 180))
				.create(x, y, width, 20, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.service_type"),
				*/
				//? } else {
				.withTooltip(value -> Tooltip.create(Component.translatable("gui.hibarirail.service_hint")))
				.create(x, y, width, 20, Component.translatable("gui.hibarirail.service_type"),
				//? }
						(widget, express) -> {
							waiting = true;
							receipt = StationCodeClient.codes().receipt();
							submittedAt = System.nanoTime();
							widget.active = false;
							StationCodeClient.updateExpress(new ExpressEdit(routeId, express));
						});
		refresh();
	}

	public CycleButton<Boolean> button() { return button; }

	public void refresh() {
		var codes = StationCodeClient.codes();
		if (waiting && receipt != codes.receipt()) waiting = false;
		if (waiting && System.nanoTime() - submittedAt >= 3_000_000_000L) {
			waiting = false;
			StationCodeClient.request();
		}
		if (!waiting && button.getValue() != codes.isExpress(routeId)) button.setValue(codes.isExpress(routeId));
		button.active = !waiting && StationCodeClient.canEditExpress() && ClientData.hasPermission();
	}
}
