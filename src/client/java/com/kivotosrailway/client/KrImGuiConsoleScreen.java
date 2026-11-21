package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodes;
import com.kivotosrailway.KrStationCodeNetworking;
import imgui.ImGui;
import imgui.flag.ImGuiCond;
import imgui.type.ImString;
import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The player-facing KR console, with all line and service editors in one ImGui workspace. */
final class KrImGuiConsoleScreen extends KrImGuiScreen {
	private enum Page { LINES, CODES, SERVICES, SERVICE }

	private Page page = Page.LINES;
	private final ImString search = new ImString(256);
	private final ImString lineCode = new ImString(128);
	private final ImString serviceName = new ImString(160);
	private final List<LineGroup> lines = new ArrayList<>();
	private final Map<Long, ImString> stationNumbers = new LinkedHashMap<>();
	private final Map<Long, String> initialNumbers = new HashMap<>();
	private List<Route> currentRoutes = List.of();
	private String currentLine = "";
	private Route currentService;
	private String initialLineCode = "";
	private String initialServiceName = "";
	private int initialTextColor;
	private int textColor;
	private int selectedDirection;
	private int routeCount = -1;
	private int revision = -1;
	private int pendingRequestId = -1;
	private long pendingSince;
	private String saveNotice = "";

	KrImGuiConsoleScreen() {
		super(Component.translatable("gui.hibarirail.console"));
	}

	@Override
	protected void init() {
		KrStationCodeClient.request();
	}

	@Override
	protected void renderImGui() {
		pollSaveResult();
		if (routeCount != ClientData.ROUTES.size() || revision != KrStationCodeClient.revision()) {
			rebuildLines();
			if (KrStationCodeClient.isReady()) refreshDrafts();
			revision = KrStationCodeClient.revision();
		}
		ImGui.setNextWindowSize(Math.min(680, Math.max(240, ImGui.getIO().getDisplaySizeX() - 24)),
				Math.min(540, Math.max(200, ImGui.getIO().getDisplaySizeY() - 24)), ImGuiCond.FirstUseEver);
		if (ImGui.begin(title.getString())) {
			if (pendingRequestId >= 0) ImGui.textWrapped(tr("gui.hibarirail.console_saving"));
			else if (!saveNotice.isEmpty()) ImGui.textWrapped(tr(saveNotice));
			if (pendingRequestId >= 0 || !saveNotice.isEmpty()) ImGui.separator();
			switch (page) {
				case LINES -> drawLines();
				case CODES -> drawCodes();
				case SERVICES -> drawServices();
				case SERVICE -> drawService();
			}
		}
		ImGui.end();
	}

	private void rebuildLines() {
		lines.clear();
		final Map<String, LineGroup> grouped = new LinkedHashMap<>();
		ClientData.ROUTES.stream().sorted(Comparator.comparingLong(route -> route.id)).forEach(route -> {
			final String name = route.name.split("\\|", 2)[0].trim();
			grouped.computeIfAbsent(route.color + ":" + name.toLowerCase(Locale.ROOT),
					key -> new LineGroup(name, route.color)).routes.add(route);
		});
		grouped.values().forEach(group -> {
			group.routes.sort(Comparator.comparing(KrImGuiConsoleScreen::direction).thenComparingLong(route -> route.id));
			lines.add(group);
		});
		routeCount = ClientData.ROUTES.size();
	}

	private void drawLines() {
		ImGui.text(tr("gui.hibarirail.console_routes"));
		ImGui.inputText(tr("gui.hibarirail.console_search"), search);
		ImGui.separator();
		final String filter = search.get().trim().toLowerCase(Locale.ROOT);
		int shown = 0;
		for (LineGroup line : lines) {
			if (!filter.isEmpty() && !line.name.toLowerCase(Locale.ROOT).contains(filter)
					&& !KrStationCodeClient.lineCode(line.color).toLowerCase(Locale.ROOT).contains(filter)
					&& line.routes.stream().noneMatch(route -> Long.toString(route.id).contains(filter)
							|| direction(route).toLowerCase(Locale.ROOT).contains(filter))) continue;
			shown++;
			final String code = KrStationCodeClient.lineCode(line.color);
			final String detail = line.routes.size() == 1 ? direction(line.routes.get(0))
					: tr("gui.hibarirail.console_direction_count", line.routes.size());
			final String label = (code.isBlank() ? "" : code + "  ") + line.name + "  |  " + detail;
			if (ImGui.selectable(label + "##line" + line.color + ':' + line.name)) openLine(line);
		}
		if (shown == 0) ImGui.text(tr("gui.hibarirail.console_no_routes"));
		ImGui.separator();
		if (ImGui.button(tr("gui.done"))) onClose();
	}

