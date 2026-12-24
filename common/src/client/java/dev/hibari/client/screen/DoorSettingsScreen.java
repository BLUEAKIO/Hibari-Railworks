package dev.hibari.client.screen;

import dev.hibari.door.settings.DoorSettings;
import dev.hibari.door.settings.DoorSettingsService.Edit;
import dev.hibari.door.settings.DoorSettingsService.Open;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

public final class DoorSettingsScreen extends Screen {
	private static final String PREFIX = "gui.hibarirail.door_settings.";
	private final Open open;
	private final Consumer<Edit> send;
	private DoorSettings draft;
	private int page;
	private int top;
	private int footer;

	private DoorSettingsScreen(Open open, Consumer<Edit> send) {
		super(Component.translatable(PREFIX + "title"));
		this.open = open;
		this.send = send;
		draft = open.settings();
	}

	public static void show(Open open, Consumer<Edit> send) {
		Minecraft client = Minecraft.getInstance();
		if (client.level != null && client.level.dimension().location().equals(open.dimension())) {
			client.setScreen(new DoorSettingsScreen(open, send));
		}
	}

	private record Option(Component label, boolean active, UnaryOperator<DoorSettings> next) { }

	private List<Option> options() {
		List<Option> options = new ArrayList<>();
		Component mode = switch (draft.warning()) {
			case DEFAULT -> Component.translatable(PREFIX + "default", Component.translatable(open.byDefault() ? "options.on" : "options.off"));
			case ON -> Component.translatable("options.on");
			case OFF -> Component.translatable("options.off");
		};
		options.add(new Option(Component.translatable(PREFIX + "warning", mode), true, value ->
				value.withWarning(switch (value.warning()) {
					case DEFAULT -> open.byDefault() ? DoorSettings.Warning.OFF : DoorSettings.Warning.ON;
					case OFF -> open.byDefault() ? DoorSettings.Warning.ON : DoorSettings.Warning.DEFAULT;
					case ON -> open.byDefault() ? DoorSettings.Warning.DEFAULT : DoorSettings.Warning.OFF;
				})));
		Component rate = Component.translatable(PREFIX + switch (draft.rate()) {
			case DEFAULT -> "normal";
			case SLOW -> "slow";
			case FAST -> "fast";
		});
		options.add(new Option(Component.translatable(PREFIX + "rate", rate), draft.enabled(open.byDefault()), value ->
				value.withRate(switch (value.rate()) {
					case DEFAULT -> DoorSettings.Rate.FAST;
					case FAST -> DoorSettings.Rate.SLOW;
					case SLOW -> DoorSettings.Rate.DEFAULT;
				})));
		Component ignore = Component.translatable(draft.ignoreRedstone() ? "options.on" : "options.off");
		options.add(new Option(Component.translatable(PREFIX + "ignore_redstone", ignore), true,
				value -> value.withIgnoreRedstone(!value.ignoreRedstone())));
		return options;
	}

	@Override protected void init() {
		clearWidgets();
		int span = Math.min(300, width - 20);
		int left = (width - span) / 2;
		int half = (span - 4) / 2;
		List<Option> options = options();
		int rows = Math.max(1, (height - 142) / 24);
		int pages = (options.size() + rows - 1) / rows;
		page = Math.min(page, pages - 1);
		int visible = Math.min(rows, options.size() - page * rows);
		top = (height - 110 - visible * 24 - (pages > 1 ? 24 : 0)) / 2;
		for (int index = 0; index < visible; index++) {
			Option option = options.get(page * rows + index);
			button(left, top + 34 + index * 24, span, option.label, () -> change(option.next.apply(draft))).active = option.active;
		}
		footer = top + 34 + visible * 24;
		if (pages > 1) {
			button(left, footer, half, Component.literal("<"), () -> { page--; init(); }).active = page > 0;
			button(left + half + 4, footer, half, Component.literal(">"), () -> { page++; init(); }).active = page + 1 < pages;
			footer += 24;
		}
		button(left, footer + 18, span, Component.translatable(PREFIX + "reset"), () -> change(DoorSettings.DEFAULT)).active = !draft.equals(DoorSettings.DEFAULT);
		button(left, footer + 44, half, Component.translatable("gui.cancel"), this::onClose);
		button(left + half + 4, footer + 44, half, Component.translatable(PREFIX + "save"), () -> {
			send.accept(new Edit(open.token(), draft));
			onClose();
		}).active = open.mixed() || !draft.equals(open.settings());
	}

	private Button button(int left, int row, int span, Component label, Runnable action) {
		return addRenderableWidget(Button.builder(label, button -> action.run()).bounds(left, row, span, 20).build());
	}

	private void change(DoorSettings value) {
		draft = value;
		init();
	}

	@Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, top, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable(PREFIX + "scope", open.count(), open.pos().toShortString()), width / 2, top + 16, 0xB6C8D9);
		graphics.drawCenteredString(font, Component.translatable(PREFIX + (open.mixed() ? "mixed" : "hint")), width / 2, footer + 3, 0xBBBBBB);
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override public boolean isPauseScreen() { return false; }
}
