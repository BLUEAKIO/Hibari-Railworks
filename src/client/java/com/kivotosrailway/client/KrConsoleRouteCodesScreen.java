package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodes;
import com.kivotosrailway.KrStationCodeNetworking;
import com.kivotosrailway.KrLineCodeCollision;
import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Edits KR display codes without changing YMTR's route or station objects. */
public final class KrConsoleRouteCodesScreen extends Screen {
	private static final int ROW_START = 145;
	private static final int ROW_HEIGHT = 25;
	private final Screen parent;
	private final List<Route> routes;
	private final String lineName;
	private final int color;
	private final List<Row> rows = new ArrayList<>();
	private EditBox lineCode;
	private Button textColorButton;
	private Button directionButton;
	private Button saveButton;
	private Button servicesButton;
	private final KrConsoleSaveStatus saveStatus = new KrConsoleSaveStatus();
	private String initialLineCode;
	private int initialTextColorMode;
	private int textColorMode;
	private int revision;
	private int scroll;
	private int selectedDirection;
	private String collisionConfirmedCode;

	public KrConsoleRouteCodesScreen(Screen parent, List<Route> routes, String lineName) {
		super(Component.translatable("gui.hibarirail.console_route_codes"));
		this.parent = parent;
		this.routes = List.copyOf(routes);
		this.lineName = lineName;
		this.color = routes.get(0).color;
		final Map<Long, Station> stations = new LinkedHashMap<>();
		for (final Route route : routes) {
			for (final var platform : route.platformIds) {
				final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
				if (station != null) stations.putIfAbsent(station.id, station);
			}
		}
		stations.forEach((id, station) -> rows.add(new Row(id, station.name, rows.size())));
		sortRows();
	}

