package com.kivotosrailway.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;

import java.util.List;

/** Read-only diagnostics for the current dimension, opened from the KR console. */
public final class KrConsoleHealthScreen extends Screen {
	private static final int ROW_START = 67;
	private static final int ROW_HEIGHT = 22;
	private final Screen parent;
	private ResourceKey<Level> dimension;
	private KrConsoleHealthCheck.Report report;
	private int codeRevision = -1;
	private int displayRevision = -1;
	private int routeCount = -1;
	private int scroll;

	public KrConsoleHealthScreen(Screen parent) {
		super(Component.translatable("gui.hibarirail.health_title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		if (minecraft.level != null && dimension == null) dimension = minecraft.level.dimension();
		KrStationCodeClient.request();
		KrPsdDisplayClient.request();
		final int footerWidth = Math.min(300, width - 32);
		final int buttonWidth = (footerWidth - 8) / 2;
		final int left = (width - footerWidth) / 2;
		addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.health_refresh"), ignored -> {
			KrStationCodeClient.request();
			KrPsdDisplayClient.request();
			codeRevision = -1;
			displayRevision = -1;
		}).bounds(left, height - 28, buttonWidth, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
				.bounds(left + buttonWidth + 8, height - 28, buttonWidth, 20).build());
	}

	private int visibleRows() {
		return Math.max(1, (height - ROW_START - 38) / ROW_HEIGHT);
	}

	private void refreshIfNeeded() {
		if (!KrStationCodeClient.isReady() || !KrPsdDisplayClient.isReady()) {
			report = null;
			return;
		}
		if (report == null || codeRevision != KrStationCodeClient.revision()
				|| displayRevision != KrPsdDisplayClient.revision()
				|| routeCount != mtr.client.ClientData.ROUTES.size()) {
			report = KrConsoleHealthCheck.inspect();
			codeRevision = KrStationCodeClient.revision();
			displayRevision = KrPsdDisplayClient.revision();
			routeCount = mtr.client.ClientData.ROUTES.size();
			scroll = Math.min(scroll, Math.max(0, report.findings().size() - visibleRows()));
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (report != null && mouseY >= ROW_START && mouseY < height - 34) {
			scroll = Math.max(0, Math.min(scroll - (int) Math.signum(amount),
					Math.max(0, report.findings().size() - visibleRows())));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && report != null && mouseX >= 16 && mouseX < width - 16
				&& mouseY >= ROW_START && mouseY < ROW_START + visibleRows() * ROW_HEIGHT) {
			final int index = scroll + (int) (mouseY - ROW_START) / ROW_HEIGHT;
			if (index < report.findings().size()) {
				minecraft.setScreen(new Detail(this, report.findings().get(index)));
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (dimension != null && (minecraft.level == null || !dimension.equals(minecraft.level.dimension()))) {
			minecraft.setScreen(parent);
			return;
		}
		refreshIfNeeded();
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 11, 0xFFFFFF);
		if (report == null) {
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.health_waiting"),
					width / 2, 36, 0xAAAAAA);
		} else {
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.health_summary",
					report.routes(), report.platformConfigs(), report.groupConfigs(), report.findings().size()),
					width / 2, 29, 0xFFFFFF);
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.health_scope"),
					width / 2, 45, 0xAAAAAA);
			if (report.findings().isEmpty()) {
				graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.health_clear"),
						width / 2, ROW_START + 8, 0xFF88CC88);
			} else {
				for (int row = 0; row < visibleRows() && scroll + row < report.findings().size(); row++) {
					final int y = ROW_START + row * ROW_HEIGHT;
					final var finding = report.findings().get(scroll + row);
					if (mouseX >= 16 && mouseX < width - 16 && mouseY >= y && mouseY < y + ROW_HEIGHT)
						graphics.fill(15, y - 2, width - 15, y + ROW_HEIGHT - 2, 0x33444444);
					graphics.drawString(font, font.plainSubstrByWidth(finding.title().getString(), width - 48),
							22, y + 5, 0xFFFFCC66);
				}
				if (report.findings().size() > visibleRows()) graphics.drawCenteredString(font,
						(scroll + 1) + "-" + Math.min(scroll + visibleRows(), report.findings().size())
								+ " / " + report.findings().size(), width / 2, height - 39, 0xAAAAAA);
			}
		}
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	private static final class Detail extends Screen {
		private final Screen parent;
		private final KrConsoleHealthCheck.Finding finding;

		private Detail(Screen parent, KrConsoleHealthCheck.Finding finding) {
			super(finding.title());
			this.parent = parent;
			this.finding = finding;
		}

		@Override
		protected void init() {
			addRenderableWidget(Button.builder(Component.translatable("gui.done"), ignored -> onClose())
					.bounds(width / 2 - 70, height - 28, 140, 20).build());
		}

		@Override
		public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
			renderBackground(graphics);
			final List<FormattedCharSequence> titleLines = font.split(title, width - 32);
			int y = 24;
			for (final FormattedCharSequence line : titleLines) {
				graphics.drawString(font, line, 16, y, 0xFFFFCC66);
				y += font.lineHeight + 3;
			}
			y += 12;
			for (final FormattedCharSequence line : font.split(finding.detail(), width - 32)) {
				graphics.drawString(font, line, 16, y, 0xFFFFFF);
				y += font.lineHeight + 3;
			}
			super.render(graphics, mouseX, mouseY, delta);
		}

		@Override
		public void onClose() {
			minecraft.setScreen(parent);
		}
	}
}
