package com.kivotosrailway.client;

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
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;

/** KR's own dashboard entry point; route codes are its first working module. */
public final class KrConsoleScreen extends Screen {
	private static final int ROW_START = 79;
	private static final int ROW_HEIGHT = 24;
	private final List<LineGroup> lines = new ArrayList<>();
	private final List<Button> routeButtons = new ArrayList<>();
	private EditBox search;
	private String query = "";
	private int scroll;
	private int routeCount;
	private int codeRevision;

	public KrConsoleScreen() {
		super(Component.translatable("gui.hibarirail.console"));
	}

	@Override
	protected void init() {
		KrStationCodeClient.request();
		final int left = Math.max(16, width / 2 - 180);
		final int panelWidth = Math.min(360, width - 32);
		search = new EditBox(font, left, 50, panelWidth, 18, Component.translatable("gui.hibarirail.console_search"));
		search.setMaxLength(80);
		search.setHint(Component.translatable("gui.hibarirail.console_search"));
		search.setValue(query);
		search.setResponder(value -> {
			query = value;
			scroll = 0;
			rebuildRoutes();
		});
		addRenderableWidget(search);
		routeButtons.clear();
		for (int slot = 0; slot < visibleRows(); slot++) {
			final int row = slot;
			final Button button = Button.builder(Component.empty(), ignored -> openRow(row))
					.bounds(left, ROW_START + slot * ROW_HEIGHT, panelWidth, 20).build();
			routeButtons.add(addRenderableWidget(button));
		}
		final int footerWidth = Math.min(360, width - 32);
		final int footerButtonWidth = (footerWidth - 12) / 3;
		final int footerLeft = (width - footerWidth) / 2;
		addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.settings_title"),
				ignored -> minecraft.setScreen(new KrSettingsScreen(this)))
				.bounds(footerLeft, height - 28, footerButtonWidth, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.health_title"),
				ignored -> minecraft.setScreen(new KrConsoleHealthScreen(this)))
				.bounds(footerLeft + footerButtonWidth + 6, height - 28, footerButtonWidth, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
				.bounds(footerLeft + 2 * (footerButtonWidth + 6), height - 28, footerButtonWidth, 20).build());
		rebuildRoutes();
	}

	private int visibleRows() {
		return Math.max(1, (height - ROW_START - 39) / ROW_HEIGHT);
	}

	private void rebuildRoutes() {
		lines.clear();
		final String filter = query.trim().toLowerCase(Locale.ROOT);
		final Map<String, LineGroup> grouped = new LinkedHashMap<>();
		ClientData.ROUTES.stream().sorted(Comparator.comparingLong(route -> route.id)).forEach(route -> {
			final String name = KrLineIdentity.displayName(route);
			final String code = KrStationCodeClient.lineCode(route.id, route.color);
			final String key = route.color + ":" + (code.isBlank()
					? KrStationCodeClient.importMtrLineInfo() ? name.toLowerCase(Locale.ROOT) : "temporary"
					: code.toUpperCase(Locale.ROOT));
			grouped.computeIfAbsent(key,
					ignored -> new LineGroup(name, route.color)).routes.add(route);
		});
		grouped.values().forEach(line -> {
			line.routes.sort(Comparator.comparing(KrConsoleScreen::direction).thenComparingLong(route -> route.id));
			if (filter.isEmpty() || line.name.toLowerCase(Locale.ROOT).contains(filter)
					|| KrStationCodeClient.lineCode(line.routes.get(0).id, line.color).toLowerCase(Locale.ROOT).contains(filter)
					|| line.routes.stream().anyMatch(route -> Long.toString(route.id).contains(filter)
							|| direction(route).toLowerCase(Locale.ROOT).contains(filter))) lines.add(line);
		});
		refreshButtons();
		routeCount = ClientData.ROUTES.size();
		codeRevision = KrStationCodeClient.revision();
	}

	private void refreshButtons() {
		scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - routeButtons.size())));
		for (int slot = 0; slot < routeButtons.size(); slot++) {
			final Button button = routeButtons.get(slot);
			final int index = scroll + slot;
			button.visible = index < lines.size();
			if (!button.visible) continue;
			final LineGroup line = lines.get(index);
			final String code = KrStationCodeClient.lineCode(line.routes.get(0).id, line.color);
			final String details = line.routes.size() == 1 ? direction(line.routes.get(0))
					: Component.translatable("gui.hibarirail.console_direction_count", line.routes.size()).getString();
			final String label = (code.isBlank() || code.equalsIgnoreCase(line.name) ? "" : code + "  ")
					+ line.name + "  ·  " + details;
			button.setMessage(Component.literal(font.plainSubstrByWidth(label, button.getWidth() - 14)));
		}
	}

	private void openRow(int slot) {
		final int index = scroll + slot;
		if (index < lines.size()) {
			final LineGroup line = lines.get(index);
			minecraft.setScreen(new KrConsoleRouteCodesScreen(this, line.routes, line.name));
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (mouseY >= ROW_START && mouseY < height - 34) {
			scroll -= (int) Math.signum(amount);
			refreshButtons();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (routeCount != ClientData.ROUTES.size() || codeRevision != KrStationCodeClient.revision()) rebuildRoutes();
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.console_routes"), width / 2, 32, 0xAAAAAA);
		if (lines.isEmpty()) {
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.console_no_routes"),
					width / 2, ROW_START + 6, 0xAAAAAA);
		}
		if (lines.size() > routeButtons.size()) {
			graphics.drawCenteredString(font, (scroll + 1) + "-" + Math.min(scroll + routeButtons.size(), lines.size())
					+ " / " + lines.size(), width / 2, height - 39, 0xAAAAAA);
		}
		refreshButtons();
		super.render(graphics, mouseX, mouseY, delta);
		for (int slot = 0; slot < routeButtons.size(); slot++) {
			final int index = scroll + slot;
			if (index >= lines.size()) break;
			final Button button = routeButtons.get(slot);
			graphics.fill(button.getX() + 3, button.getY() + 3, button.getX() + 7, button.getY() + 17,
					0xFF000000 | lines.get(index).color);
		}
	}

	static String direction(Route route) {
		String first = null;
		String last = null;
		for (final var platform : route.platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			if (station == null) continue;
			final String name = station.name.split("\\|", 2)[0];
			if (first == null) first = name;
			last = name;
		}
		return first == null ? "#" + route.id : first + " → " + last;
	}

	private static final class LineGroup {
		private final String name;
		private final int color;
		private final List<Route> routes = new ArrayList<>();

		private LineGroup(String name, int color) {
			this.name = name;
			this.color = color;
		}
	}
}
