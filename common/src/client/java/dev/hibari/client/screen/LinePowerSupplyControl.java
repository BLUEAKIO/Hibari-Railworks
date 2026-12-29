package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.LinePowerSupply;
import mtr.client.ClientData;
import net.minecraft.client.gui.components.CycleButton;
//? if <1.19 {
/*

*/
//? } else {
import net.minecraft.client.gui.components.Tooltip;
//? }
import net.minecraft.network.chat.Component;

/** Inline, immediately saved selector shared by the two native route-editor adapters. */
public final class LinePowerSupplyControl {
	private final long routeId;
	private final CycleButton<LinePowerSupply> button;
	private int revision, submittedReceipt;
	private boolean awaitingSnapshot;
	private long submittedAt;

	public LinePowerSupplyControl(long routeId, int x, int y, int width) {
		this.routeId = routeId;
		//? if <1.19 {
		/*
		var builder = CycleButton.<LinePowerSupply>builder(supply -> new net.minecraft.network.chat.TranslatableComponent(supply.translationKey()))
		*/
		//? } else {
		button = CycleButton.<LinePowerSupply>builder(supply -> Component.translatable(supply.translationKey()))
		//? }
				.withValues(LinePowerSupply.values())
				//? if <1.19 {
				/*
				.withInitialValue(StationCodeClient.powerSupply(routeId));
        var font = net.minecraft.client.Minecraft.getInstance().font;
        for (var option : LinePowerSupply.values()) {
            var title = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.power_supply");
            if (font.width(title.append(": ").append(new net.minecraft.network.chat.TranslatableComponent(option.translationKey()))) > width - 8) {
                builder.displayOnlyValue();
                break;
            }
        }
        button = builder
				.withTooltip(value -> java.util.List.of(new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.power_supply_hint").getVisualOrderText()))
				.create(x, y, width, 20, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.power_supply"),
				*/
				//? } else {
				.withInitialValue(StationCodeClient.powerSupply(routeId))
				.create(x, y, width, 20, Component.translatable("gui.hibarirail.power_supply"),
				//? }
						(widget, supply) -> {
							awaitingSnapshot = true;
						submittedReceipt = StationCodeClient.codes().receipt();
							submittedAt = System.nanoTime();
							widget.active = false;
							StationCodeClient.updatePowerSupply(routeId, supply);
						});
		//? if <1.19 {
		/*

		*/
		//? } else {
		button.setTooltip(Tooltip.create(Component.translatable("gui.hibarirail.power_supply_hint")));
		//? }
		revision = StationCodeClient.codes().powerRevision();
		refresh();
		StationCodeClient.request();
	}

	public CycleButton<LinePowerSupply> button() { return button; }

	public void refresh() {
		if (revision != StationCodeClient.codes().powerRevision()
				|| awaitingSnapshot && submittedReceipt != StationCodeClient.codes().receipt()) {
			button.setValue(StationCodeClient.powerSupply(routeId));
			revision = StationCodeClient.codes().powerRevision();
			awaitingSnapshot = false;
		}
		if (awaitingSnapshot && System.nanoTime() - submittedAt >= 3_000_000_000L) {
			// Restore authoritative state if a request was rate-limited or the response was lost.
			awaitingSnapshot = false;
			button.setValue(StationCodeClient.powerSupply(routeId));
			StationCodeClient.request();
		}
		button.active = !awaitingSnapshot && StationCodeClient.canEditPowerSupply() && ClientData.hasPermission();
	}
}
