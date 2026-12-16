package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.LinePowerSupply;
import mtr.client.ClientData;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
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
		button = CycleButton.<LinePowerSupply>builder(supply -> Component.translatable(supply.translationKey()))
				.withValues(LinePowerSupply.values())
				.withInitialValue(StationCodeClient.powerSupply(routeId))
				.create(x, y, width, 20, Component.translatable("gui.hibarirail.power_supply"),
						(widget, supply) -> {
							awaitingSnapshot = true;
						submittedReceipt = StationCodeClient.codes().receipt();
							submittedAt = System.nanoTime();
							widget.active = false;
							StationCodeClient.updatePowerSupply(routeId, supply);
						});
		button.setTooltip(Tooltip.create(Component.translatable("gui.hibarirail.power_supply_hint")));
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
