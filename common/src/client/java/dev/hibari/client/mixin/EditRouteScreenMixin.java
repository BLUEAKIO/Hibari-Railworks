package dev.hibari.client.mixin;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.client.render.RouteStationNumberRow;
import dev.hibari.client.screen.BranchPreferenceControl;
import dev.hibari.client.screen.ExpressControl;
import dev.hibari.client.screen.LinePowerSupplyControl;
import dev.hibari.client.screen.StationCodePreview;
import dev.hibari.station.BranchTopology;
import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
import mtr.screen.EditRouteScreen;
//? if <1.20 {
/*
import com.mojang.blaze3d.vertex.PoseStack;
*/
//? } else {
import net.minecraft.client.gui.GuiGraphics;
//? }
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mixin(EditRouteScreen.class)
public abstract class EditRouteScreenMixin extends Screen {
	@Unique private EditBox hibarirail$lineCode;
	@Unique private LinePowerSupplyControl hibarirail$powerSupply;
	@Unique private ExpressControl hibarirail$service;
	@Unique private int hibarirail$expressRevision;
	@Unique private BranchPreferenceControl hibarirail$branch;
	@Unique private String hibarirail$initialCode;
	@Unique private int hibarirail$initialColor;
	@Unique private int hibarirail$revision;
	@Unique private List<RouteStationNumberRow> hibarirail$stationRows;
	@Unique private int hibarirail$stationScroll;
	@Unique private int hibarirail$stationRevision;
	@Unique private static final int STATION_ROW_HEIGHT = 24;
	//? if <1.19 {
	/*
	@Unique private static final int STATION_ROW_START = 192;
	*/
	//? } else {
	@Unique private static final int STATION_ROW_START = 180;
	//? }

