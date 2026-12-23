package dev.hibari.client.render;

import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.BranchTopology;
import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.StationCodes;
import net.minecraft.nbt.CompoundTag;
import mtr.data.Route;
import mtr.data.Station;
import mtr.data.TransportMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Exercise real YMTR route objects without a client world. */
public final class PsdRouteIndexRegression {
	private PsdRouteIndexRegression() { }

	public static void run() {
		checkRefresh();
		checkSelectiveRefresh();
		checkBranchSelection();
		checkExpressServices();
		checkTokyuTransfers();
		Station a = new Station(101), b = new Station(102), c = new Station(103);
		Map<Long, Station> stations = Map.of(1L, a, 2L, a, 3L, b, 4L, c);
		Route hidden = route(1, 11, 1, 3);
		hidden.isHidden = true;
		Route single = route(2, 22, 1);
		Route terminal = route(3, 11, 4, 1);
		Route sameStation = route(4, 11, 1, 2);
		Route loop = route(5, 33, 1, 2, 99, 3, 1);
		Route other = route(6, 11, 1, 4);
		var index = new PsdRouteIndex(List.of(other, loop, hidden, sameStation, single, terminal), stations);
		check(index.atStation(a.id).equals(List.of(single, terminal, sameStation, loop, other)), "station order and deduplication");
		check(index.atStation(b.id).equals(List.of(loop)), "hidden transfer");
		check(index.ofColor(11).equals(List.of(terminal, sameStation, other)), "same-color branches");
		var calls = index.atPlatform(1);
		check(calls.stream().map(PsdRouteIndex.Call::route).toList().equals(List.of(sameStation, loop, other, terminal)),
				"through services before terminal, then route ID");
		check(calls.get(1).index() == 0 && index.atPlatform(3).get(0).index() == 3, "first loop visit and missing station");
		check(index.forLanzhou(1).route() == sameStation, "Lanzhou through platform");
		var gz = PsdRouteIndex.forGuangzhou(calls, stations, id -> false);
		check(gz.call().route() == loop && gz.next() == b, "Guangzhou skips same station and missing station");

		index = new PsdRouteIndex(List.of(terminal, sameStation, single), stations);
		gz = PsdRouteIndex.forGuangzhou(index.atPlatform(1), stations, id -> false);
		check(gz.call().route() == terminal && gz.next() == null, "Guangzhou terminal tie");
		index = new PsdRouteIndex(List.of(terminal, single), stations);
		check(index.forLanzhou(1).route() == single, "Lanzhou terminal tie");
		index = new PsdRouteIndex(List.of(single, hidden), stations);
		check(index.atPlatform(1).isEmpty() && index.forLanzhou(1) == null, "no usable service after deletion");
		check(PsdRouteIndex.forGuangzhou(index.atPlatform(1), stations, id -> false) == null, "no stale Guangzhou service");
		System.out.println("PSD route index: transfers, platform selection, loops, terminals and removal passed");
	}

