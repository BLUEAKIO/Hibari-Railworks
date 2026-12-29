package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;

import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
//? if <1.20 {
/*
import com.mojang.blaze3d.vertex.PoseStack;
*/
//? } else {
import net.minecraft.client.gui.GuiGraphics;
//? }
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Station number editor launched from YMTR's station details. */
public final class StationNumberScreen extends Screen {
	private static final int ROW_HEIGHT = 38;
	private final Screen parent;
	private final Station station;
	private final List<Row> rows = new ArrayList<>();
	private int scroll;
	private int revision;

	public StationNumberScreen(Screen parent, Station station) {
		//? if <1.19 {
		/*
		super(new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_numbers"));
		*/
		//? } else {
		super(Component.translatable("gui.hibarirail.station_numbers"));
		//? }
		this.parent = parent;
		this.station = station;
		final Map<Integer, Route> lines = new LinkedHashMap<>();
		ClientData.ROUTES.stream().filter(route -> !route.isHidden)
				.sorted(Comparator.comparingLong(route -> route.id)).forEach(route -> {
				if (route.platformIds.stream().anyMatch(platform -> {
					final Station connected = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
					return connected != null && connected.id == station.id;
				})) lines.putIfAbsent(route.color, route);
				});
		lines.forEach((color, route) -> rows.add(new Row(color, route.name)));
	}

	@Override
	protected void init() {
		final int left = Math.max(16, width / 2 - 150);
		final int fieldX = Math.min(width - 112, left + 192);
		for (final Row row : rows) {
			final String currentValue = row.field == null ? StationCodeClient.stationNumber(station.id, row.color) : row.field.getValue();
			if (row.field == null) row.initialValue = currentValue;
			//? if <1.19 {
			/*
			row.field = new EditBox(font, fieldX, 0, 100, 20, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_number"));
			*/
			//? } else {
			row.field = new EditBox(font, fieldX, 0, 100, 20, Component.translatable("gui.hibarirail.station_number"));
			//? }
			StationCodePreview.configure(row.field, "gui.hibarirail.station_number_example");
			row.field.setValue(currentValue);
			row.field.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
			addRenderableWidget(row.field);
		}
		//? if <1.19 {
		/*
		addRenderableWidget(new Button(width / 2 - 75, height - 28, 150, 20, new net.minecraft.network.chat.TranslatableComponent("gui.done"), button -> onClose()));
		*/
		//? } else {
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(width / 2 - 75, height - 28, 150, 20).build());
		//? }
		layout();
		revision = StationCodeClient.revision();
	}

	private void layout() {
		final int visible = Math.max(1, (height - 92) / ROW_HEIGHT);
		scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - visible)));
		for (int i = 0; i < rows.size(); i++) {
			final EditBox field = rows.get(i).field;
			//? if <1.19 {
			/*
			field.y = 54 + (i - scroll) * ROW_HEIGHT;
			*/
			//? } else {
			field.setY(54 + (i - scroll) * ROW_HEIGHT);
			//? }
			field.visible = i >= scroll && i < scroll + visible;
			//? if <1.19 {
			/*
			if (!field.visible) field.setFocus(false);
			*/
			//? } else {
			if (!field.visible) field.setFocused(false);
			//? }
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		scroll -= (int) Math.signum(amount);
		layout();
		return true;
	}

	@Override
	//? if <1.20 {
	/*
	public void render(PoseStack graphics, int mouseX, int mouseY, float delta) {
	*/
	//? } else {
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
	//? }
		if (StationCodeClient.isReady() && revision != StationCodeClient.revision()) {
			for (final Row row : rows) {
				if (row.field.getValue().equals(row.initialValue)) {
					row.field.setValue(StationCodeClient.stationNumber(station.id, row.color));
				}
				row.initialValue = StationCodeClient.stationNumber(station.id, row.color);
			}
			revision = StationCodeClient.revision();
		}
		for (final Row row : rows) row.field.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
		renderBackground(graphics);
		//? if <1.19 {
		/*
		drawCenteredString(graphics, font, title, width / 2, 20, 0xFFFFFF);
		drawString(graphics, font, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_number"),
		*/
		//? } else if 1.19.4 {
		/*
		net.minecraft.client.gui.GuiComponent.drawCenteredString(graphics, font, title, width / 2, 20, 0xFFFFFF);
		net.minecraft.client.gui.GuiComponent.drawString(graphics, font, Component.translatable("gui.hibarirail.station_number"),
		*/
		//? } else {
		graphics.drawCenteredString(font, title, width / 2, 20, 0xFFFFFF);
		graphics.drawString(font, Component.translatable("gui.hibarirail.station_number"),
		//? }
				Math.min(width - 112, Math.max(16, width / 2 - 150) + 192), 40, 0xAAAAAA);
		//? if <1.19 {
		/*
		if (rows.isEmpty()) drawCenteredString(graphics, font, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.no_lines"), width / 2, height / 2, 0xAAAAAA);
		*/
		//? } else if 1.19.4 {
		/*
		if (rows.isEmpty()) net.minecraft.client.gui.GuiComponent.drawCenteredString(graphics, font, Component.translatable("gui.hibarirail.no_lines"), width / 2, height / 2, 0xAAAAAA);
		*/
		//? } else {
		if (rows.isEmpty()) graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.no_lines"), width / 2, height / 2, 0xAAAAAA);
		//? }
		final int left = Math.max(16, width / 2 - 150);
		for (final Row row : rows) {
			if (!row.field.visible) continue;
			//? if <1.19 {
			/*
			final int y = row.field.y;
			fill(graphics, left, y, left + 4, y + 20, 0xFF000000 | row.color);
			*/
			//? } else if 1.19.4 {
			/*
			final int y = row.field.getY();
			net.minecraft.client.gui.GuiComponent.fill(graphics, left, y, left + 4, y + 20, 0xFF000000 | row.color);
			*/
			//? } else {
			final int y = row.field.getY();
			graphics.fill(left, y, left + 4, y + 20, 0xFF000000 | row.color);
			//? }
			final String code = StationCodeClient.lineCode(row.color);
			final String name = row.name.split("\\|", 2)[0];
			final String label = code.isBlank() ? name : code + "  " + name;
			StationCodePreview.draw(graphics, font, row.field, left + 10, label, code, mouseX, mouseY);
		}
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		for (final Row row : rows) {
			final String value = row.field.getValue().trim();
			if (StationCodeClient.isReady() && ClientData.hasPermission() && !value.equals(row.initialValue.trim())) {
				StationCodeClient.update(true, station.id, row.color, value);
			}
		}
		minecraft.setScreen(parent);
	}

	private static final class Row {
		private final int color;
		private final String name;
		private EditBox field;
		private String initialValue = "";

		private Row(int color, String name) {
			this.color = color;
			this.name = name;
		}
	}
}