	protected EditRouteScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void hibarirail$initCode(CallbackInfo ci) {
		final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).hibarirail$getData();
		final String currentValue;
		if (hibarirail$lineCode == null) {
			hibarirail$initialColor = route.color;
			hibarirail$initialCode = StationCodeClient.lineCode(route.color);
			currentValue = hibarirail$initialCode;
		} else {
			currentValue = hibarirail$lineCode.getValue();
		}
		final int supplyX = Math.max(190, width / 2);
		hibarirail$lineCode = new EditBox(font, supplyX, 76, Math.max(80, width - supplyX - 20), 18,
				//? if <1.19 {
				/*
				new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.line_code"));
				*/
				//? } else {
				Component.translatable("gui.hibarirail.line_code"));
				//? }
		StationCodePreview.configure(hibarirail$lineCode, "gui.hibarirail.line_code_example");
		hibarirail$lineCode.setValue(currentValue);
		hibarirail$lineCode.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
		hibarirail$revision = StationCodeClient.revision();
		addRenderableWidget(hibarirail$lineCode);
		//? if <1.19 {
		/*
		hibarirail$powerSupply = new LinePowerSupplyControl(route.id, supplyX, 116,
		*/
		//? } else {
		hibarirail$powerSupply = new LinePowerSupplyControl(route.id, supplyX, 104,
		//? }
				Math.max(80, width - supplyX - 20));
		addRenderableWidget(hibarirail$powerSupply.button());
		hibarirail$service = new ExpressControl(route.id, supplyX, STATION_ROW_START - 52,
				Math.max(80, width - supplyX - 20));
		addRenderableWidget(hibarirail$service.button());
		hibarirail$branch = null;
		hibarirail$refreshBranch(route);
		if (hibarirail$stationRows == null) {
			final Map<Long, Station> stations = new LinkedHashMap<>();
			for (final var platform : route.platformIds) {
				final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
				if (station != null) stations.putIfAbsent(station.id, station);
			}
			hibarirail$stationRows = new ArrayList<>();
			stations.forEach((id, station) -> hibarirail$stationRows.add(new RouteStationNumberRow(id, station.name)));
		}
		final int fieldWidth = Math.min(80, Math.max(56, width / 5));
		for (final RouteStationNumberRow row : hibarirail$stationRows) {
			final String value = row.field == null ? StationCodeClient.stationNumber(row.stationId, route.color) : row.field.getValue();
			if (row.field == null) row.initialValue = value;
			row.field = new EditBox(font, width - 16 - fieldWidth, 0, fieldWidth, 18,
					//? if <1.19 {
					/*
					new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_number"));
					*/
					//? } else {
					Component.translatable("gui.hibarirail.station_number"));
					//? }
			StationCodePreview.configure(row.field, "gui.hibarirail.station_number_example");
			row.field.setValue(value);
			row.field.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
			addRenderableWidget(row.field);
		}
		hibarirail$layoutStationRows();
		hibarirail$stationRevision = StationCodeClient.revision();
	}

	@Unique
	private void hibarirail$refreshBranch(Route route) {
		if (hibarirail$branch != null) removeWidget(hibarirail$branch.button());
		var codes = StationCodeClient.codes();
		hibarirail$expressRevision = codes.expressRevision();
		var fork = BranchTopology.find(route, ClientData.ROUTES, ClientData.DATA_CACHE.platformIdToStation,
				false, codes::isExpress);
		int x = Math.max(190, width / 2);
		hibarirail$branch = fork != null && fork.editable()
				? new BranchPreferenceControl(fork, x, STATION_ROW_START - 28, Math.max(80, width - x - 20)) : null;
		if (hibarirail$branch != null) addRenderableWidget(hibarirail$branch.button());
	}

	@Inject(method = "render", at = @At("HEAD"))
	//? if <1.20 {
	/*
	private void hibarirail$syncCode(PoseStack graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
	*/
	//? } else {
	private void hibarirail$syncCode(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
	//? }
		if (hibarirail$powerSupply != null) hibarirail$powerSupply.refresh();
		if (hibarirail$service != null) hibarirail$service.refresh();
		if (hibarirail$expressRevision != StationCodeClient.codes().expressRevision()) {
			hibarirail$refreshBranch((Route) ((EditNameColorScreenBaseAccessor) this).hibarirail$getData());
			hibarirail$layoutStationRows();
		}
		if (hibarirail$branch != null) hibarirail$branch.refresh();
		if (hibarirail$lineCode != null && StationCodeClient.isReady() &&
				hibarirail$revision != StationCodeClient.revision()) {
			final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).hibarirail$getData();
			final boolean unchanged = hibarirail$lineCode.getValue().equals(hibarirail$initialCode);
			hibarirail$initialCode = StationCodeClient.lineCode(route.color);
			if (unchanged) hibarirail$lineCode.setValue(hibarirail$initialCode);
			hibarirail$revision = StationCodeClient.revision();
		}
		if (hibarirail$lineCode != null) hibarirail$lineCode.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
		if (hibarirail$stationRows != null) {
			if (StationCodeClient.isReady() && hibarirail$stationRevision != StationCodeClient.revision()) {
				final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).hibarirail$getData();
				for (final RouteStationNumberRow row : hibarirail$stationRows) {
					final String latest = StationCodeClient.stationNumber(row.stationId, route.color);
					if (row.field.getValue().equals(row.initialValue)) row.field.setValue(latest);
					row.initialValue = latest;
				}
				hibarirail$stationRevision = StationCodeClient.revision();
			}
			for (final RouteStationNumberRow row : hibarirail$stationRows) {
				row.field.setEditable(StationCodeClient.isReady() && ClientData.hasPermission());
			}
		}
	}

	@Inject(method = "render", at = @At("TAIL"))
	//? if <1.19 {
	/*
	private void hibarirail$renderCode(PoseStack graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		drawString(graphics, font, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.line_code"), hibarirail$lineCode.x, 60, 0xFFFFFFFF);
	*/
	//? } else if 1.19.4 {
	/*
	private void hibarirail$renderCode(PoseStack graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		net.minecraft.client.gui.GuiComponent.drawString(graphics, font, Component.translatable("gui.hibarirail.line_code"), hibarirail$lineCode.getX(), 60, 0xFFFFFFFF);
	*/
	//? } else {
	private void hibarirail$renderCode(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		graphics.drawString(font, Component.translatable("gui.hibarirail.line_code"), hibarirail$lineCode.getX(), 60, 0xFFFFFFFF);
	//? }
		if (hibarirail$stationRows == null) return;
		final int left = hibarirail$stationPanelLeft();
		//? if <1.19 {
		/*
		final String header = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.route_station_numbers").getString();
		font.drawWordWrap(new net.minecraft.network.chat.TextComponent(header), left, hibarirail$stationStart() - 24, width - left - 16, 0xFFFFFFFF);
		*/
		//? } else if 1.19.4 {
		/*
		final String header = Component.translatable("gui.hibarirail.route_station_numbers").getString();
		net.minecraft.client.gui.GuiComponent.drawString(graphics, font, font.plainSubstrByWidth(header, width - left - 16),
				left, hibarirail$stationStart() - 18, 0xFFFFFFFF);
		*/
		//? } else {
		final String header = Component.translatable("gui.hibarirail.route_station_numbers").getString();
		graphics.drawString(font, font.plainSubstrByWidth(header, width - left - 16),
				left, hibarirail$stationStart() - 18, 0xFFFFFFFF);
		//? }
		if (hibarirail$stationRows.isEmpty()) {
			//? if <1.19 {
			/*
			drawString(graphics, font, new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.no_route_stations"),
			*/
			//? } else if 1.19.4 {
			/*
			net.minecraft.client.gui.GuiComponent.drawString(graphics, font, Component.translatable("gui.hibarirail.no_route_stations"),
			*/
			//? } else {
			graphics.drawString(font, Component.translatable("gui.hibarirail.no_route_stations"),
			//? }
					left, hibarirail$stationStart(), 0xFFAAAAAA);
		}
		for (int i = 0; i < hibarirail$stationRows.size(); i++) {
			final RouteStationNumberRow row = hibarirail$stationRows.get(i);
			if (!row.field.visible) continue;
			final String name = row.name.split("\\|", 2)[0];
			final String label = (i + 1) + ". " + name;
			StationCodePreview.draw(graphics, font, row.field, left, label, hibarirail$lineCode.getValue(), mouseX, mouseY);
		}
		final int visible = hibarirail$visibleStationRows();
		if (hibarirail$stationRows.size() > visible && height - hibarirail$stationStart() >= 38) {
			//? if <1.19 {
			/*
			drawString(graphics, font, (hibarirail$stationScroll + 1) + "-"
			*/
			//? } else if 1.19.4 {
			/*
			net.minecraft.client.gui.GuiComponent.drawString(graphics, font, (hibarirail$stationScroll + 1) + "-"
			*/
			//? } else {
			graphics.drawString(font, (hibarirail$stationScroll + 1) + "-"
			//? }
					+ Math.min(hibarirail$stationScroll + visible, hibarirail$stationRows.size())
					+ " / " + hibarirail$stationRows.size(), left, height - 17, 0xFFAAAAAA);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (hibarirail$stationRows != null && mouseX >= hibarirail$stationPanelLeft()
				&& mouseY >= hibarirail$stationStart() && mouseY < height - 20) {
			hibarirail$stationScroll -= (int) Math.signum(amount);
			hibarirail$layoutStationRows();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, amount);
	}

	@Unique
	private int hibarirail$stationPanelLeft() {
		return Math.max(190, width / 2 + 16);
	}

	@Unique
	private void hibarirail$layoutStationRows() {
		final int visible = hibarirail$visibleStationRows();
		hibarirail$stationScroll = Math.max(0,
				Math.min(hibarirail$stationScroll, Math.max(0, hibarirail$stationRows.size() - visible)));
		for (int i = 0; i < hibarirail$stationRows.size(); i++) {
			final EditBox field = hibarirail$stationRows.get(i).field;
			//? if <1.19 {
			/*
			field.y = hibarirail$stationStart() + (i - hibarirail$stationScroll) * STATION_ROW_HEIGHT;
			*/
			//? } else {
			field.setY(hibarirail$stationStart() + (i - hibarirail$stationScroll) * STATION_ROW_HEIGHT);
			//? }
			field.visible = i >= hibarirail$stationScroll && i < hibarirail$stationScroll + visible;
			//? if <1.19 {
			/*
			if (!field.visible) field.setFocus(false);
			*/
			//? } else {
			if (!field.visible) field.setFocused(false);
			//? }
		}
	}

	@Unique
	private int hibarirail$visibleStationRows() {
		return Math.max(1, (height - hibarirail$stationStart() - 24) / STATION_ROW_HEIGHT);
	}

	@Unique
	private int hibarirail$stationStart() {
		return STATION_ROW_START + (hibarirail$branch == null ? 0 : STATION_ROW_HEIGHT);
	}

	@Inject(method = "saveData", at = @At("TAIL"), remap = false)
	private void hibarirail$saveCode(CallbackInfo ci) {
		final Route route = (Route) ((EditNameColorScreenBaseAccessor) this).hibarirail$getData();
		if (!StationCodeClient.isReady() || !ClientData.hasPermission()) return;
		if (hibarirail$lineCode != null &&
				(route.color != hibarirail$initialColor || !hibarirail$lineCode.getValue().trim().equals(hibarirail$initialCode.trim()))) {
			StationCodeClient.update(false, route.id, route.color, hibarirail$lineCode.getValue());
		}
		if (hibarirail$stationRows != null) {
			final Map<Long, String> changes = new LinkedHashMap<>();
			for (final RouteStationNumberRow row : hibarirail$stationRows) {
				final String value = row.field.getValue().trim();
				if (!value.equals(row.initialValue.trim())) changes.put(row.stationId, value);
			}
			StationCodeClient.updateStationBatch(route.id, route.color, changes);
		}
	}

}
