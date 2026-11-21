package com.kivotosrailway.client;

import mtr.data.Route;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Lists the individual YMTR routes behind one displayed line. */
public final class KrConsoleRouteServicesScreen extends Screen {
	private static final int ROW_START = 74;
	private static final int ROW_HEIGHT = 25;
	private final Screen parent;
	private final List<Route> routes;
	private final String lineName;
	private final List<Button> routeButtons = new ArrayList<>();
	private int scroll;

	public KrConsoleRouteServicesScreen(Screen parent, List<Route> routes, String lineName) {
		super(Component.translatable("gui.hibarirail.console_route_services"));
		this.parent = parent;
		this.routes = List.copyOf(routes);
		this.lineName = lineName;
	}

	@Override
	protected void init() {
		KrStationCodeClient.request();
		final int panelWidth = Math.min(500, width - 32);
		final int left = (width - panelWidth) / 2;
		routeButtons.clear();
		for (int slot = 0; slot < visibleRows(); slot++) {
			final int row = slot;
			routeButtons.add(addRenderableWidget(Button.builder(Component.empty(), ignored -> openRow(row))
					.bounds(left, ROW_START + slot * ROW_HEIGHT, panelWidth, 20).build()));
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
				.bounds(width / 2 - 70, height - 28, 140, 20).build());
		refreshButtons();
	}

	private int visibleRows() {
		return Math.max(1, (height - ROW_START - 39) / ROW_HEIGHT);
	}

	private void refreshButtons() {
		scroll = Math.max(0, Math.min(scroll, Math.max(0, routes.size() - routeButtons.size())));
		for (int slot = 0; slot < routeButtons.size(); slot++) {
			final Button button = routeButtons.get(slot);
			final int index = scroll + slot;
			button.visible = index < routes.size();
			if (!button.visible) continue;
			final Route route = routes.get(index);
			final String service = KrStationCodeClient.routeServiceName(route.id);
			final String label = (index + 1) + ". " + KrConsoleScreen.direction(route) + "  ·  "
					+ Component.translatable("gui.hibarirail.console_stop_count", route.platformIds.size()).getString()
					+ "  ·  " + (service.isBlank()
					? Component.translatable("gui.hibarirail.console_service_unset").getString() : service);
			button.setMessage(Component.literal(font.plainSubstrByWidth(label, button.getWidth() - 14)));
			button.setTooltip(Tooltip.create(Component.literal(label + "  ·  #" + route.id)));
		}
	}

	private void openRow(int slot) {
		final int index = scroll + slot;
		if (index < routes.size()) {
			minecraft.setScreen(new KrConsoleRouteServiceEditScreen(this, routes.get(index), lineName));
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
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 13, 0xFFFFFF);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(lineName, width - 32), width / 2, 31, 0xAAAAAA);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.console_service_hint"),
				width / 2, 51, 0xAAAAAA);
		if (routes.size() > routeButtons.size()) {
			graphics.drawCenteredString(font, (scroll + 1) + "-" + Math.min(scroll + routeButtons.size(), routes.size())
					+ " / " + routes.size(), width / 2, height - 39, 0xAAAAAA);
		}
		refreshButtons();
		super.render(graphics, mouseX, mouseY, delta);
		for (int slot = 0; slot < routeButtons.size(); slot++) {
			if (scroll + slot >= routes.size()) break;
			final Button button = routeButtons.get(slot);
			graphics.fill(button.getX() + 3, button.getY() + 3, button.getX() + 7, button.getY() + 17,
					0xFF000000 | routes.get(scroll + slot).color);
		}
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