	private void openLine(LineGroup line) {
		currentRoutes = List.copyOf(line.routes);
		currentLine = line.name;
		selectedDirection = 0;
		stationNumbers.clear();
		initialNumbers.clear();
		final Map<Long, Station> stations = new LinkedHashMap<>();
		for (Route route : currentRoutes) for (var platform : route.platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			if (station != null) stations.putIfAbsent(station.id, station);
		}
		for (Long id : stations.keySet()) stationNumbers.put(id, new ImString(128));
		initialLineCode = KrStationCodeClient.lineCode(line.color);
		lineCode.set(initialLineCode);
		initialTextColor = KrStationCodeClient.lineTextColor(line.color);
		textColor = initialTextColor;
		for (var entry : stationNumbers.entrySet()) {
			final String value = KrStationCodeClient.stationNumber(entry.getKey(), line.color);
			entry.getValue().set(value);
			initialNumbers.put(entry.getKey(), value);
		}
		page = Page.CODES;
	}

	private void refreshDrafts() {
		if (currentRoutes.isEmpty()) return;
		final int color = currentRoutes.get(0).color;
		final String latestCode = KrStationCodeClient.lineCode(color);
		if (lineCode.get().equals(initialLineCode)) lineCode.set(latestCode);
		initialLineCode = latestCode;
		final int latestColor = KrStationCodeClient.lineTextColor(color);
		if (textColor == initialTextColor) textColor = latestColor;
		initialTextColor = latestColor;
		for (var entry : stationNumbers.entrySet()) {
			final String latest = KrStationCodeClient.stationNumber(entry.getKey(), color);
			if (entry.getValue().get().equals(initialNumbers.get(entry.getKey()))) entry.getValue().set(latest);
			initialNumbers.put(entry.getKey(), latest);
		}
		if (currentService != null) {
			final String latest = KrStationCodeClient.routeServiceName(currentService.id);
			if (serviceName.get().equals(initialServiceName)) serviceName.set(latest);
			initialServiceName = latest;
		}
	}

	private void drawCodes() {
		if (currentRoutes.isEmpty()) { page = Page.LINES; return; }
		ImGui.text(currentLine);
		ImGui.text(tr("gui.hibarirail.console_route_codes"));
		if (currentRoutes.size() > 1 && ImGui.button(tr("gui.hibarirail.console_direction",
				selectedDirection + 1, currentRoutes.size(), direction(currentRoutes.get(selectedDirection))))) {
			selectedDirection = (selectedDirection + 1) % currentRoutes.size();
		} else if (currentRoutes.size() == 1) ImGui.text(direction(currentRoutes.get(0)));
		final boolean editable = KrStationCodeClient.isReady() && ClientData.hasPermission();
		ImGui.beginDisabled(!editable);
		ImGui.inputText(tr("gui.hibarirail.line_code"), lineCode);
		ImGui.text(tr("gui.hibarirail.line_text_color"));
		final String colorLabel = tr("gui.hibarirail.line_text_color_" +
				(textColor == KrStationCodes.TEXT_COLOR_BLACK ? "black" : "white"));
		if (ImGui.button(colorLabel)) textColor = textColor == KrStationCodes.TEXT_COLOR_BLACK
				? KrStationCodes.TEXT_COLOR_WHITE : KrStationCodes.TEXT_COLOR_BLACK;
		ImGui.separator();
		ImGui.text(tr("gui.hibarirail.route_station_numbers"));
		final Map<Long, Integer> order = new HashMap<>();
		for (var platform : currentRoutes.get(selectedDirection).platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			if (station != null) order.putIfAbsent(station.id, order.size());
		}
		stationNumbers.keySet().stream().sorted(Comparator.comparingInt((Long id) -> order.getOrDefault(id, Integer.MAX_VALUE)))
				.forEach(id -> {
					final Station station = ClientData.DATA_CACHE.stationIdMap.get(id);
					ImGui.inputText((station == null ? "#" + id : station.name.split("\\|", 2)[0]) + "##station" + id,
							stationNumbers.get(id));
				});
		ImGui.endDisabled();
		if (!editable) ImGui.text(tr(KrStationCodeClient.isReady()
				? "gui.hibarirail.console_read_only" : "gui.hibarirail.console_waiting"));
		ImGui.separator();
		ImGui.beginDisabled(!editable || pendingRequestId >= 0);
		if (ImGui.button(tr("gui.hibarirail.console_save"))) saveCodes();
		ImGui.endDisabled();
		ImGui.sameLine();
		if (ImGui.button(tr("gui.hibarirail.console_route_services"))) page = Page.SERVICES;
		ImGui.sameLine();
		if (ImGui.button(tr("gui.cancel"))) page = Page.LINES;
	}

