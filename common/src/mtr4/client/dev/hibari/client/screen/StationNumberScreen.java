package dev.hibari.client.screen;

import dev.hibari.client.network.StationCodeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.mtr.core.data.Station;
import org.mtr.mod.client.MinecraftClientData;

import java.util.ArrayList;
import java.util.List;

/** Edits the station number of one MTR 4 station for each serving line color. */
public final class StationNumberScreen extends Screen {
	private static final int ROW_HEIGHT = 26;
	private static final int ROW_TOP = 66;
	private final Screen parent;
	private final long stationId;
	private final List<Row> rows = new ArrayList<>();
	private int revision;
	private int scroll;

	public StationNumberScreen(Screen parent, Station station) {
		super(Component.translatable("gui.hibarirail.station_numbers"));
		this.parent = parent;
		this.stationId = station.getId();
		TransitStationData.stationLines(station).forEach((color, name) -> rows.add(new Row(color, name)));
	}

	private static boolean canEdit() {
		return StationCodeClient.isReady() && MinecraftClientData.hasPermission();
	}

	private int span() { return Math.min(320, Math.max(200, width - 20)); }

	private int left() { return (width - span()) / 2; }

	private int fieldWidth() { return Math.min(90, Math.max(56, span() / 4)); }

	private int fieldX() { return left() + span() - fieldWidth(); }

	private int visibleRows() { return Math.max(1, (height - ROW_TOP - 66) / ROW_HEIGHT); }

	@Override
	protected void init() {
		clearWidgets();
		for (final Row row : rows) {
			final String current = row.field == null ? StationCodeClient.stationNumber(stationId, row.color) : row.field.getValue();
			if (row.field == null) row.initialValue = current;
			row.field = new EditBox(font, fieldX(), 0, fieldWidth(), 20,
					Component.translatable("gui.hibarirail.station_number"));
			StationCodePreview.configure(row.field, "gui.hibarirail.station_number_example");
			row.field.setValue(current);
			row.field.setEditable(canEdit());
			addRenderableWidget(row.field);
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(width / 2 - 75, height - 28, 150, 20).build());
		revision = StationCodeClient.revision();
		layout();
	}

	private void layout() {
		final int visible = visibleRows();
		scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - visible)));
		for (int index = 0; index < rows.size(); index++) {
			final EditBox field = rows.get(index).field;
			field.setY(ROW_TOP + (index - scroll) * ROW_HEIGHT);
			field.visible = index >= scroll && index < scroll + visible;
			if (!field.visible) field.setFocused(false);
		}
	}

	@Override
	//? if >=1.20.4 {
	/*
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double amount) {
	*/
	//? } else {
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
	//? }
		if (rows.size() > visibleRows() && mouseX >= left() && mouseX < left() + span()
				&& mouseY >= ROW_TOP && mouseY < height - 60) {
			scroll -= (int) Math.signum(amount);
			layout();
			return true;
		}
		//? if >=1.20.4 {
		/*
		return super.mouseScrolled(mouseX, mouseY, horizontal, amount);
		*/
		//? } else {
		return super.mouseScrolled(mouseX, mouseY, amount);
		//? }
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (StationCodeClient.isReady() && revision != StationCodeClient.revision()) {
			for (final Row row : rows) {
				final String latest = StationCodeClient.stationNumber(stationId, row.color);
				if (row.field.getValue().equals(row.initialValue)) row.field.setValue(latest);
				row.initialValue = latest;
			}
			revision = StationCodeClient.revision();
		}
		final boolean editable = canEdit();
		for (final Row row : rows) row.field.setEditable(editable);
		//? if >=1.20.4 {
		/*
		renderBackground(graphics, mouseX, mouseY, delta);
		*/
		//? } else {
		renderBackground(graphics);
		//? }
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		graphics.drawString(font, Component.translatable("gui.hibarirail.station_number"), left(), 54, 0xAAAAAA);
		if (rows.isEmpty()) {
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.no_lines"),
					width / 2, height / 2, 0xAAAAAA);
		}
		for (final Row row : rows) {
			if (!row.field.visible) continue;
			final int y = row.field.getY();
			graphics.fill(left(), y, left() + 4, y + 20, 0xFF000000 | row.color);
			final String code = StationCodeClient.lineCode(row.color);
			final String name = row.name.split("\\|", 2)[0];
			final String label = code.isBlank() ? name : code + "  " + name;
			StationCodePreview.draw(graphics, font, row.field, left() + 10, label, code, mouseX, mouseY);
		}
		final int visible = visibleRows();
		if (rows.size() > visible && height - ROW_TOP >= 64) {
			graphics.drawCenteredString(font, (scroll + 1) + "-" + Math.min(scroll + visible, rows.size())
					+ " / " + rows.size(), width / 2, height - 44, 0xAAAAAA);
		}
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		if (canEdit()) {
			for (final Row row : rows) {
				final String value = row.field.getValue().trim();
				if (!value.equals(row.initialValue.trim())) {
					StationCodeClient.update(true, stationId, row.color, value);
				}
			}
		}
		Minecraft.getInstance().setScreen(parent);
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
