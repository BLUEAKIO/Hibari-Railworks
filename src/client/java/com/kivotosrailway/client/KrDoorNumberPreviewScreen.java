package com.kivotosrailway.client;

import com.kivotosrailway.KrDoorNumbering;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Preview the full ordered segment before writing any numbers to the world. */
public final class KrDoorNumberPreviewScreen extends Screen {
	private final List<Entry> entries;
	private EditBox firstNumber;
	private Button saveButton;
	private int scroll;
	private boolean saving;
	private boolean saved;
	private Component status = Component.empty();

	public KrDoorNumberPreviewScreen(List<Entry> entries) {
		super(Component.translatable("gui.hibarirail.door_number_preview"));
		this.entries = entries;
	}

	@Override
	protected void init() {
		final String value = firstNumber == null ? entries.get(0).existing().isBlank() ? "01" : entries.get(0).existing()
				: firstNumber.getValue();
		firstNumber = new EditBox(font, width / 2 - 70, 49, 140, 20,
				Component.translatable("gui.hibarirail.door_number_start"));
		firstNumber.setMaxLength(24);
		firstNumber.setValue(value);
		addRenderableWidget(firstNumber);
		setInitialFocus(firstNumber);
		saveButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.door_number_save"),
				button -> {
					if (KrDoorNumberClient.apply(firstNumber.getValue())) {
						saving = true;
						status = Component.translatable("gui.hibarirail.door_number_saving");
					} else status = Component.translatable("gui.hibarirail.door_number_failed");
				}).bounds(width / 2 - 75, height - 53, 150, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(width / 2 - 75, height - 29, 150, 20).build());
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		final int visible = Math.max(1, (height - 154) / 18);
		scroll = Math.max(0, Math.min(Math.max(0, entries.size() - visible), scroll - (int) Math.signum(amount)));
		return true;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		final List<String> labels = KrDoorNumbering.labels(firstNumber.getValue().trim(), entries.size());
		saveButton.active = !labels.isEmpty() && !saving && !saved;
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 17, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.door_number_start"),
				width / 2, 35, 0xAAAAAA);
		final int left = Math.max(8, width / 2 - 150);
		final int available = width - left - 8;
		final int visible = Math.max(1, (height - 154) / 18);
		for (int i = scroll; i < Math.min(entries.size(), scroll + visible); i++) {
			final Entry entry = entries.get(i);
			final BlockPos pos = entry.anchor();
			final String next = labels.isEmpty() ? "?" : labels.get(i);
			final String previous = entry.existing().isBlank() ? "" : "  (" + entry.existing() + ")";
			final String text = (i + 1) + ".  " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
					+ "  →  " + next + previous;
			graphics.drawString(font, font.plainSubstrByWidth(text, available), left, 82 + (i - scroll) * 18, 0xFFFFFF);
		}
		final Component hint = labels.isEmpty()
				? Component.translatable("gui.hibarirail.door_number_invalid") : status;
		graphics.drawCenteredString(font, hint, width / 2, height - 68, labels.isEmpty() ? 0xFFAA55 : 0xAAAAAA);
		super.render(graphics, mouseX, mouseY, delta);
	}

	public void onResult(boolean success, int count) {
		saving = false;
		saved = success;
		status = Component.translatable(success ? "gui.hibarirail.door_number_saved"
				: "gui.hibarirail.door_number_failed", count);
	}

	public record Entry(BlockPos anchor, String existing) {
	}
}
