package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodeNetworking;
import mtr.client.ClientData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Shared world settings, reachable from Mod Menu and the KR console. */
public final class KrSettingsScreen extends Screen {
	private final Screen parent;
	private final KrConsoleSaveStatus saveStatus = new KrConsoleSaveStatus();
	private Button sourceButton;
	private Button saveButton;
	private boolean initialSource;
	private boolean source;
	private int revision;
	private long initialSettingsRevision;
	private ResourceKey<Level> openedDimension;

	public KrSettingsScreen(Screen parent) {
		super(Component.translatable("gui.kivotosrailway.settings_title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		KrStationCodeClient.request();
		if (minecraft.level != null && openedDimension == null) openedDimension = minecraft.level.dimension();
		if (sourceButton == null) {
			initialSource = KrStationCodeClient.importMtrLineInfo();
			initialSettingsRevision = KrStationCodeClient.settingsRevision();
			source = initialSource;
		}
		final int panelWidth = Math.min(300, width - 32);
		sourceButton = addRenderableWidget(Button.builder(Component.empty(), ignored -> {
			source = !source;
			updateButton();
		}).bounds((width - panelWidth) / 2, height / 2 - 18, panelWidth, 20).build());
		saveButton = addRenderableWidget(Button.builder(Component.translatable("gui.kivotosrailway.console_save"),
				ignored -> save()).bounds(width / 2 - 105, height - 32, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
				.bounds(width / 2 + 5, height - 32, 100, 20).build());
		revision = KrStationCodeClient.revision();
		updateButton();
	}

	private void updateButton() {
		sourceButton.setMessage(Component.translatable("gui.kivotosrailway.settings_mtr_source",
				Component.translatable(source ? "options.on" : "options.off")));
	}

	private void save() {
		if (!KrStationCodeClient.isReady() || !ClientData.hasPermission() || saveStatus.pending()) return;
		if (source == initialSource) {
			saveStatus.notice("gui.kivotosrailway.console_no_changes");
			return;
		}
		saveStatus.begin(KrStationCodeClient.saveLineSource(initialSettingsRevision, initialSource, source));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (openedDimension != null && (minecraft.level == null
				|| !minecraft.level.dimension().equals(openedDimension))) {
			minecraft.setScreen(parent);
			return;
		}
		if (saveStatus.poll() == KrStationCodeNetworking.RESULT_OK) initialSource = source;
		if (KrStationCodeClient.isReady() && revision != KrStationCodeClient.revision()) {
			final boolean latest = KrStationCodeClient.importMtrLineInfo();
			if (source == initialSource) source = latest;
			initialSource = latest;
			initialSettingsRevision = KrStationCodeClient.settingsRevision();
			revision = KrStationCodeClient.revision();
			updateButton();
		}
		final boolean editable = minecraft.level != null && KrStationCodeClient.isReady()
				&& ClientData.hasPermission() && !saveStatus.pending();
		sourceButton.active = editable;
		saveButton.active = editable && source != initialSource;
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, height / 2 - 75, 0xFFFFFF);
		graphics.drawCenteredString(font, Component.translatable("gui.kivotosrailway.settings_scope"),
				width / 2, height / 2 - 55, 0xAAAAAA);
		graphics.drawCenteredString(font, Component.translatable("gui.kivotosrailway.settings_mtr_explain"),
				width / 2, height / 2 + 15, 0xAAAAAA);
		if (!editable) graphics.drawCenteredString(font, Component.translatable(minecraft.level == null
				? "gui.kivotosrailway.settings_enter_world" : saveStatus.pending()
				? "gui.kivotosrailway.console_saving" : ClientData.hasPermission()
				? "gui.kivotosrailway.console_waiting" : "gui.kivotosrailway.console_read_only"),
				width / 2, height / 2 + 38, 0xFFAAAAAA);
		if (!saveStatus.noticeKey().isBlank()) graphics.drawCenteredString(font,
				Component.translatable(saveStatus.noticeKey()), width / 2, height / 2 + 58, 0xFFFFFF);
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		if (saveStatus.pending()) return;
		minecraft.setScreen(parent);
	}
}
