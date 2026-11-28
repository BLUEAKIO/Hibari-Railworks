package com.kivotosrailway.client;

import com.kivotosrailway.KrDoorNumbering;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Configures automatic outside labels without changing inside numbering. */
final class KrDoorOutsideAutoScreen extends Screen {
	private final KrDoorNumberPreviewScreen parent;
	private final int count;
	private EditBox carField;
	private EditBox doorField;
	private EditBox doorsPerCarField;
	private Button doorOrderButton;
	private Button selectionOrderButton;
	private Button applyButton;
	private boolean doorAscending = true;
	private boolean reverseSelection;

	KrDoorOutsideAutoScreen(KrDoorNumberPreviewScreen parent, int count) {
		super(Component.translatable("gui.hibarirail.door_number_outside_auto"));
		this.parent = parent;
		this.count = count;
	}

	@Override
	protected void init() {
		final int fieldWidth = Math.min(90, (width - 40) / 3);
		final int left = (width - 3 * fieldWidth - 20) / 2;
		carField = numberField(left, fieldWidth, "1", 3,
				"gui.hibarirail.door_number_car");
		doorField = numberField(left + fieldWidth + 10, fieldWidth, "1", 2,
				"gui.hibarirail.door_number_door");
		doorsPerCarField = numberField(left + 2 * (fieldWidth + 10), fieldWidth, "4", 2,
				"gui.hibarirail.door_number_doors_per_car");
		setInitialFocus(carField);
		final int buttonWidth = Math.min(145, (width - 24) / 2);
		doorOrderButton = addRenderableWidget(Button.builder(doorOrderLabel(), button -> {
			doorAscending = !doorAscending;
			button.setMessage(doorOrderLabel());
		}).bounds(width / 2 - buttonWidth - 4, 72, buttonWidth, 20).build());
		selectionOrderButton = addRenderableWidget(Button.builder(selectionOrderLabel(), button -> {
			reverseSelection = !reverseSelection;
			button.setMessage(selectionOrderLabel());
		}).bounds(width / 2 + 4, 72, buttonWidth, 20).build());
		applyButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.door_number_outside_apply"),
				button -> {
					final List<String> labels = generated();
					if (labels.isEmpty()) return;
					parent.applyOutsideAuto(labels);
					minecraft.setScreen(parent);
				}).bounds(width / 2 - 75, height - 53, 150, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
				.bounds(width / 2 - 75, height - 29, 150, 20).build());
	}

	private EditBox numberField(int x, int fieldWidth, String initial, int maxLength, String label) {
		final EditBox field = new EditBox(font, x, 43, fieldWidth, 20, Component.translatable(label));
		field.setMaxLength(maxLength);
		field.setFilter(value -> value.chars().allMatch(Character::isDigit));
		field.setValue(initial);
		return addRenderableWidget(field);
	}

	private Component doorOrderLabel() {
		return Component.translatable(doorAscending
				? "gui.hibarirail.door_number_door_ascending"
				: "gui.hibarirail.door_number_door_descending");
	}

	private Component selectionOrderLabel() {
		return Component.translatable(reverseSelection
				? "gui.hibarirail.door_number_outside_reverse"
				: "gui.hibarirail.door_number_outside_forward");
	}

	private List<String> generated() {
		try {
			return KrDoorNumbering.outsideLabels(Integer.parseInt(carField.getValue()),
					Integer.parseInt(doorField.getValue()), Integer.parseInt(doorsPerCarField.getValue()),
					doorAscending, reverseSelection, count);
		} catch (NumberFormatException ignored) {
			return List.of();
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		final int fieldWidth = carField.getWidth();
		for (final var field : new EditBox[]{carField, doorField, doorsPerCarField}) {
			graphics.drawCenteredString(font, field.getMessage(), field.getX() + fieldWidth / 2, 29, 0xAAAAAA);
		}
		final List<String> labels = generated();
		applyButton.active = !labels.isEmpty();
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.door_number_outside_count", count),
				width / 2, 105, 0xAAAAAA);
		if (labels.isEmpty()) {
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.door_number_outside_invalid"),
					width / 2, 135, 0xFFAA55);
		} else {
			for (int i = 0; i < Math.min(count, 3); i++) {
				graphics.drawCenteredString(font, (i + 1) + ". " + labels.get(i), width / 2, 123 + 13 * i, 0xFFFFFF);
			}
			if (count > 3) graphics.drawCenteredString(font, "…  " + count + ". " + labels.get(count - 1),
					width / 2, 163, 0xAAAAAA);
		}
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
