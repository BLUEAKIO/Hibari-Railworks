package dev.hibari.client.mixin;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.render.RouteStationNumberRow;
import dev.hibari.client.screen.LinePowerSupplyControl;
import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
import mtr.screen.EditRouteScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mixin(EditRouteScreen.class)
public abstract class EditRouteScreenMixin extends Screen {
	@Unique private EditBox kivotosrailway$lineCode;
	@Unique private LinePowerSupplyControl kivotosrailway$powerSupply;
	@Unique private String kivotosrailway$initialCode;
	@Unique private int kivotosrailway$initialColor;
	@Unique private int kivotosrailway$revision;
	@Unique private List<RouteStationNumberRow> kivotosrailway$stationRows;
	@Unique private int kivotosrailway$stationScroll;
	@Unique private int kivotosrailway$stationRevision;
	@Unique private static final int STATION_ROW_HEIGHT = 24;
	@Unique private static final int STATION_ROW_START = 156;

	protected EditRouteScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void kivotosrailway$initCode(CallbackInfo ci) {
		final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
		final String currentValue;
		if (kivotosrailway$lineCode == null) {
			kivotosrailway$initialColor = route.color;
			kivotosrailway$initialCode = StationCodeClient.lineCode(route.color);
			currentValue = kivotosrailway$initialCode;
		} else {
			currentValue = kivotosrailway$lineCode.getValue();
		}
		final int supplyX = Math.max(190, width / 2);
		kivotosrailway$lineCode = new EditBox(font, supplyX, 76, Math.max(80, width - supplyX - 20), 18,
				Component.translatable("gui.hibarirail.line_code"));
		kivotosrailway$lineCode.setMaxLength(24);
		kivotosrailway$lineCode.setValue(currentValue);
		kivotosrailway$lineCode.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
		kivotosrailway$revision = StationCodeClient.revision();
		addRenderableWidget(kivotosrailway$lineCode);
		kivotosrailway$powerSupply = new LinePowerSupplyControl(route.id, supplyX, 104,
				Math.max(80, width - supplyX - 20));
		addRenderableWidget(kivotosrailway$powerSupply.button());
		if (kivotosrailway$stationRows == null) {
			final Map<Long, Station> stations = new LinkedHashMap<>();
			for (final var platform : route.platformIds) {
				final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
				if (station != null) stations.putIfAbsent(station.id, station);
			}
			kivotosrailway$stationRows = new ArrayList<>();
			stations.forEach((id, station) -> kivotosrailway$stationRows.add(new RouteStationNumberRow(id, station.name)));
		}
		final int fieldWidth = Math.min(80, Math.max(56, width / 5));
		for (final RouteStationNumberRow row : kivotosrailway$stationRows) {
			final String value = row.field == null ? StationCodeClient.stationNumber(row.stationId, route.color) : row.field.getValue();
			if (row.field == null) row.initialValue = value;
			row.field = new EditBox(font, width - 16 - fieldWidth, 0, fieldWidth, 18,
					Component.translatable("gui.hibarirail.station_number"));
			row.field.setMaxLength(24);
			row.field.setValue(value);
			row.field.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
			addRenderableWidget(row.field);
		}
		kivotosrailway$layoutStationRows();
		kivotosrailway$stationRevision = StationCodeClient.revision();
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void kivotosrailway$syncCode(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (kivotosrailway$powerSupply != null) kivotosrailway$powerSupply.refresh();
		if (kivotosrailway$lineCode != null && StationCodeClient.isReady() &&
				kivotosrailway$revision != StationCodeClient.revision()) {
			final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
			final boolean unchanged = kivotosrailway$lineCode.getValue().equals(kivotosrailway$initialCode);
			kivotosrailway$initialCode = StationCodeClient.lineCode(route.color);
			if (unchanged) kivotosrailway$lineCode.setValue(kivotosrailway$initialCode);
			kivotosrailway$revision = StationCodeClient.revision();
		}
		if (kivotosrailway$lineCode != null) kivotosrailway$lineCode.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
		if (kivotosrailway$stationRows != null) {
			if (StationCodeClient.isReady() && kivotosrailway$stationRevision != StationCodeClient.revision()) {
				final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
				for (final RouteStationNumberRow row : kivotosrailway$stationRows) {
					final String latest = StationCodeClient.stationNumber(row.stationId, route.color);
					if (row.field.getValue().equals(row.initialValue)) row.field.setValue(latest);
					row.initialValue = latest;
				}
				kivotosrailway$stationRevision = StationCodeClient.revision();
			}
			for (final RouteStationNumberRow row : kivotosrailway$stationRows) {
				row.field.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
			}
		}
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void kivotosrailway$renderCode(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		graphics.drawString(font, Component.translatable("gui.hibarirail.line_code"), kivotosrailway$lineCode.getX(), 60, 0xFFFFFFFF);
		if (kivotosrailway$stationRows == null) return;
		final int left = kivotosrailway$stationPanelLeft();
		final String header = Component.translatable("gui.hibarirail.route_station_numbers").getString();
		graphics.drawString(font, font.plainSubstrByWidth(header, width - left - 16),
				left, STATION_ROW_START - 18, 0xFFFFFFFF);
		if (kivotosrailway$stationRows.isEmpty()) {
			graphics.drawString(font, Component.translatable("gui.hibarirail.no_route_stations"),
					left, STATION_ROW_START, 0xFFAAAAAA);
		}
		for (int i = 0; i < kivotosrailway$stationRows.size(); i++) {
			final RouteStationNumberRow row = kivotosrailway$stationRows.get(i);
			if (!row.field.visible) continue;
			final String name = row.name.split("\\|", 2)[0];
			final String label = (i + 1) + ". " + name;
			graphics.drawString(font, font.plainSubstrByWidth(label, row.field.getX() - left - 6),
					left, row.field.getY() + 5, 0xFFFFFFFF);
		}
		final int visible = kivotosrailway$visibleStationRows();
		if (kivotosrailway$stationRows.size() > visible) {
			graphics.drawString(font, (kivotosrailway$stationScroll + 1) + "-"
					+ Math.min(kivotosrailway$stationScroll + visible, kivotosrailway$stationRows.size())
					+ " / " + kivotosrailway$stationRows.size(), left, height - 17, 0xFFAAAAAA);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (kivotosrailway$stationRows != null && mouseX >= kivotosrailway$stationPanelLeft()
				&& mouseY >= STATION_ROW_START && mouseY < height - 20) {
			kivotosrailway$stationScroll -= (int) Math.signum(amount);
			kivotosrailway$layoutStationRows();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Unique
	private int kivotosrailway$stationPanelLeft() {
		return Math.max(190, width / 2 + 16);
	}

	@Unique
	private void kivotosrailway$layoutStationRows() {
		final int visible = kivotosrailway$visibleStationRows();
		kivotosrailway$stationScroll = Math.max(0,
				Math.min(kivotosrailway$stationScroll, Math.max(0, kivotosrailway$stationRows.size() - visible)));
		for (int i = 0; i < kivotosrailway$stationRows.size(); i++) {
			final EditBox field = kivotosrailway$stationRows.get(i).field;
			field.setY(STATION_ROW_START + (i - kivotosrailway$stationScroll) * STATION_ROW_HEIGHT);
			field.visible = i >= kivotosrailway$stationScroll && i < kivotosrailway$stationScroll + visible;
			if (!field.visible) field.setFocused(false);
		}
	}

	@Unique
	private int kivotosrailway$visibleStationRows() {
		return Math.max(1, (height - STATION_ROW_START - 24) / STATION_ROW_HEIGHT);
	}

	@Inject(method = "saveData", at = @At("TAIL"), remap = false)
	private void kivotosrailway$saveCode(CallbackInfo ci) {
		final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
		if (!StationCodeClient.isReady() || !ClientData.hasPermission()) return;
		if (kivotosrailway$lineCode != null &&
				(route.color != kivotosrailway$initialColor || !kivotosrailway$lineCode.getValue().trim().equals(kivotosrailway$initialCode))) {
			StationCodeClient.update(false, route.id, route.color, kivotosrailway$lineCode.getValue());
		}
		if (kivotosrailway$stationRows != null) {
			final Map<Long, String> changes = new LinkedHashMap<>();
			for (final RouteStationNumberRow row : kivotosrailway$stationRows) {
				final String value = row.field.getValue().trim();
				if (!value.equals(row.initialValue)) changes.put(row.stationId, value);
			}
			StationCodeClient.updateStationBatch(route.id, route.color, changes);
		}
	}

}
