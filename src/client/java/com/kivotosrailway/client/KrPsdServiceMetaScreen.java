package com.kivotosrailway.client;

import com.kivotosrailway.KrPsdDisplayData.ServiceMeta;
import mtr.client.ClientData;
import mtr.data.Route;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Edits the presentation metadata of one selected service without touching YMTR route data. */
public final class KrPsdServiceMetaScreen extends Screen {
	private final Screen parent;
	private final long routeId;
	private ServiceMeta initial;
	private final Consumer<ServiceMeta> apply;
	private EditBox typeZh;
	private EditBox typeEn;
	private EditBox typeId;
	private EditBox marker;
	private EditBox lineId;
	private EditBox lineZh;
	private EditBox lineEn;
	private EditBox branchId;
	private EditBox branchZh;
	private EditBox branchEn;
	private Button pageButton;
	private boolean groupsPage;
	private String notice = "";
	private Checkbox enabled;
	private Checkbox showStops;
	private Checkbox showDestination;

	public KrPsdServiceMetaScreen(Screen parent, long routeId, ServiceMeta initial, Consumer<ServiceMeta> apply) {
		super(Component.translatable("gui.hibarirail.psd_service_meta"));
		this.parent = parent;
		this.routeId = routeId;
		this.initial = initial == null ? ServiceMeta.DEFAULT : initial;
		this.apply = apply;
	}

	@Override
	protected void init() {
		final int panelWidth = Math.min(420, width - 32);
		final int left = (width - panelWidth) / 2;
		typeId = box(left, panelWidth, 60, initial.typeId(), "gui.hibarirail.psd_type_id");
		typeZh = box(left, panelWidth, 92, initial.typeZh(), "gui.hibarirail.psd_type_zh");
		typeEn = box(left, panelWidth, 124, initial.typeEn(), "gui.hibarirail.psd_type_en");
		marker = box(left, panelWidth, 156, initial.marker(), "gui.hibarirail.psd_marker");
		marker.setMaxLength(16);
		lineId = box(left, panelWidth, 60, initial.lineGroupId(), "gui.hibarirail.psd_line_id");
		lineZh = box(left, panelWidth, 92, initial.lineGroupZh(), "gui.hibarirail.psd_line_zh");
		lineEn = box(left, panelWidth, 124, initial.lineGroupEn(), "gui.hibarirail.psd_line_en");
		branchId = box(left, panelWidth, 156, initial.branchId(), "gui.hibarirail.psd_branch_id");
		branchZh = box(left, panelWidth, 188, initial.branchZh(), "gui.hibarirail.psd_branch_zh");
		branchEn = box(left, panelWidth, 220, initial.branchEn(), "gui.hibarirail.psd_branch_en");
		enabled = new Checkbox(left, 194, 200, 20, Component.translatable("gui.hibarirail.psd_enabled"), initial.enabled());
		showStops = new Checkbox(left, 216, 200, 20, Component.translatable("gui.hibarirail.psd_show_stops"), initial.showStops());
		showDestination = new Checkbox(left, 238, 200, 20, Component.translatable("gui.hibarirail.psd_show_destination"), initial.showDestination());
		addRenderableWidget(enabled);
		addRenderableWidget(showStops);
		addRenderableWidget(showDestination);
		pageButton = addRenderableWidget(Button.builder(Component.empty(), ignored -> setPage(!groupsPage))
				.bounds(left + panelWidth - 100, 38, 100, 18).build());
		setPage(groupsPage);
		addRenderableWidget(Button.builder(Component.translatable("gui.hibarirail.console_save"), ignored -> save())
				.bounds(width / 2 - 154, height - 28, 148, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), ignored -> onClose())
				.bounds(width / 2 + 6, height - 28, 148, 20).build());
	}

	private void setPage(boolean groups) {
		groupsPage = groups;
		for (final EditBox box : new EditBox[]{typeId, typeZh, typeEn, marker}) box.visible = !groups;
		for (final EditBox box : new EditBox[]{lineId, lineZh, lineEn, branchId, branchZh, branchEn}) box.visible = groups;
		enabled.visible = showStops.visible = showDestination.visible = !groups;
		setFocused(null);
		pageButton.setMessage(Component.translatable(groups
				? "gui.hibarirail.psd_page_type" : "gui.hibarirail.psd_page_groups"));
	}

	private EditBox box(int left, int width, int y, String value, String hint) {
		final EditBox box = new EditBox(font, left, y, width, 20, Component.translatable(hint));
		box.setMaxLength(64);
		box.setValue(value);
		box.setHint(Component.translatable(hint));
		addRenderableWidget(box);
		return box;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		renderBackground(graphics);
		graphics.drawCenteredString(font, title, width / 2, 12, 0xFFFFFF);
		graphics.drawCenteredString(font, font.plainSubstrByWidth(routeLabel(), width - 32),
				width / 2, 30, 0xAAAAAA);
		if (groupsPage) {
			label(graphics, lineId, "gui.hibarirail.psd_line_id");
			label(graphics, lineZh, "gui.hibarirail.psd_line_zh");
			label(graphics, lineEn, "gui.hibarirail.psd_line_en");
			label(graphics, branchId, "gui.hibarirail.psd_branch_id");
			label(graphics, branchZh, "gui.hibarirail.psd_branch_zh");
			label(graphics, branchEn, "gui.hibarirail.psd_branch_en");
		} else {
			label(graphics, typeId, "gui.hibarirail.psd_type_id");
			label(graphics, typeZh, "gui.hibarirail.psd_type_zh");
			label(graphics, typeEn, "gui.hibarirail.psd_type_en");
			label(graphics, marker, "gui.hibarirail.psd_marker");
		}
		graphics.drawCenteredString(font, Component.translatable("gui.hibarirail.psd_meta_note"),
				width / 2, height - 52, 0xAAAAAA);
		if (!notice.isBlank()) graphics.drawCenteredString(font, notice, width / 2, height - 68, 0xFFAAAA);
		if (!ClientData.hasPermission()) graphics.drawCenteredString(font,
				Component.translatable("gui.hibarirail.console_read_only"), width / 2, height - 68, 0xFFAAAAAA);
		super.render(graphics, mouseX, mouseY, delta);
	}

	private void label(GuiGraphics graphics, EditBox box, String key) {
		graphics.drawString(font, Component.translatable(key), box.getX(), box.getY() - 10, 0xAAAAAA);
	}

	private String routeLabel() {
		final Route route = ClientData.DATA_CACHE.routeIdMap.get(routeId);
		final String name = KrStationCodeClient.routeServiceName(routeId);
		return "Route ID: " + routeId + (route == null ? ""
				: " · " + (name.isBlank() ? route.name.split("\\|", 2)[0] : name));
	}

	private void save() {
		if (!ClientData.hasPermission()) return;
		final ServiceMeta meta = snapshot();
		if (!meta.valid()) {
			notice = Component.translatable("gui.hibarirail.psd_invalid_id").getString();
			return;
		}
		apply.accept(meta);
		onClose();
	}

	private ServiceMeta snapshot() {
		return new ServiceMeta(trim(typeZh), trim(typeEn), trim(marker),
				trim(lineZh), trim(lineEn), trim(branchZh), trim(branchEn),
				enabled.selected(), showStops.selected(), showDestination.selected(),
				trim(typeId), trim(lineId), trim(branchId));
	}

	@Override
	public void resize(Minecraft minecraft, int width, int height) {
		if (typeId != null) initial = snapshot();
		super.resize(minecraft, width, height);
	}

	private static String trim(EditBox box) {
		return box.getValue().trim();
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}
}
