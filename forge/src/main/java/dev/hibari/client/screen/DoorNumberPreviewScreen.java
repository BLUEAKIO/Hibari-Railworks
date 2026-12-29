package dev.hibari.client.screen;

import dev.hibari.client.network.DoorNumberClient;

import dev.hibari.door.number.DoorNumbering;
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Preview generated codes and edit either side of each validated door group. */
public final class DoorNumberPreviewScreen extends Screen {
	private static final int LIST_TOP = 148;
	private final List<Entry> entries;
	private final boolean guangzhou;
	private final Map<Integer, String> insideEdits = new HashMap<>();
	private final Map<Integer, String> outsideEdits = new HashMap<>();
	private EditBox firstNumber;
	private EditBox insideField;
	private EditBox outsideField;
	private Button saveButton;
	private Button directionButton;
	private Button outsideAutoButton;
	private int selected;
	private int scroll;
	private boolean reverse;
	private boolean updatingFields;
	private boolean saving;
	private int saveTicks;
	private boolean saved;
	//? if <1.19 {
	/*
	private Component status = net.minecraft.network.chat.TextComponent.EMPTY;
	*/
	//? } else {
	private Component status = Component.empty();
	//? }

	public DoorNumberPreviewScreen(List<Entry> entries, boolean guangzhou) {
		//? if <1.19 {
		/*
		super(new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_preview"));
		*/
		//? } else {
		super(Component.translatable("gui.hibarirail.door_number_preview"));
		//? }
		this.entries = entries;
		this.guangzhou = guangzhou;
	}