	private void saveCodes() {
		if (!KrStationCodeClient.isReady() || !ClientData.hasPermission()) return;
		final int color = currentRoutes.get(0).color;
		final String code = lineCode.get().trim();
		final Map<Long, String> changes = new LinkedHashMap<>();
		final Map<Long, String> oldValues = new LinkedHashMap<>();
		stationNumbers.forEach((id, field) -> {
			final String value = field.get().trim();
			if (!value.equals(initialNumbers.get(id))) {
				changes.put(id, value);
				oldValues.put(id, initialNumbers.get(id));
			}
		});
		if (code.equals(initialLineCode) && textColor == initialTextColor && changes.isEmpty()) {
			saveNotice = "gui.hibarirail.console_no_changes";
			return;
		}
		if (code.length() > KrStationCodeNetworking.MAX_CODE_LENGTH || changes.values().stream()
				.anyMatch(value -> value.length() > KrStationCodeNetworking.MAX_CODE_LENGTH)) {
			saveNotice = "gui.hibarirail.console_code_too_long";
			return;
		}
		beginSave(KrStationCodeClient.saveConsoleLine(currentRoutes.get(0).id, color,
				initialLineCode, code, initialTextColor, textColor, oldValues, changes));
	}

	private void drawServices() {
		ImGui.text(currentLine);
		ImGui.text(tr("gui.hibarirail.console_service_hint"));
		ImGui.separator();
		for (int i = 0; i < currentRoutes.size(); i++) {
			final Route route = currentRoutes.get(i);
			final String service = KrStationCodeClient.routeServiceName(route.id);
			final String label = (i + 1) + ". " + direction(route) + "  |  "
					+ tr("gui.hibarirail.console_stop_count", route.platformIds.size()) + "  |  "
					+ (service.isBlank() ? tr("gui.hibarirail.console_service_unset") : service);
			if (ImGui.selectable(label + "##route" + route.id)) {
				currentService = route;
				initialServiceName = service;
				serviceName.set(service);
				page = Page.SERVICE;
			}
		}
		ImGui.separator();
		if (ImGui.button(tr("gui.done"))) page = Page.CODES;
	}