	@Override
	protected void init() {
		KrStationCodeClient.request();
		final int left = Math.max(16, width / 2 - 170);
		final int right = Math.min(width - 16, width / 2 + 170);
		final String value = lineCode == null ? KrStationCodeClient.lineCode(routes.get(0).id, color) : lineCode.getValue();
		if (lineCode == null) initialLineCode = value;
		if (textColorButton == null) {
			initialTextColorMode = KrStationCodeClient.lineTextColor(routes.get(0).id, color);
			textColorMode = initialTextColorMode;
		}
		directionButton = addRenderableWidget(Button.builder(Component.empty(), ignored -> {
			selectedDirection = (selectedDirection + 1) % routes.size();
			sortRows();
			refreshDirection();
			layoutRows();
		}).bounds(left, 44, right - left, 20).build());
		refreshDirection();
		final int codeWidth = (right - left - 8) / 2;
		lineCode = new EditBox(font, left, 87, codeWidth, 18, Component.translatable("gui.hibarirail.line_code"));
		lineCode.setMaxLength(24);
		lineCode.setValue(value);
		lineCode.setResponder(changed -> {
			if (!changed.trim().equals(collisionConfirmedCode)) collisionConfirmedCode = null;
		});
		addRenderableWidget(lineCode);
		textColorButton = addRenderableWidget(Button.builder(Component.empty(), ignored -> {
			textColorMode = textColorMode == KrStationCodes.TEXT_COLOR_WHITE
					? KrStationCodes.TEXT_COLOR_BLACK : KrStationCodes.TEXT_COLOR_WHITE;
			refreshTextColor();
		}).bounds(left + codeWidth + 8, 87, right - left - codeWidth - 8, 20).build());
		refreshTextColor();
		for (final Row row : rows) {
			final String number = row.field == null
					? KrStationCodeClient.stationNumber(row.stationId, routes.get(0).id, color) : row.field.getValue();
			if (row.field == null) row.initialValue = number;
			row.field = new EditBox(font, right - 80, 0, 80, 18, Component.translatable("gui.hibarirail.station_number"));
			row.field.setMaxLength(24);
			row.field.setValue(number);
			addRenderableWidget(row.field);
		}
		final int footerWidth = Math.min(340, width - 32);
		final int footerLeft = (width - footerWidth) / 2;
		final int footerButtonWidth = (footerWidth - 12) / 3;
		saveButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_save"),
				ignored -> save()).bounds(footerLeft, height - 28, footerButtonWidth, 20).build());
		servicesButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_route_services"),
				ignored -> minecraft.setScreen(new KrConsoleRouteServicesScreen(this, routes, lineName)))
				.bounds(footerLeft + footerButtonWidth + 6, height - 28, footerButtonWidth, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), ignored -> onClose())
				.bounds(footerLeft + 2 * (footerButtonWidth + 6), height - 28, footerButtonWidth, 20).build());
		layoutRows();
		revision = KrStationCodeClient.revision();
	}

	private void refreshDirection() {
		final String label = Component.translatable("gui.hibarirail.console_direction",
				selectedDirection + 1, routes.size(), KrConsoleScreen.direction(routes.get(selectedDirection))).getString();
		directionButton.setMessage(Component.literal(font.plainSubstrByWidth(label, directionButton.getWidth() - 14)));
		directionButton.active = routes.size() > 1;
	}

	private void refreshTextColor() {
		final String mode = textColorMode == KrStationCodes.TEXT_COLOR_BLACK ? "black" : "white";
		textColorButton.setMessage(Component.translatable("gui.hibarirail.line_text_color_" + mode));
	}

	private void sortRows() {
		final Map<Long, Integer> order = new HashMap<>();
		for (final var platform : routes.get(selectedDirection).platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			if (station != null) order.putIfAbsent(station.id, order.size());
		}
		rows.sort(Comparator.comparingInt((Row row) -> order.getOrDefault(row.stationId, Integer.MAX_VALUE))
				.thenComparingInt(row -> row.originalOrder));
		scroll = 0;
	}

	private int visibleRows() {
		return Math.max(1, (height - ROW_START - 75) / ROW_HEIGHT);
	}

	private void layoutRows() {
		final int visible = visibleRows();
		scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - visible)));
		for (int i = 0; i < rows.size(); i++) {
			final EditBox field = rows.get(i).field;
			field.setY(ROW_START + (i - scroll) * ROW_HEIGHT);
			field.visible = i >= scroll && i < scroll + visible;
			if (!field.visible) field.setFocused(false);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (mouseY >= ROW_START && mouseY < height - 38) {
			scroll -= (int) Math.signum(amount);
			layoutRows();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		final int saveResult = saveStatus.poll();
		if (saveResult == KrStationCodeNetworking.RESULT_CODE_COLLISION)
			collisionConfirmedCode = lineCode.getValue().trim();
		if (saveResult == KrStationCodeNetworking.RESULT_OK) {
			collisionConfirmedCode = null;
			initialLineCode = lineCode.getValue().trim();
			initialTextColorMode = textColorMode;
			for (final Row row : rows) row.initialValue = row.field.getValue().trim();
		}
		if (KrStationCodeClient.isReady() && revision != KrStationCodeClient.revision()) {
			collisionConfirmedCode = null;
			final String latestCode = KrStationCodeClient.lineCode(routes.get(0).id, color);
			if (lineCode.getValue().equals(initialLineCode)) lineCode.setValue(latestCode);
			initialLineCode = latestCode;
			final int latestTextColor = KrStationCodeClient.lineTextColor(routes.get(0).id, color);
			if (textColorMode == initialTextColorMode) textColorMode = latestTextColor;
			initialTextColorMode = latestTextColor;
			refreshTextColor();
			for (final Row row : rows) {
				final String latest = KrStationCodeClient.stationNumber(row.stationId, routes.get(0).id, color);
				if (row.field.getValue().equals(row.initialValue)) row.field.setValue(latest);
				row.initialValue = latest;
			}
			revision = KrStationCodeClient.revision();
		}
		final boolean editable = KrStationCodeClient.isReady() && ClientData.hasPermission() && !saveStatus.pending();
		lineCode.setEditable(editable);
		textColorButton.active = editable;
		for (final Row row : rows) row.field.setEditable(editable);
		saveButton.active = editable;
		servicesButton.active = !saveStatus.pending();
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(lineName, width - 32),
				width / 2, 29, 0xAAAAAA);
		final int left = Math.max(16, width / 2 - 170);
		graphics.drawString(font, Component.translatable("gui.hibarirail.line_code"), left, 74, 0xFFFFFF);
		graphics.drawString(font, Component.translatable("gui.hibarirail.line_text_color"),
				textColorButton.getX(), 74, 0xFFFFFF);
		graphics.drawString(font, Component.translatable("gui.hibarirail.route_station_numbers"), left, 128, 0xFFFFFF);
		final String draftCode = lineCode.getValue().trim();
		if (!KrLineCodeCollision.key(draftCode).equals(KrLineCodeCollision.key(initialLineCode))) {
			final List<Route> collisions = codeCollisions(draftCode);
			if (!collisions.isEmpty()) {
				final Route other = collisions.get(0);
				final String warning = Component.translatable("gui.hibarirail.code_collision_warning",
						other.name.split("\\|", 2)[0], other.id, collisions.size()).getString();
				graphics.drawString(font, font.plainSubstrByWidth(warning, width - 32), left, 110, 0xFFFFAA00);
			} else if (KrStationCodeClient.hasLineRecord(draftCode)) {
				graphics.drawString(font, Component.translatable("gui.hibarirail.code_collision_saved_record"),
						left, 110, 0xFFFFAA00);
			}
		}
		if (rows.isEmpty()) graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.no_route_stations"),
				width / 2, ROW_START + 6, 0xAAAAAA);
		for (int i = 0; i < rows.size(); i++) {
			final Row row = rows.get(i);
			if (!row.field.visible) continue;
			final String label = (i + 1) + ". " + row.name.split("\\|", 2)[0];
			graphics.drawString(font, font.plainSubstrByWidth(label, row.field.getX() - left - 8),
					left, row.field.getY() + 5, 0xFFFFFF);
		}
		if (rows.size() > visibleRows()) graphics.drawCenteredString(font, (scroll + 1) + "-"
				+ Math.min(scroll + visibleRows(), rows.size()) + " / " + rows.size(), width / 2, height - 39, 0xAAAAAA);
		if (!editable) graphics.drawCenteredString(font, Component.translatable(KrStationCodeClient.isReady()
				? saveStatus.pending() ? "gui.hibarirail.console_saving"
					: "gui.hibarirail.console_read_only" : "gui.hibarirail.console_waiting"),
				width / 2, height - 66, 0xFFAAAAAA);
		if (!saveStatus.noticeKey().isEmpty()) graphics.drawCenteredString(font,
				Component.translatable(saveStatus.noticeKey()), width / 2, height - 50, 0xFFFFFF);
		super.render(graphics, mouseX, mouseY, delta);
	}

	private void save() {
		if (!KrStationCodeClient.isReady() || !ClientData.hasPermission() || saveStatus.pending()) return;
		final String code = lineCode.getValue().trim();
		final Map<Long, String> changes = new LinkedHashMap<>();
		final Map<Long, String> oldValues = new LinkedHashMap<>();
		for (final Row row : rows) {
			final String value = row.field.getValue().trim();
			if (!value.equals(row.initialValue)) {
				changes.put(row.stationId, value);
				oldValues.put(row.stationId, row.initialValue);
			}
		}
		if (code.equals(initialLineCode) && textColorMode == initialTextColorMode && changes.isEmpty()) {
			saveStatus.notice("gui.hibarirail.console_no_changes");
			return;
		}
		if (code.length() > KrStationCodeNetworking.MAX_CODE_LENGTH || changes.values().stream()
				.anyMatch(value -> value.length() > KrStationCodeNetworking.MAX_CODE_LENGTH)) {
			saveStatus.notice("gui.hibarirail.console_code_too_long");
			return;
		}
		final boolean codeChanged = !KrLineCodeCollision.key(code).equals(KrLineCodeCollision.key(initialLineCode));
		if (codeChanged && (KrStationCodeClient.hasLineRecord(code) || !codeCollisions(code).isEmpty())
				&& !code.equals(collisionConfirmedCode)) {
			collisionConfirmedCode = code;
			saveStatus.notice("gui.hibarirail.code_collision_confirm");
			return;
		}
		saveStatus.begin(KrStationCodeClient.saveConsoleLine(routes.get(0).id, color,
				initialLineCode, code, initialTextColorMode, textColorMode, oldValues, changes,
				codeChanged && code.equals(collisionConfirmedCode)));
	}

	private List<Route> codeCollisions(String code) {
		final var assignments = ClientData.ROUTES.stream().map(route ->
				new KrLineCodeCollision.Assignment(route.id, route.color,
						KrStationCodeClient.lineCode(route.id, route.color))).toList();
		return KrLineCodeCollision.find(assignments, routes.stream().map(route -> route.id).toList(), code)
				.stream().map(assignment -> ClientData.DATA_CACHE.routeIdMap.get(assignment.routeId()))
				.filter(Objects::nonNull).toList();
	}

	@Override
	public void onClose() {
		if (saveStatus.pending()) return;
		minecraft.setScreen(parent);
	}

	private static final class Row {
		private final long stationId;
		private final String name;
		private final int originalOrder;
		private String initialValue = "";
		private EditBox field;

		private Row(long stationId, String name, int originalOrder) {
			this.stationId = stationId;
			this.name = name;
			this.originalOrder = originalOrder;
		}
	}
}
