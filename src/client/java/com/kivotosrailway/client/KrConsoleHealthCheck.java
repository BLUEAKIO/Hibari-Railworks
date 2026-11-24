package com.kivotosrailway.client;

import com.kivotosrailway.KrLineCodeCollision;
import com.kivotosrailway.KrPsdDisplayData;
import com.kivotosrailway.KrPsdDisplayStyle;
import com.kivotosrailway.KrPsdServiceResolver;
import mtr.client.ClientData;
import mtr.data.Route;
import mtr.data.Station;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read-only checks against the two KR snapshots and currently loaded YMTR data. */
final class KrConsoleHealthCheck {
	record Finding(Component title, Component detail) { }
	record Report(int routes, int platformConfigs, int groupConfigs, List<Finding> findings) {
		Report {
			findings = List.copyOf(findings);
		}
	}

	private KrConsoleHealthCheck() {
	}

	static Report inspect() {
		final List<Finding> findings = new ArrayList<>();
		final Map<Long, Route> routes = ClientData.DATA_CACHE.routeIdMap;
		final Map<String, Set<Integer>> codeColors = new HashMap<>();
		for (final Route route : ClientData.ROUTES) {
			final String code = KrLineCodeCollision.key(KrStationCodeClient.lineCode(route.id, route.color));
			if (!code.isBlank()) codeColors.computeIfAbsent(code, ignored -> new HashSet<>()).add(route.color);
		}
		codeColors.entrySet().stream().filter(entry -> entry.getValue().size() > 1)
				.sorted(Map.Entry.comparingByKey()).forEach(entry -> findings.add(new Finding(
				Component.translatable("gui.hibarirail.health_shared_code", entry.getKey()),
				Component.translatable("gui.hibarirail.health_shared_code_detail", entry.getValue().stream()
						.sorted().map(color -> String.format("#%06X", color & 0xFFFFFF))
						.reduce((left, right) -> left + ", " + right).orElse("")))));
		KrStationCodeClient.configuredLineRecords().stream().filter(code -> !codeColors.containsKey(code))
				.sorted().forEach(code -> findings.add(new Finding(
					Component.translatable("gui.hibarirail.health_unused_code_record", code),
					Component.translatable("gui.hibarirail.health_unused_code_record_detail"))));
		KrStationCodeClient.configuredRouteCodes().entrySet().stream()
				.filter(entry -> !routes.containsKey(entry.getKey())).sorted(Map.Entry.comparingByKey())
				.forEach(entry -> findings.add(new Finding(
						Component.translatable("gui.hibarirail.health_missing_code_route", entry.getKey()),
						Component.translatable("gui.hibarirail.health_missing_code_route_detail", entry.getValue()))));
		KrStationCodeClient.configuredRouteServices().keySet().stream()
				.filter(id -> !routes.containsKey(id)).sorted()
				.forEach(id -> findings.add(new Finding(
						Component.translatable("gui.hibarirail.health_missing_service_route", id),
						Component.translatable("gui.hibarirail.health_missing_service_route_detail"))));
		final Map<KrPsdDisplayData.Scope, KrPsdDisplayData.Config> platforms = KrPsdDisplayClient.configuredPlatforms();
		final Map<KrPsdDisplayData.GroupScope, KrPsdDisplayData.Config> groups = KrPsdDisplayClient.configuredGroups();
		platforms.entrySet().stream().sorted(Comparator.comparing(entry -> scopeName(entry.getKey())))
				.forEach(entry -> inspectDisplay(findings, entry.getKey(), entry.getValue(), ""));
		groups.entrySet().stream().sorted(Comparator.comparing(entry -> scopeName(entry.getKey().platform())))
				.forEach(entry -> inspectDisplay(findings, entry.getKey().platform(), entry.getValue(),
						entry.getKey().range().first() + " → " + entry.getKey().range().last()));
		return new Report(ClientData.ROUTES.size(), platforms.size(), groups.size(), findings);
	}

	private static void inspectDisplay(List<Finding> findings, KrPsdDisplayData.Scope scope,
			KrPsdDisplayData.Config config, String range) {
		final String place = scopeName(scope) + (range.isBlank() ? "" : " · " + range);
		final Station station = ClientData.DATA_CACHE.platformIdToStation.get(scope.platformId());
		if (station == null || ClientData.DATA_CACHE.platformIdMap.get(scope.platformId()) == null
				|| station.id != scope.stationId()) {
			findings.add(new Finding(Component.translatable("gui.hibarirail.health_missing_platform", scope.platformId()),
					Component.translatable("gui.hibarirail.health_scope_detail", place)));
			return;
		}
		if (!config.manual()) return;
		final long enabled = config.routeIds().stream().filter(id -> config.meta(id).enabled()).count();
		final int canvasHeight = scope.style() == KrPsdDisplayStyle.TOKYU
				? Math.max(KrPsdMultiServiceTextureCache.canvasHeight(scope.style()),
						KrTokyuPsdTextureCache.HEIGHT)
				: KrPsdMultiServiceTextureCache.canvasHeight(scope.style());
		final int capacity = KrPsdMultiServiceTextureCache.capacity(canvasHeight);
		if (enabled > capacity) findings.add(new Finding(
				Component.translatable("gui.hibarirail.health_overflow", enabled, capacity),
				Component.translatable("gui.hibarirail.health_scope_detail", place)));
		for (final long routeId : config.routeIds()) {
			final Route route = ClientData.DATA_CACHE.routeIdMap.get(routeId);
			final String key = route == null ? "gui.hibarirail.health_missing_display_route"
					: KrPsdServiceResolver.boardingIndex(route, scope.platformId(), ClientData.DATA_CACHE) < 0
					? "gui.hibarirail.health_unboardable_route" : null;
			if (key != null) findings.add(new Finding(Component.translatable(key, routeId),
					Component.translatable("gui.hibarirail.health_scope_detail", place)));
			if (scope.style() == KrPsdDisplayStyle.TOKYU && route != null && config.meta(routeId).enabled()
					&& KrPsdServiceResolver.boardingIndex(route, scope.platformId(), ClientData.DATA_CACHE) >= 0
					&& KrStationCodeClient.stationNumber(scope.stationId(), route.id, route.color).isBlank())
				findings.add(new Finding(Component.translatable("gui.hibarirail.health_missing_tokyu_number", routeId),
						Component.translatable("gui.hibarirail.health_scope_detail", place)));
		}
	}

	private static String scopeName(KrPsdDisplayData.Scope scope) {
		return scope.style().id() + " · " + scope.stationId() + "/" + scope.platformId()
				+ " · " + scope.facing().getName();
	}
}
