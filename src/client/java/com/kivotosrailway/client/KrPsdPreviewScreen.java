package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayData;
import com.kivotosrailway.KrPsdDisplayStyle;
import com.kivotosrailway.KrPsdServiceResolver;
import mtr.client.ClientData;
import mtr.data.Route;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Draws the very same manual-service texture used by the in-world face. */
final class KrPsdPreviewScreen extends Screen {
	private final Screen parent;
	private final KrPsdDisplayStyle style;
	private final long platformId;
	private final KrPsdDisplayData.Config draft;
	private final int faceWidth;
	private final int faceHeight;
	private int page;

	KrPsdPreviewScreen(Screen parent, KrPsdDisplayStyle style, long platformId,
			KrPsdDisplayData.Config draft, int faceWidth, int faceHeight) {
		super(Component.translatable("gui.hibarirail.psd_preview_title"));
		this.parent = parent;
		this.style = style;
		this.platformId = platformId;
		this.draft = draft;
		this.faceWidth = faceWidth;
		this.faceHeight = faceHeight;
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("←"), button -> page = Math.max(0, page - 1))
				.bounds(width / 2 - 122, height - 32, 38, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
				.bounds(width / 2 - 78, height - 32, 156, 20).build());
		addRenderableWidget(Button.builder(Component.literal("→"), button -> page = Math.min(pages() - 1, page + 1))
				.bounds(width / 2 + 84, height - 32, 38, 20).build());
	}

	private int pages() {
		return Math.max(1, (faceWidth + 511) / 512);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		final List<Route> routes = draft.routeIds().stream()
				.filter(id -> draft.meta(id).enabled())
				.map(ClientData.DATA_CACHE.routeIdMap::get).filter(route -> route != null).toList();
		if (!draft.manual()) {
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.psd_preview_auto"),
					width / 2, height / 2, 0xFFFFFF);
		} else if (routes.isEmpty()) {
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.psd_preview_empty"),
					width / 2, height / 2, 0xFFFFFF);
		} else if (!KrPsdDisplaySelection.needsServiceBoard(routes, draft)) {
			final Route route = routes.get(0);
			final var resolved = KrPsdServiceResolver.resolve(route, platformId, ClientData.DATA_CACHE);
			graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.psd_preview_original"),
					width / 2, height / 2 - 20, 0xFFFFFF);
			graphics.drawCenteredString(font, font.plainSubstrByWidth(route.name + " · #" + route.id, width - 32),
					width / 2, height / 2, 0xAAAAAA);
			if (resolved != null) graphics.drawCenteredString(font,
					font.plainSubstrByWidth(resolved.nextStop().name() + " → " + resolved.terminalStop().name(), width - 32),
					width / 2, height / 2 + 16, 0xAAAAAA);
		} else {
			final ResourceLocation texture = KrPsdMultiServiceTextureCache.get(style,
					KrYmtrPsdDisplayAdapter.fromRoutes(platformId, routes, draft), faceWidth, faceHeight);
			final int rasterWidth = KrPsdMultiServiceTextureCache.pixelWidth(style, faceWidth);
			final int rasterHeight = KrPsdMultiServiceTextureCache.pixelHeight(style, faceHeight);
			final float rasterScaleX = (float) rasterWidth / faceWidth;
			final int sourceX = page * 512;
			final int sliceWidth = Math.min(512, faceWidth - sourceX);
			final int drawWidth = Math.min(width - 32, sliceWidth);
			final int drawHeight = Math.min(height - 112, Math.max(40, faceHeight * drawWidth / sliceWidth));
			graphics.blit(texture, (width - drawWidth) / 2, (height - drawHeight) / 2, drawWidth, drawHeight,
					sourceX * rasterScaleX, 0, Math.round(sliceWidth * rasterScaleX), rasterHeight,
					rasterWidth, rasterHeight);
			final int capacity = KrPsdMultiServiceTextureCache.capacity(faceHeight);
			if (routes.size() > capacity) {
				final String overflow = routes.subList(capacity, routes.size()).stream()
						.map(route -> Long.toString(route.id)).reduce((a, b) -> a + ", " + b).orElse("");
				graphics.drawCenteredString(font, font.plainSubstrByWidth("Overflow Route ID: " + overflow, width - 32),
						width / 2, height - 60, 0xFF8888);
			}
		}
		final String missing = draft.routeIds().stream().filter(id -> {
			final Route route = ClientData.DATA_CACHE.routeIdMap.get(id);
			return route == null || KrPsdServiceResolver.boardingIndex(route, platformId, ClientData.DATA_CACHE) < 0;
		}).map(String::valueOf).reduce((a, b) -> a + ", " + b).orElse("");
		if (!missing.isEmpty()) graphics.drawCenteredString(font,
				font.plainSubstrByWidth("Invalid Route ID: " + missing, width - 32),
				width / 2, height - 72, 0xFF8888);
		graphics.drawCenteredString(font, (page + 1) + " / " + pages(), width / 2, height - 48, 0xAAAAAA);
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
