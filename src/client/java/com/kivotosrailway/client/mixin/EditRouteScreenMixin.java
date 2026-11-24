package com.kivotosrailway.client.mixin;

import com.kivotosrailway.client.KrStationCodeClient;
import com.kivotosrailway.client.KrRouteStationNumberRow;
import com.kivotosrailway.KrLineCodeCollision;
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
	@Unique private String kivotosrailway$initialCode;
	@Unique private int kivotosrailway$initialColor;
	@Unique private int kivotosrailway$revision;
	@Unique private List<KrRouteStationNumberRow> kivotosrailway$stationRows;
	@Unique private int kivotosrailway$stationScroll;
	@Unique private int kivotosrailway$stationRevision;
	@Unique private static final int STATION_ROW_HEIGHT = 24;
	@Unique private static final int STATION_ROW_START = 126;

	protected EditRouteScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void kivotosrailway$initCode(CallbackInfo ci) {
		KrStationCodeClient.request();
		final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
		final String currentValue;
		if (kivotosrailway$lineCode == null) {
			kivotosrailway$initialColor = route.color;
			kivotosrailway$initialCode = KrStationCodeClient.lineCode(route.color);
			currentValue = kivotosrailway$initialCode;
		} else {
			currentValue = kivotosrailway$lineCode.getValue();
		}
		kivotosrailway$lineCode = new EditBox(font, width / 2, 76, Math.max(80, width / 2 - 20), 18,
				Component.translatable("gui.hibarirail.line_code"));
		kivotosrailway$lineCode.setMaxLength(24);
		kivotosrailway$lineCode.setValue(currentValue);
		kivotosrailway$lineCode.setEditable(KrStationCodeClient.isReady());
		kivotosrailway$revision = KrStationCodeClient.revision();
		addRenderableWidget(kivotosrailway$lineCode);
		if (kivotosrailway$stationRows == null) {
			final Map<Long, Station> stations = new LinkedHashMap<>();
			for (final var platform : route.platformIds) {
				final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
				if (station != null) stations.putIfAbsent(station.id, station);
			}
			kivotosrailway$stationRows = new ArrayList<>();
			stations.forEach((id, station) -> kivotosrailway$stationRows.add(new KrRouteStationNumberRow(id, station.name)));
		}
		final int fieldWidth = Math.min(80, Math.max(56, width / 5));
		for (final KrRouteStationNumberRow row : kivotosrailway$stationRows) {
			final String value = row.field == null ? KrStationCodeClient.stationNumber(row.stationId, route.color) : row.field.getValue();
			if (row.field == null) row.initialValue = value;
			row.field = new EditBox(font, width - 16 - fieldWidth, 0, fieldWidth, 18,
					Component.translatable("gui.hibarirail.station_number"));
			row.field.setMaxLength(24);
			row.field.setValue(value);
			row.field.setEditable(KrStationCodeClient.isReady() && ClientData.hasPermission());
			addRenderableWidget(row.field);
		}
		kivotosrailway$layoutStationRows();
		kivotosrailway$stationRevision = KrStationCodeClient.revision();
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void kivotosrailway$syncCode(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		if (kivotosrailway$lineCode != null && KrStationCodeClient.isReady() &&
				kivotosrailway$revision != KrStationCodeClient.revision()) {
			final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
			final boolean unchanged = kivotosrailway$lineCode.getValue().equals(kivotosrailway$initialCode);
			kivotosrailway$initialCode = KrStationCodeClient.lineCode(route.color);
			if (unchanged) kivotosrailway$lineCode.setValue(kivotosrailway$initialCode);
			kivotosrailway$revision = KrStationCodeClient.revision();
		}
		if (kivotosrailway$lineCode != null) kivotosrailway$lineCode.setEditable(KrStationCodeClient.isReady());
		if (kivotosrailway$stationRows != null) {
			if (KrStationCodeClient.isReady() && kivotosrailway$stationRevision != KrStationCodeClient.revision()) {
				final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
				for (final KrRouteStationNumberRow row : kivotosrailway$stationRows) {
					final String latest = KrStationCodeClient.stationNumber(row.stationId, route.color);
					if (row.field.getValue().equals(row.initialValue)) row.field.setValue(latest);
					row.initialValue = latest;
				}
				kivotosrailway$stationRevision = KrStationCodeClient.revision();
			}
			for (final KrRouteStationNumberRow row : kivotosrailway$stationRows) {
				row.field.setEditable(KrStationCodeClient.isReady() && ClientData.hasPermission());
			}
		}
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void kivotosrailway$renderCode(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		graphics.drawString(font, Component.translatable("gui.hibarirail.line_code"), width / 2, 60, 0xFFFFFFFF);
		if (kivotosrailway$lineCode != null && KrStationCodeClient.isReady()) {
			final Route current = (Route) ((EditNameColorScreenBaseAccessor) this).kivotosrailway$getData();
			final String proposed = kivotosrailway$lineCode.getValue().trim();
			if (!proposed.isEmpty() && !KrLineCodeCollision.key(proposed)
					.equals(KrLineCodeCollision.key(kivotosrailway$initialCode))) {
				final var assignments = ClientData.ROUTES.stream().map(route ->
						new KrLineCodeCollision.Assignment(route.id, route.color,
								KrStationCodeClient.lineCode(route.id, route.color))).toList();
				if (KrStationCodeClient.hasLineRecord(proposed)
						|| !KrLineCodeCollision.find(assignments, List.of(current.id), proposed).isEmpty()) {
					final String warning = Component.translatable("gui.hibarirail.code_collision_legacy").getString();
					graphics.drawString(font, font.plainSubstrByWidth(warning, Math.max(40, width / 2 - 20)),
							width / 2, 98, 0xFFFFAA00);
				}
			}
		}
		if (kivotosrailway$stationRows == null) return;
		final int left = kivotosrailway$stationPanelLeft();
		final String header = Component.translatable("gui.hibarirail.route_station_numbers").getString();
		graphics.drawString(font, font.plainSubstrByWidth(header, width - left - 16),
				left, 108, 0xFFFFFFFF);
		if (kivotosrailway$stationRows.isEmpty()) {
			graphics.drawString(font, Component.translatable("gui.hibarirail.no_route_stations"),
					left, STATION_ROW_START, 0xFFAAAAAA);
		}
		for (int i = 0; i < kivotosrailway$stationRows.size(); i++) {
			final KrRouteStationNumberRow row = kivotosrailway$stationRows.get(i);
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
		return width / 2 + 16;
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
		if (KrStationCodeClient.isReady() && kivotosrailway$lineCode != null &&
				(route.color != kivotosrailway$initialColor || !kivotosrailway$lineCode.getValue().trim().equals(kivotosrailway$initialCode))) {
			KrStationCodeClient.update(false, route.id, route.color, kivotosrailway$lineCode.getValue());
		}
		if (KrStationCodeClient.isReady() && ClientData.hasPermission() && kivotosrailway$stationRows != null) {
			final Map<Long, String> changes = new LinkedHashMap<>();
			for (final KrRouteStationNumberRow row : kivotosrailway$stationRows) {
				final String value = row.field.getValue().trim();
				if (!value.equals(row.initialValue)) changes.put(row.stationId, value);
			}
			KrStationCodeClient.updateStationBatch(route.id, route.color, changes);
		}
	}

}