	private static void checkExpressServices() {
		Map<Long, Station> stations = new java.util.HashMap<>();
		for (long i = 1; i <= 8; i++) stations.put(i, new Station(i));
		stations.put(11L, stations.get(1L));
		Route fast = route(1, 14, 1, 2, 4), local = route(2, 14, 1, 2, 3, 4);
		Route arm = route(3, 14, 1, 2, 5, 6), armFast = route(4, 14, 11, 6);
		Route hidden = route(5, 14, 2, 5);
		hidden.isHidden = true;
		var routes = List.of(fast, local, arm, armFast, hidden, route(6, 14, 5, 2, 1),
				route(7, 14, 2, 3, 8), route(8, 3, 1, 3));
		var index = new PsdRouteIndex(routes, stations);
		var codes = StationCodes.load(new CompoundTag());
		StationCodeClient.apply(codes.displaySnapshot());
		var revisions = new PsdDisplayCache.Revisions();
		var maps = new PsdDisplayCache<Route, Set<Long>>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 4,
				r -> index.expressStops(r, stations, PsdDisplayCache::isExpress));
		check(maps.get(local, revisions).isEmpty(), "legacy world must not infer express from skipped stops");
		for (long id : new long[] {1, 4, 5, 6, 7, 8}) codes.setExpress(id, true);
		var restored = StationCodes.load(codes.save(new CompoundTag()));
		StationCodeClient.apply(restored.displaySnapshot());
		var selected = PsdRouteIndex.forGuangzhou(index.atPlatform(2), stations, PsdDisplayCache::isExpress);
		check(selected.call().route() == local && selected.next().id == 3, "lower-ID express keeps local map and next stop");
		check(maps.get(local, revisions).equals(Set.of(1L, 2L, 4L)), "exclude other direction, color and unrelated line");
		check(maps.get(arm, revisions).equals(Set.of(1L, 6L)), "branch express on different platform; ignore hidden train");
		check(BranchTopology.find(local, routes, stations, false, restored::isExpress).editable(), "express is not a third arm");
		check(BranchTopology.find(fast, routes, stations, false, restored::isExpress) == null, "express cannot redefine fork");
		restored.setExpress(1, false);
		StationCodeClient.apply(restored.displaySnapshot());
		check(maps.get(local, revisions).isEmpty(), "changing to local clears cached markers");
		StationCodeClient.apply(null);
		check(maps.get(arm, revisions).isEmpty(), "forget express settings on disconnect");
	}

	private static void checkBranchSelection() {
		var stations = new java.util.HashMap<Long, Station>();
		for (long id = 1; id <= 10; id++) stations.put(id, new Station(id));
		stations.put(11L, stations.get(2L)); // The second platform at the junction is still one stop.
		Route shortArm = route(1, 14, 1, 2, 11, 3, 4), longArm = route(2, 14, 1, 2, 5, 6, 7);
		Route backA = route(4, 14, 4, 3, 11, 1), backB = route(3, 14, 7, 6, 5, 2, 1);
		var routes = List.of(shortArm, longArm, backB, backA);
		var key = new BranchTopology.Key(14, 2, 1, 3, 5);
		for (Route route : routes) for (boolean mirror : List.of(false, true)) {
			var fork = BranchTopology.find(route, routes, stations, mirror);
			check(fork.editable() && fork.key().equals(key), "same fork from both arms, both directions and mirrors");
			check(fork.main(null).terminal() == 7 && fork.main(3L).terminal() == 4, "shorter manual main / reverse destination");
		}
		Route third = route(5, 14, 8, 2, 1);
		check(!BranchTopology.find(shortArm, List.of(longArm, third), stations, false).editable(), "third return arm");
		third.isHidden = true;
		check(BranchTopology.find(shortArm, List.of(longArm, third), stations, false).editable(), "hidden service");
		check(BranchTopology.find(shortArm, List.of(route(8, 14, 1, 2, 4), route(9, 14, 1, 2)), stations, false) == null,
				"skip-stop and short turn");
		var extended = BranchTopology.find(shortArm, List.of(route(6, 14, 1, 2, 5, 6, 7, 9)), stations, true);
		check(extended.key().equals(key) && extended.main(3L).terminal() == 4, "extension preserves preference");
		var codes = StationCodes.load(new CompoundTag());
		StationCodeClient.apply(codes.displaySnapshot());
		var revisions = new PsdDisplayCache.Revisions();
		var branches = new PsdDisplayCache<BranchTopology.Key, Long>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 2, PsdDisplayCache::mainArm);
		var signs = new PsdDisplayCache<BranchTopology.Key, Object>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 2,
				k -> { branches.get(k, revisions); return new Object(); });
		var other = new BranchTopology.Key(14, 2, 1, 3, 9);
		Object automatic = signs.get(key, revisions), unrelated = signs.get(other, revisions);
		codes.setBranch(key, 3L);
		var restored = StationCodes.load(codes.save(new CompoundTag()));
		StationCodeClient.apply(restored.displaySnapshot());
		Object manual = signs.get(key, revisions);
		check(manual != automatic && branches.get(key, revisions) == 3L, "persisted edit refreshes nested cached signs");
		check(signs.get(other, revisions) == unrelated && branches.get(other, revisions) == null, "different junction topology");
		restored.setBranch(key, null);
		StationCodeClient.apply(restored.displaySnapshot());
		check(signs.get(key, revisions) != manual && branches.get(key, revisions) == null, "restoring automatic mode");
		StationCodeClient.apply(null);
		System.out.println("Guangzhou: paired direction, manual arm, third arm, persistence and selective refresh passed");
	}

	private static void checkTokyuTransfers() {
		Station stop = new Station(101), connected = new Station(102), other = new Station(103);
		var services = new ArrayList<Route>();
		String[] names = {"1号线", "02", "市区线|Line 3||快车", "广州地铁4号线", "S1", "机场2号航站楼||5", "6号线支线", "環線"};
		for (int i = 0; i < names.length; i++) {
			Route service = route(i + 1, i + 1, i == 3 ? 2 : 1, 3);
			service.name = names[i];
			services.add(service);
		}
		Route reverse = route(20, 8, 3, 2, 1);
		reverse.name = "8號線";
		services.add(reverse);
		Route hidden = route(21, 9, 1, 2);
		hidden.isHidden = true;
		services.add(hidden);
		var index = new PsdRouteIndex(services, Map.of(1L, stop, 2L, connected, 3L, other));
		var signs = new PsdDisplayCache<Integer, List<TokyuPsdTextureCache.Transfer>>(
				PsdDisplayCache.Scope.NUMBERED_SIGNS, 1,
				color -> TokyuPsdTopRenderer.transfersAt(index, Set.of(connected, stop), color));
		var revisions = new PsdDisplayCache.Revisions();
		var data = new StationCodes();
		data.setLineCode(2, "S1");
		StationCodeClient.apply(data.displaySnapshot());
		var transfers = signs.get(1, revisions);
		check(transfers.stream().map(TokyuPsdTextureCache.Transfer::color).toList().equals(List.of(2, 3, 4, 5, 6, 7, 8)),
				"Tokyu connected station, direction deduplication, hidden and current lines");
		check(transfers.stream().map(TokyuPsdTextureCache.Transfer::code).toList().equals(List.of("S1", "3", "4", "", "", "", "8")),
				"Tokyu numeric names, explicit override and distinct empty markers");
		check(PsdDisplayCache.lineCode(3).isEmpty(), "Tokyu inferred code leaked into other signs");
		data.setLineCode(2, "");
		data.setLineCode(5, "EXP");
		StationCodeClient.apply(data.displaySnapshot());
		var updated = signs.get(1, revisions);
		check(updated.get(0).code().equals("02") && updated.get(3).code().equals("EXP"), "Tokyu edit and removal refresh");
		StationCodeClient.apply(null);
	}

	private static void checkRefresh() {
		var revisions = new PsdDisplayCache.Revisions();
		var network = new PsdDisplayCache<Integer, PsdRouteIndex>(PsdDisplayCache.Scope.ROUTES, 1,
				ignored -> new PsdRouteIndex(List.of(route(1, 11, 1, 2)), Map.of()));
		var ordinary = new PsdDisplayCache<Integer, Object>(1, ignored -> new Object());
		var numbered = new PsdDisplayCache<Integer, Object>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 1, color -> {
			PsdDisplayCache.lineCode(color);
			return new Object();
		});
		var data = new StationCodes();
		revisions.update(1000, true);
		var index = network.get(1, revisions);
		var sign = ordinary.get(1, revisions);
		var code = numbered.get(1, revisions);
		for (int edit = 2; edit <= 101; edit++) {
			data.setLineCode(1, Integer.toString(edit));
			StationCodeClient.apply(data.displaySnapshot());
			revisions.update(1000 + edit * 500L, false);
			check(network.get(1, revisions) == index && ordinary.get(1, revisions) == sign, "code edit rebuilt routes or ordinary sign");
			check(numbered.get(1, revisions) != code, "numbered sign did not refresh");
			code = numbered.get(1, revisions);
		}
		revisions.invalidateSigns();
		check(network.get(1, revisions) == index && ordinary.get(1, revisions) != sign && numbered.get(1, revisions) != code,
				"resource reload must only rebuild signs");
		revisions.update(61000, false);
		check(network.get(1, revisions) != index, "code edits delayed the one-minute fallback");
		index = network.get(1, revisions);
		code = numbered.get(1, revisions);
		data.setLineCode(1, "102");
		StationCodeClient.apply(data.displaySnapshot());
		revisions.update(61001, true);
		check(network.get(1, revisions) != index && numbered.get(1, revisions) != code, "simultaneous YMTR sync and edit");
		index = network.get(1, revisions);
		revisions.update(500, false);
		check(network.get(1, revisions) != index, "clock rollback");
		index = network.get(1, revisions);
		revisions.invalidateRoutes();
		check(network.get(1, revisions) != index, "world reset");
		System.out.println("PSD refresh: 100 code edits without rebuilding routes, reload, fallback, sync and reset passed");
	}

	private static void checkSelectiveRefresh() {
		StationCodeClient.apply(null);
		var codes = StationCodeClient.codes();
		int before = codes.revision();
		var data = new StationCodes();
		StationCodeClient.apply(data.displaySnapshot());
		check(codes.isReady() && codes.revision() == before + 1, "empty initial snapshot");
		var revisions = new PsdDisplayCache.Revisions();
		var stops = new PsdDisplayCache<Integer, Object>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 4, color -> {
			PsdDisplayCache.stationNumber(11, color);
			PsdDisplayCache.lineCode(100 + color);
			return new Object();
		});
		var signs = new PsdDisplayCache<Integer, Object>(PsdDisplayCache.Scope.NUMBERED_SIGNS, 4, color -> {
			PsdDisplayCache.lineCode(color);
			PsdDisplayCache.stationNumber(10, color);
			stops.get(color, revisions);
			return new Object();
		});
		Object cachedStops = stops.get(1, revisions);
		Object a = signs.get(1, revisions), b = signs.get(2, revisions);
		int receipt = codes.receipt();
		CompoundTag same = data.displaySnapshot();
		same.getCompound("power_supplies").putString("1", "overhead");
		same.getCompound("lines").putString("bad", "ignored");
		StationCodeClient.apply(same);
		check(codes.revision() == before + 1 && codes.receipt() != receipt, "unchanged reply acknowledged");
		int line = codes.lineRevision(), station = codes.stationRevision(), power = codes.powerRevision();
		data.setPowerSupply(1, LinePowerSupply.THIRD_RAIL);
		StationCodeClient.apply(data.displaySnapshot());
		check(codes.lineRevision() == line && codes.stationRevision() == station && codes.powerRevision() != power
				&& codes.powerSupply(1) == LinePowerSupply.THIRD_RAIL && signs.get(1, revisions) == a, "power only");
		data.setStationNumber(12, 1, "08");
		StationCodeClient.apply(data.displaySnapshot());
		check(signs.get(1, revisions) == a && signs.get(2, revisions) == b, "unrelated station");
		data.setStationNumber(11, 1, "02");
		StationCodeClient.apply(data.displaySnapshot());
		check(signs.get(1, revisions) != a && stops.get(1, revisions) != cachedStops
				&& signs.get(2, revisions) == b, "station + color through cached stops");
		a = signs.get(1, revisions);
		data.setLineCode(101, "B");
		StationCodeClient.apply(data.displaySnapshot());
		check(signs.get(1, revisions) != a && signs.get(2, revisions) == b, "transfer code");
		a = signs.get(1, revisions);
		data.setStationNumber(11, 1, "");
		StationCodeClient.apply(data.displaySnapshot());
		check(signs.get(1, revisions) != a && codes.stationNumber(11, 1).isEmpty(), "number removed");
		StationCodeClient.apply(null);
		check(!codes.isReady() && codes.powerSupply(1) == LinePowerSupply.DEFAULT, "disconnect");
		System.out.println("PSD snapshots: duplicate, power, station/color, nested stops, transfer and removal passed");
	}

	private static Route route(long id, int color, long... platforms) {
		Route route = new Route(id, TransportMode.TRAIN);
		route.color = color;
		for (long platform : platforms) route.platformIds.add(new Route.RoutePlatform(platform));
		return route;
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
