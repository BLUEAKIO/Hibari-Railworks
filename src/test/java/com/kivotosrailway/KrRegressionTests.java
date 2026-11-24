package com.kivotosrailway;

import mtr.data.DataCache;
import mtr.data.Platform;
import mtr.data.Route;
import mtr.data.Station;
import mtr.data.TransportMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Small deterministic regressions run by the krRegressionTest Gradle task. */
public final class KrRegressionTests {
	private KrRegressionTests() {
	}

	public static void main(String[] args) throws Exception {
		doorOpeningPriority();
		serviceStopSelection();
		configurationSnapshotRoundTrip();
		lineCodeAnchorMigration();
		lineCodeCollisionDetection();
		worldDataFiles();
		System.out.println("KR door, service resolver and configuration snapshot regressions passed");
	}

	private static CompoundTag config(String code) {
		final KrStationCodes codes = new KrStationCodes();
		codes.setLineCode(0x56FF02, code);
		final CompoundTag data = new CompoundTag();
		data.putInt("schema_version", 1);
		data.put("station_codes", codes.save(new CompoundTag()));
		data.put("psd_display", new KrPsdDisplayData().save(new CompoundTag()));
		return data;
	}

	private static void lineCodeCollisionDetection() {
		final var assignments = List.of(
				new KrLineCodeCollision.Assignment(1L, 0x112233, "L1"),
				new KrLineCodeCollision.Assignment(2L, 0x112233, "l1"),
				new KrLineCodeCollision.Assignment(3L, 0x445566, " L1 "));
		check(KrLineCodeCollision.find(assignments, List.of(1L, 2L), "l1").stream()
				.map(KrLineCodeCollision.Assignment::routeId).toList().equals(List.of(3L)),
				"a different line sharing the official code is reported");
		check(KrLineCodeCollision.find(assignments, List.of(1L, 2L, 3L), "L1").isEmpty(),
				"routes edited together are not reported as collisions");
		check(KrLineCodeCollision.find(assignments, List.of(1L), "  ").isEmpty(),
				"a temporary blank code does not collide");
		final KrStationCodes oldRecord = new KrStationCodes();
		oldRecord.setLineCode(0x112233, "OLD");
		oldRecord.setLineCode(0x112233, "");
		check(oldRecord.hasLineRecord(" old "),
				"an unbound saved code still requires collision confirmation");
	}

	private static void worldDataFiles() throws Exception {
		final Path root = Files.createTempDirectory("kr-world-data-test-");
		try {
			final Path overworld = KrWorldDataStore.fileFor(root, new ResourceLocation("minecraft", "overworld"));
			final Path nether = KrWorldDataStore.fileFor(root, new ResourceLocation("minecraft", "the_nether"));
			KrWorldDataStore.writeTag(overworld, config("OLD"));
			KrWorldDataStore.writeTag(nether, config("NETHER"));
			check("OLD".equals(KrStationCodes.load(KrWorldDataStore.readConfig(overworld)
					.getCompound("station_codes")).lineCode(0x56FF02)), "independent file survives reload");
			final CompoundTag unsupported = config("BAD");
			unsupported.putInt("schema_version", 2);
			KrWorldDataStore.writeTag(overworld, unsupported);
			expectIOException(() -> KrWorldDataStore.readConfig(overworld), "future schema is rejected");
			KrWorldDataStore.writeTag(overworld, config("OLD"));

			final CompoundTag journal = new CompoundTag();
			journal.putInt("version", 1);
			final ListTag dimensions = new ListTag();
			for (final String id : List.of("minecraft:overworld", "minecraft:the_nether")) {
				final CompoundTag entry = new CompoundTag();
				entry.putString("id", id);
				entry.put("config", config(id.endsWith("overworld") ? "OLD" : "NETHER"));
				dimensions.add(entry);
			}
			journal.put("dimensions", dimensions);
			KrWorldDataStore.writeTag(root.resolve("restore.pending"), journal);
			KrWorldDataStore.writeTag(overworld, config("NEW"));
			KrWorldDataStore.recoverPending(root);
			check(!Files.exists(root.resolve("restore.pending")), "recovery clears completed journal");
			check("OLD".equals(KrStationCodes.load(KrWorldDataStore.readConfig(overworld)
					.getCompound("station_codes")).lineCode(0x56FF02)), "interrupted restore rolls back first dimension");
			check("NETHER".equals(KrStationCodes.load(KrWorldDataStore.readConfig(nether)
					.getCompound("station_codes")).lineCode(0x56FF02)), "interrupted restore keeps second dimension");

			final CompoundTag malformed = journal.copy();
			malformed.getList("dimensions", 10).getCompound(1).putString("id", "minecraft:overworld");
			KrWorldDataStore.writeTag(root.resolve("restore.pending"), malformed);
			expectIOException(() -> KrWorldDataStore.recoverPending(root), "duplicate dimension journal is rejected");
			check("OLD".equals(KrStationCodes.load(KrWorldDataStore.readConfig(overworld)
					.getCompound("station_codes")).lineCode(0x56FF02)), "bad journal does not overwrite data");
		} finally {
			try (var paths = Files.walk(root)) {
				for (final Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
			}
		}
	}

	private static void expectIOException(IoAction action, String message) throws Exception {
		try {
			action.run();
			throw new AssertionError(message);
		} catch (IOException expected) {
			// Rejection is the expected result.
		}
	}

	@FunctionalInterface
	private interface IoAction { void run() throws Exception; }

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
				KrPsdDisplayStyle.LANZHOU, 101, 201, Direction.NORTH);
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