	@Override
	protected void init() {
		final String existing = entries.get(0).existingInside();
		final String start = firstNumber == null
				? DoorNumbering.labels(existing, entries.size()).isEmpty() ? "01" : existing
				: firstNumber.getValue();
		firstNumber = new EditBox(font, width / 2 - 70, 43, 140, 20,
				//? if <1.19 {
				/*
				new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_start"));
				*/
				//? } else {
				Component.translatable("gui.hibarirail.door_number_start"));
				//? }
		firstNumber.setMaxLength(24);
		firstNumber.setValue(start);
		firstNumber.setResponder(ignored -> {
			if (!insideEdits.containsKey(selected)) refreshSelectedFields();
		});
		addRenderableWidget(firstNumber);
		setInitialFocus(firstNumber);
		//? if <1.19 {
		/*
		directionButton = addRenderableWidget(new Button(8, 67, Math.min(168, width - 100), 20, directionLabel(), button -> {
		*/
		//? } else {
		directionButton = addRenderableWidget(Button.builder(directionLabel(), button -> {
		//? }
			reverse = !reverse;
			button.setMessage(directionLabel());
			refreshSelectedFields();
		//? if <1.19 {
		/*
		}));
		*/
		//? } else {
		}).bounds(8, 67, Math.min(168, width - 100), 20).build());
		//? }

		final int fieldWidth = Math.min(140, (width - 24) / 2);
		insideField = new EditBox(font, width / 2 - fieldWidth - 4, 120, fieldWidth, 20,
				//? if <1.19 {
				/*
				new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_inside"));
				*/
				//? } else {
				Component.translatable("gui.hibarirail.door_number_inside"));
				//? }
		insideField.setMaxLength(24);
		insideField.setResponder(value -> {
			if (!updatingFields) insideEdits.put(selected, value);
		});
		addRenderableWidget(insideField);
		outsideField = new EditBox(font, width / 2 + 4, 120, fieldWidth, 20,
				//? if <1.19 {
				/*
				new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_outside"));
				*/
				//? } else {
				Component.translatable("gui.hibarirail.door_number_outside"));
				//? }
		outsideField.setMaxLength(24);
		outsideField.setResponder(value -> {
			if (!updatingFields) outsideEdits.put(selected, value);
		});
		addRenderableWidget(outsideField);
		refreshSelectedFields();

		//? if <1.19 {
		/*
		addRenderableWidget(new Button(width - 82, 67, 74, 20, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_auto"),
		*/
		//? } else {
		addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.door_number_auto"),
		//? }
				button -> {
					insideEdits.remove(selected);
					refreshSelectedFields();
		//? if <1.19 {
		/*
		}));
		outsideAutoButton = addRenderableWidget(new Button(width - 116, 88, 108, 20, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_outside_auto"),
				button -> minecraft.setScreen(new DoorOutsideAutoScreen(this, entries.size()))));
		saveButton = addRenderableWidget(new Button(width / 2 - 75, height - 53, 150, 20, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_save"),
				button -> save()));
		addRenderableWidget(new Button(width / 2 - 75, height - 29, 150, 20, new net.minecraft.network.chat.TranslatableComponent("gui.done"), button -> onClose()));
		*/
		//? } else {
		}).bounds(width - 82, 67, 74, 20).build());
		outsideAutoButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.door_number_outside_auto"),
				button -> minecraft.setScreen(new DoorOutsideAutoScreen(this, entries.size())))
				.bounds(width - 116, 88, 108, 20).build());
		saveButton = addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.door_number_save"),
				button -> save()).bounds(width / 2 - 75, height - 53, 150, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
				.bounds(width / 2 - 75, height - 29, 150, 20).build());
		//? }
	}

	private Component directionLabel() {
		//? if <1.19 {
		/*
		return new net.minecraft.network.chat.TranslatableComponent(reverse
		*/
		//? } else {
		return Component.translatable(reverse
		//? }
				? "gui.hibarirail.door_number_reverse"
				: "gui.hibarirail.door_number_forward");
	}

	private List<String> generatedLabels() {
		return DoorNumbering.labels(firstNumber.getValue().trim(), entries.size(), reverse);
	}

	private void refreshSelectedFields() {
		if (insideField == null || outsideField == null) return;
		updatingFields = true;
		final List<String> generated = generatedLabels();
		insideField.setValue(insideEdits.getOrDefault(selected, generated.isEmpty() ? "" : generated.get(selected)));
		outsideField.setValue(outsideEdits.getOrDefault(selected, entries.get(selected).existingOutside()));
		updatingFields = false;
	}

	private String insideAt(int index, List<String> generated) {
		return insideEdits.getOrDefault(index, generated.isEmpty() ? "" : generated.get(index)).trim();
	}

	private String outsideAt(int index) {
		return outsideEdits.getOrDefault(index, entries.get(index).existingOutside()).trim();
	}

	void applyOutsideAuto(List<String> labels) {
		if (labels.size() != entries.size()) return;
		for (int i = 0; i < labels.size(); i++) outsideEdits.put(i, labels.get(i));
		refreshSelectedFields();
	}

	private void save() {
		final List<String> generated = generatedLabels();
		if (generated.isEmpty()) return;
		final List<String> inside = new ArrayList<>(entries.size());
		final List<String> outside = new ArrayList<>(entries.size());
		for (int i = 0; i < entries.size(); i++) {
			inside.add(insideAt(i, generated));
			outside.add(outsideAt(i));
		}
		if (DoorNumberClient.apply(firstNumber.getValue(), inside, outside)) {
			saving = true;
			saveTicks = 200;
		//? if <1.19 {
		/*
			status = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_saving");
		} else status = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_failed");
		*/
		//? } else {
			status = Component.translatable("gui.hibarirail.door_number_saving");
		} else status = Component.translatable("gui.hibarirail.door_number_failed");
		//? }
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && mouseX >= 8 && mouseX < width - 8 && mouseY >= LIST_TOP
				&& mouseY < Math.min(height - 80, LIST_TOP + visibleRows() * 18)) {
			final int index = scroll + ((int) mouseY - LIST_TOP) / 18;
			if (index < entries.size()) {
				selected = index;
				refreshSelectedFields();
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	//? if >=1.20.4 {
	/*
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double amount) {
	*/
	//? } else {
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
	//? }
		scroll = Math.max(0, Math.min(Math.max(0, entries.size() - visibleRows()),
				scroll - (int) Math.signum(amount)));
		return true;
	}

	private int visibleRows() {
		return Math.max(1, (height - 80 - LIST_TOP) / 18);
	}

	@Override
	//? if <1.20 {
	/*
	public void render(PoseStack graphics, int mouseX, int mouseY, float delta) {
	*/
	//? } else {
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
	//? }
		final List<String> generated = generatedLabels();
		boolean valid = !generated.isEmpty();
		for (int i = 0; i < entries.size(); i++) {
			valid &= DoorNumbering.validLabel(insideAt(i, generated), false)
					&& DoorNumbering.validLabel(outsideAt(i), true);
		}
		saveButton.active = valid && !saving && !saved;
		directionButton.active = !saving && !saved;
		outsideAutoButton.active = !saving && !saved;
		firstNumber.setEditable(!saving && !saved);
		insideField.setEditable(!saving && !saved);
		outsideField.setEditable(!saving && !saved);
		//? if <1.19 {
		/*
		renderBackground(graphics);
		drawCenteredString(graphics, font, title, width / 2, 12, 0xFFFFFF);
		drawCenteredString(graphics, font, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_start"),
		*/
		//? } else if 1.19.4 {
		/*
		renderBackground(graphics);
		net.minecraft.client.gui.GuiComponent.drawCenteredString(graphics, font, title, width / 2, 12, 0xFFFFFF);
		net.minecraft.client.gui.GuiComponent.drawCenteredString(graphics, font, Component.translatable("gui.hibarirail.door_number_start"),
		*/
		//? } else if >=1.20.4 {
		/*
		renderBackground(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.door_number_start"),
		*/
		//? } else {
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.door_number_start"),
		//? }
				width / 2, 29, 0xAAAAAA);
		final BlockPos pos = entries.get(selected).anchor();
		//? if <1.19 {
		/*
		drawString(graphics, font, font.plainSubstrByWidth((selected + 1) + ". " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), width - 126),
		*/
		//? } else if 1.19.4 {
		/*
		net.minecraft.client.gui.GuiComponent.drawString(graphics, font, font.plainSubstrByWidth((selected + 1) + ". " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), width - 126),
		*/
		//? } else {
		graphics.drawString(font, font.plainSubstrByWidth((selected + 1) + ". " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), width - 126),
		//? }
				8, 91, 0xFFFFFF);
		//? if <1.19 {
		/*
		drawCenteredString(graphics, font, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_inside"),
				insideField.x + insideField.getWidth() / 2, 106, 0xAAAAAA);
		drawCenteredString(graphics, font, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_outside"),
				outsideField.x + outsideField.getWidth() / 2, 106, 0xAAAAAA);
		*/
		//? } else if 1.19.4 {
		/*
		net.minecraft.client.gui.GuiComponent.drawCenteredString(graphics, font, Component.translatable("gui.hibarirail.door_number_inside"),
				insideField.getX() + insideField.getWidth() / 2, 106, 0xAAAAAA);
		net.minecraft.client.gui.GuiComponent.drawCenteredString(graphics, font, Component.translatable("gui.hibarirail.door_number_outside"),
				outsideField.getX() + outsideField.getWidth() / 2, 106, 0xAAAAAA);
		*/
		//? } else {
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.door_number_inside"),
				insideField.getX() + insideField.getWidth() / 2, 106, 0xAAAAAA);
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.door_number_outside"),
				outsideField.getX() + outsideField.getWidth() / 2, 106, 0xAAAAAA);
		//? }
		final int available = width - 16;
		for (int i = scroll; i < Math.min(entries.size(), scroll + visibleRows()); i++) {
			final String raw = insideAt(i, generated);
			final String display = guangzhou ? DoorNumbering.guangzhouDisplayNumber(raw) : raw;
			final String outside = outsideAt(i);
			//? if <1.19 {
			/*
			final String row = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_row", i + 1,
			*/
			//? } else {
			final String row = Component.translatable("gui.hibarirail.door_number_row", i + 1,
			//? }
					raw.isEmpty() ? "?" : raw, display.isEmpty() ? "?" : display,
					outside.isEmpty() ? "—" : outside).getString();
			//? if <1.19 {
			/*
			drawString(graphics, font, font.plainSubstrByWidth(row, available), 8,
			*/
			//? } else if 1.19.4 {
			/*
			net.minecraft.client.gui.GuiComponent.drawString(graphics, font, font.plainSubstrByWidth(row, available), 8,
			*/
			//? } else {
			graphics.drawString(font, font.plainSubstrByWidth(row, available), 8,
			//? }
					LIST_TOP + (i - scroll) * 18, selected == i ? 0xFFFF55 : 0xFFFFFF);
		}
		//? if <1.19 {
		/*
		final Component hint = valid ? status : new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.door_number_invalid");
		drawCenteredString(graphics, font, hint, width / 2, height - 68, valid ? 0xAAAAAA : 0xFFAA55);
		*/
		//? } else if 1.19.4 {
		/*
		final Component hint = valid ? status : Component.translatable("gui.hibarirail.door_number_invalid");
		net.minecraft.client.gui.GuiComponent.drawCenteredString(graphics, font, hint, width / 2, height - 68, valid ? 0xAAAAAA : 0xFFAA55);
		*/
		//? } else {
		final Component hint = valid ? status : Component.translatable("gui.hibarirail.door_number_invalid");
		graphics.drawCenteredString(font, hint, width / 2, height - 68, valid ? 0xAAAAAA : 0xFFAA55);
		//? }
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void tick() {
		super.tick();
		if (saving && --saveTicks <= 0) onResult(false, 0);
	}

	public void onResult(boolean success, int count) {
		saving = false;
		saved = success;
		//? if <1.19 {
		/*
		status = new net.minecraft.network.chat.TranslatableComponent(success ? "gui.hibarirail.door_number_saved"
		*/
		//? } else {
		status = Component.translatable(success ? "gui.hibarirail.door_number_saved"
		//? }
				: "gui.hibarirail.door_number_failed", count);
	}

	public record Entry(BlockPos anchor, String existingInside, String existingOutside) { }
}
