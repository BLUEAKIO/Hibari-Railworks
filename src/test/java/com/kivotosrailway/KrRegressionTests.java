package com.kivotosrailway;

import mtr.data.DataCache;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;
import mtr.data.TransportMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Small deterministic regressions run by the krRegressionTest Gradle task. */
public final class KrRegressionTests {
	private KrRegressionTests() {
	}

	public static void main(String[] args) {
		doorOpeningPriority();
		serviceStopSelection();
		configurationSnapshotRoundTrip();
		System.out.println("KR door, service resolver and configuration snapshot regressions passed");
	}

	private static void configurationSnapshotRoundTrip() {
		final KrStationCodes originalCodes = new KrStationCodes();
		originalCodes.setLineCode(0x56FF02, "K");
		originalCodes.setLineTextColor(0x56FF02, KrStationCodes.TEXT_COLOR_BLACK);
		originalCodes.setStationNumber(101, 0x56FF02, "02");
		originalCodes.setRouteServiceName(501, "Express");
		final KrStationCodes restoredCodes = new KrStationCodes();
		restoredCodes.replaceFrom(originalCodes.save(new CompoundTag()));
		check("K".equals(restoredCodes.lineCode(0x56FF02)), "line code survives restore");
		equal(KrStationCodes.TEXT_COLOR_BLACK, restoredCodes.lineTextColor(0x56FF02), "text color survives restore");
		check("02".equals(restoredCodes.stationNumber(101, 0x56FF02)), "station number survives restore");
		check("Express".equals(restoredCodes.routeServiceName(501)), "service name survives restore");
		restoredCodes.replaceFrom(new KrStationCodes().save(new CompoundTag()));
		check(restoredCodes.lineCode(0x56FF02).isEmpty(), "empty backup clears old line code");

		final KrPsdDisplayData.Scope scope = new KrPsdDisplayData.Scope(
				KrPsdDisplayStyle.TOKYU, 101, 201, Direction.NORTH);
		final KrPsdDisplayData.GroupScope group = new KrPsdDisplayData.GroupScope(scope,
				new KrPsdDoorGroup.Range(new BlockPos(0, 64, 0), new BlockPos(2, 64, 0)));
		final KrPsdDisplayData originalDisplay = new KrPsdDisplayData();
		originalDisplay.set(scope, true, List.of(501L, 502L));
		originalDisplay.setGroup(group, true, List.of(502L), Map.of());
		final KrPsdDisplayData restoredDisplay = new KrPsdDisplayData();
		restoredDisplay.replaceFrom(originalDisplay.snapshot());
		check(restoredDisplay.get(scope).routeIds().equals(List.of(501L, 502L)), "ordered platform routes survive restore");
		check(restoredDisplay.getGroup(group).routeIds().equals(List.of(502L)), "group override survives restore");
		restoredDisplay.replaceFrom(new KrPsdDisplayData().snapshot());
		check(restoredDisplay.entries().isEmpty() && restoredDisplay.groupEntries().isEmpty(),
				"empty backup clears old display settings");
	}

	private static void doorOpeningPriority() {
		final KrDoorOpeningState door = new KrDoorOpeningState(100);
		equal(35, door.acceptExternalOpen(35), "train opening");
		check(door.setRedstoneOpen(true), "redstone must change state");
		equal(100, door.acceptExternalOpen(0), "redstone must override close command");
		check(!door.setRedstoneOpen(true), "repeated power must not change state");
		check(door.setRedstoneOpen(false), "power loss must change state");
		equal(0, door.getOpenValue(), "power loss closes door");
		equal(45, door.acceptExternalOpen(45), "external command resumes control");
		equal(0, door.acceptExternalOpen(-20), "negative opening clamps");
		equal(100, door.acceptExternalOpen(200), "opening above maximum clamps");
		door.restore(true, -10);
		equal(100, door.acceptExternalOpen(0), "restored powered door resists a close command");
		door.setRedstoneOpen(false);
		equal(0, door.getOpenValue(), "restored power loss closes door");
	}

	private static void serviceStopSelection() {
		final DataCache cache = cache(1, 2, 3, 4);
		final Route route = route(1, 2, 3, 4);
		route.platformIds.get(1).stopWithoutOpeningDoors = true;
		final KrPsdServiceResolver.ResolvedService service = KrPsdServiceResolver.resolve(route, 1, cache);
		check(service != null, "boarding service must resolve");
		equal(3, service.nextStop().platformId(), "skip-stop next station");
		equal(4, service.terminalStop().platformId(), "service terminal");
		equal(2, service.remainingStops().size(), "remaining boardable stops");

		final Route circular = route(1, 2, 3, 1);
		equal(0, KrPsdServiceResolver.boardingIndex(circular, 1, cache), "circular terminal is not a departure");
		final Route ambiguous = route(1, 2, 1, 3);
		equal(-1, KrPsdServiceResolver.boardingIndex(ambiguous, 1, cache), "two departures are ambiguous");
		final Route express = route(1, 2, 3, 4);
		express.platformIds.get(1).stopWithoutOpeningDoors = true;
		express.platformIds.get(2).stopWithoutOpeningDoors = true;
		final KrPsdServiceResolver.ResolvedService expressService = KrPsdServiceResolver.resolve(express, 1, cache);
		check(expressService != null, "express service must resolve independently");
		equal(4, expressService.nextStop().platformId(), "express next stop");
		equal(1, expressService.remainingStops().size(), "express stop list");
		express.isHidden = true;
		check(KrPsdServiceResolver.resolve(express, 1, cache) == null, "hidden service cannot board");
	}

	private static DataCache cache(long... ids) {
		final DataCache cache = new DataCache(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());
		for (final long id : ids) {
			cache.platformIdMap.put(id, new Platform(id, TransportMode.TRAIN, BlockPos.ZERO, BlockPos.ZERO));
			final Station station = new Station(id + 100);
			station.name = "Station " + id;
			cache.platformIdToStation.put(id, station);
		}
		return cache;
	}

	private static Route route(long... ids) {
		final Route route = new Route(TransportMode.TRAIN);
		for (final long id : ids) route.platformIds.add(new Route.RoutePlatform(id));
		return route;
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}

	private static void equal(long expected, long actual, String message) {
		if (expected != actual) throw new AssertionError(message + ": expected " + expected + ", got " + actual);
	}
}