	private static void lineCodeAnchorMigration() {
		final int oldColor = 0x2288CC;
		final int newColor = 0xCC8822;
		final CompoundTag old = new CompoundTag();
		final CompoundTag lines = new CompoundTag();
		lines.putString(Integer.toString(oldColor), "A1");
		old.put("lines", lines);
		final CompoundTag textColors = new CompoundTag();
		textColors.putInt(Integer.toString(oldColor), KrStationCodes.TEXT_COLOR_BLACK);
		old.put("line_text_colors", textColors);
		final CompoundTag station = new CompoundTag();
		station.putString(Integer.toString(oldColor), "A1-01");
		final CompoundTag stations = new CompoundTag();
		stations.put("101", station);
		old.put("stations", stations);
		final KrStationCodes codes = new KrStationCodes();
		codes.replaceFrom(old);
		check(codes.save(new CompoundTag()).contains("line_records"), "old color data gains code records");
		codes.moveColor(oldColor, newColor);
		check("A1".equals(codes.lineCode(newColor)), "code survives route recolor");
		check("A1-01".equals(codes.stationNumber(101, newColor)), "station number follows code after recolor");
		codes.setLineCode(newColor, "B2");
		check("A1-01".equals(codes.stationNumber(101, newColor)), "station number follows code rename");
		codes.bindRouteCode(501, "B2");
		codes.moveColor(newColor, 0x44BB66);
		check("B2".equals(codes.lineCode(501, 0x44BB66)), "route keeps official code after recolor");
		check("A1-01".equals(codes.stationNumber(101, 501, 0x44BB66)),
				"route resolves its station number through the code");
		codes.setImportMtrLineInfo(false);
		equal(1, (int) codes.settingsRevision(), "setting revision advances once");
		codes.setImportMtrLineInfo(false);
		equal(1, (int) codes.settingsRevision(), "unchanged setting keeps revision");
		final KrStationCodes reloaded = new KrStationCodes();
		reloaded.replaceFrom(codes.save(new CompoundTag()));
		check(!reloaded.importMtrLineInfo(), "world import setting survives save and restore");
		check("A1-01".equals(reloaded.stationNumber(101, 501, 0x44BB66)), "code record survives reload");
		final KrStationCodes sameColor = new KrStationCodes();
		sameColor.setStationNumber(101, oldColor, "TEMP-01");
		sameColor.assignCodeToRoutes(List.of(1L), oldColor, "", "A1", List.of(101L));
		sameColor.assignCodeToRoutes(List.of(2L), oldColor, "", "B2", List.of(101L));
		sameColor.setStationNumber(101, 1L, oldColor, "A1-01");
		sameColor.setStationNumber(101, 2L, oldColor, "B2-01");
		check("A1-01".equals(sameColor.stationNumber(101, 1L, oldColor)), "first same-color route uses its code");
		check("B2-01".equals(sameColor.stationNumber(101, 2L, oldColor)), "second same-color route stays separate");
		final KrStationCodes sameColorReloaded = new KrStationCodes();
		sameColorReloaded.replaceFrom(sameColor.save(new CompoundTag()));
		check("A1-01".equals(sameColorReloaded.stationNumber(101, 1L, oldColor))
				&& "B2-01".equals(sameColorReloaded.stationNumber(101, 2L, oldColor)),
				"same-color code bindings survive reload");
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