	private void drawService() {
		if (currentService == null) { page = Page.SERVICES; return; }
		ImGui.text(currentLine + "  |  " + direction(currentService));
		ImGui.text("Route ID: " + currentService.id);
		final boolean editable = KrStationCodeClient.isReady() && ClientData.hasPermission();
		ImGui.beginDisabled(!editable);
		ImGui.inputText(tr("gui.hibarirail.console_service_name"), serviceName);
		if (ImGui.button(tr("gui.hibarirail.console_ordinary")))
			serviceName.set(tr("gui.hibarirail.console_ordinary"));
		ImGui.sameLine();
		if (ImGui.button(tr("gui.hibarirail.console_rapid")))
			serviceName.set(tr("gui.hibarirail.console_rapid"));
		ImGui.sameLine();
		if (ImGui.button(tr("gui.hibarirail.console_clear_service"))) serviceName.set("");
		ImGui.endDisabled();
		ImGui.textWrapped(tr("gui.hibarirail.console_service_note"));
		ImGui.separator();
		ImGui.text(tr("gui.hibarirail.console_stops"));
		int index = 1;
		for (var platform : currentService.platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			ImGui.text((index++) + ". " + (station == null ? "#" + platform.platformId
					: station.name.split("\\|", 2)[0]));
		}
		if (!editable) ImGui.text(tr(KrStationCodeClient.isReady()
				? "gui.hibarirail.console_read_only" : "gui.hibarirail.console_waiting"));
		ImGui.separator();
		ImGui.beginDisabled(!editable || pendingRequestId >= 0);
		if (ImGui.button(tr("gui.hibarirail.console_save"))) {
			final String value = serviceName.get().trim();
			if (value.equals(initialServiceName)) saveNotice = "gui.hibarirail.console_no_changes";
			else if (value.length() > KrStationCodeNetworking.MAX_SERVICE_NAME_LENGTH)
				saveNotice = "gui.hibarirail.console_service_too_long";
			else beginSave(KrStationCodeClient.saveConsoleService(currentService.id, initialServiceName, value));
		}
		ImGui.endDisabled();
		ImGui.sameLine();
		if (ImGui.button(tr("gui.cancel"))) page = Page.SERVICES;
	}

	private void beginSave(int requestId) {
		if (requestId < 0) {
			saveNotice = "gui.hibarirail.console_send_failed";
			return;
		}
		pendingRequestId = requestId;
		pendingSince = System.nanoTime();
		saveNotice = "";
	}

	private void pollSaveResult() {
		if (pendingRequestId < 0) return;
		final int result = KrStationCodeClient.consoleResult(pendingRequestId);
		if (result < 0) {
			if (System.nanoTime() - pendingSince > 10_000_000_000L) {
				pendingRequestId = -1;
				saveNotice = "gui.hibarirail.console_save_timeout";
			}
			return;
		}
		pendingRequestId = -1;
		saveNotice = switch (result) {
			case KrStationCodeNetworking.RESULT_OK -> "gui.hibarirail.console_save_success";
			case KrStationCodeNetworking.RESULT_NO_PERMISSION -> "gui.hibarirail.console_read_only";
			case KrStationCodeNetworking.RESULT_INVALID_TARGET -> "gui.hibarirail.console_invalid_target";
			case KrStationCodeNetworking.RESULT_INVALID_VALUE -> "gui.hibarirail.console_invalid_value";
			case KrStationCodeNetworking.RESULT_RATE_LIMIT -> "gui.hibarirail.console_rate_limit";
			case KrStationCodeNetworking.RESULT_CONFLICT -> "gui.hibarirail.console_conflict";
			default -> "gui.hibarirail.console_send_failed";
		};
	}

	@Override
	public void onClose() {
		switch (page) {
			case SERVICE -> page = Page.SERVICES;
			case SERVICES -> page = Page.CODES;
			case CODES -> page = Page.LINES;
			case LINES -> super.onClose();
		}
	}

	private static String tr(String key, Object... args) {
		return Component.translatable(key, args).getString();
	}

	private static String direction(Route route) {
		String first = null;
		String last = null;
		for (var platform : route.platformIds) {
			final Station station = ClientData.DATA_CACHE.platformIdToStation.get(platform.platformId);
			if (station == null) continue;
			final String name = station.name.split("\\|", 2)[0];
			if (first == null) first = name;
			last = name;
		}
		return first == null ? "#" + route.id : first + " → " + last;
	}

	private static final class LineGroup {
		final String name;
		final int color;
		final List<Route> routes = new ArrayList<>();

		LineGroup(String name, int color) {
			this.name = name;
			this.color = color;
		}
	}
}
