package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodeNetworking;
import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Assigns a KR display name to one YMTR route ID. */
public final class KrConsoleRouteServiceEditScreen extends Screen {
	private static final int STOPS_START = 224;
	private static final int STOPS_ROW_HEIGHT = 17;
	private final Screen parent;
	private final Route route;
	private final String lineName;
	private final List<String> stops = new ArrayList<>();
	private EditBox serviceName;
	private Button ordinaryButton;
	private Button rapidButton;
	private Button clearButton;
	private Button saveButton;
	private final KrConsoleSaveStatus saveStatus = new KrConsoleSaveStatus();
	private String initialName;
	private int revision;
	private int stopScroll;

	public KrConsoleRouteServiceEditScreen(Screen parent, Route route, String lineName) {
		super(Component.translatable("gui.hibarirail.console_edit_service"));
		this.parent = parent;
		this.route = route;
		this.lineName = lineName;
		for (final var platform : route.platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			stops.add(station == null ? "#" + platform.platformId : station.name.split("\\|", 2)[0]);
		}
	}

	private int visibleStops() {
		return Math.max(0, (height - STOPS_START - 70) / STOPS_ROW_HEIGHT);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (mouseY >= STOPS_START && mouseY < height - 55) {
			stopScroll -= (int) Math.signum(amount);
			stopScroll = Math.max(0, Math.min(stopScroll, Math.max(0, stops.size() - visibleStops())));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	protected void init() {
		KrStationCodeClient.request();
		final int panelWidth = Math.min(420, width - 32);
		final int left = (width - panelWidth) / 2;
		final String value = serviceName == null ? KrStationCodeClient.routeServiceName(route.id) : serviceName.getValue();
		if (serviceName == null) initialName = value;
		serviceName = new EditBox(font, left, 111, panelWidth, 20,
				Component.translatable("gui.hibarirail.console_service_name"));
		serviceName.setMaxLength(32);
		serviceName.setValue(value);
		serviceName.setHint(Component.translatable("gui.hibarirail.console_service_unset"));
		addRenderableWidget(serviceName);
		final int gap = 6;
		final int buttonWidth = (panelWidth - 2 * gap) / 3;
		ordinaryButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_ordinary"),
				ignored -> serviceName.setValue(Component.translatable("gui.hibarirail.console_ordinary").getString()))
				.bounds(left, 144, buttonWidth, 20).build());
		rapidButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_rapid"),
				ignored -> serviceName.setValue(Component.translatable("gui.hibarirail.console_rapid").getString()))
				.bounds(left + buttonWidth + gap, 144, buttonWidth, 20).build());
		clearButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_clear_service"),
				ignored -> serviceName.setValue(""))
				.bounds(left + 2 * (buttonWidth + gap), 144, buttonWidth, 20).build());
		saveButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_save"),
				ignored -> save()).bounds(width / 2 - 154, height - 28, 148, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), ignored -> onClose())
				.bounds(width / 2 + 6, height - 28, 148, 20).build());
		revision = KrStationCodeClient.revision();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (saveStatus.poll() == KrStationCodeNetworking.RESULT_OK) initialName = serviceName.getValue().trim();
		if (KrStationCodeClient.isReady() && revision != KrStationCodeClient.revision()) {
			final String latest = KrStationCodeClient.routeServiceName(route.id);
			if (serviceName.getValue().equals(initialName)) serviceName.setValue(latest);
			initialName = latest;
			revision = KrStationCodeClient.revision();
		}
		final boolean editable = KrStationCodeClient.isReady() && ClientData.hasPermission() && !saveStatus.pending();
		serviceName.setEditable(editable);
		ordinaryButton.active = editable;
		rapidButton.active = editable;
		clearButton.active = editable;
		saveButton.active = editable;
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 13, 0xFFFFFF);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(lineName, width - 32), width / 2, 31, 0xAAAAAA);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(KrConsoleScreen.direction(route), width - 32),
				width / 2, 50, 0xFFFFFF);
		graphics.drawCenteredString(font, "Route ID: " + route.id, width / 2, 68, 0xAAAAAA);
		graphics.drawString(font, Component.translatable("gui.hibarirail.console_service_name"),
				serviceName.getX(), 97, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.console_service_note"),
				width / 2, 182, 0xAAAAAA);
		graphics.drawString(font, Component.translatable("gui.hibarirail.console_stops"),
				serviceName.getX(), 206, 0xFFFFFF);
		for (int slot = 0; slot < visibleStops() && stopScroll + slot < stops.size(); slot++) {
			final int index = stopScroll + slot;
			final String label = (index + 1) + ". " + stops.get(index);
			graphics.drawString(font, font.plainSubstrByWidth(label, serviceName.getWidth()),
					serviceName.getX(), STOPS_START + slot * STOPS_ROW_HEIGHT, 0xFFFFFF);
		}
		if (stops.size() > visibleStops()) {
			graphics.drawCenteredString(font, (stopScroll + 1) + "-"
					+ Math.min(stopScroll + visibleStops(), stops.size()) + " / " + stops.size(),
					width / 2, height - 40, 0xAAAAAA);
		}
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
		final String value = serviceName.getValue().trim();
		if (value.equals(initialName)) {
			saveStatus.notice("gui.hibarirail.console_no_changes");
			return;
		}
		if (value.length() > KrStationCodeNetworking.MAX_SERVICE_NAME_LENGTH) {
			saveStatus.notice("gui.hibarirail.console_service_too_long");
			return;
		}
		saveStatus.begin(KrStationCodeClient.saveConsoleService(route.id, initialName, value));
	}

	@Override
	public void onClose() {
		if (saveStatus.pending()) return;
		minecraft.setScreen(parent);
	}
}
