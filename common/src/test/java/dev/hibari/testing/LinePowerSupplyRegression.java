package dev.hibari.testing;

import dev.hibari.station.LinePowerSupply;
import dev.hibari.station.StationCodes;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.nio.file.Files;
import java.nio.file.Path;

/** Persistence, old-world defaults and independence from the existing color-based codes. */
public final class LinePowerSupplyRegression {
	private LinePowerSupplyRegression() { }

	public static void run() throws Exception {
		final StationCodes codes = new StationCodes();
		check(LinePowerSupply.DEFAULT == LinePowerSupply.OVERHEAD
				&& codes.powerSupply(100L) == LinePowerSupply.OVERHEAD, "new routes default to overhead catenary");
		check(LinePowerSupply.values().length == 2, "the selector offers only third rail and overhead catenary");
		codes.rememberRouteColor(100L, 0x2288CC);
		codes.rememberRouteColor(200L, 0x2288CC);
		codes.setLineCode(0x2288CC, "G1");
		codes.setStationNumber(300L, 0x2288CC, "02");
		codes.setPowerSupply(100L, LinePowerSupply.THIRD_RAIL);
		codes.setPowerSupply(200L, LinePowerSupply.OVERHEAD);
		codes.moveColor(0x2288CC, 0xCC8822);
		check(codes.powerSupply(100L) == LinePowerSupply.THIRD_RAIL
				&& codes.powerSupply(200L) == LinePowerSupply.OVERHEAD, "same-color routes keep independent supplies after recoloring");
		final CompoundTag saved = codes.save(new CompoundTag());
		final StationCodes reloaded = StationCodes.load(saved);
		check(reloaded.powerSupply(100L) == LinePowerSupply.THIRD_RAIL
				&& reloaded.powerSupply(200L) == LinePowerSupply.OVERHEAD, "both supply types survive serialization");
		check("G1".equals(reloaded.lineCode(0xCC8822))
				&& "02".equals(reloaded.stationNumber(300L, 0xCC8822)), "existing codes and station numbers are retained");
		check("third_rail".equals(codes.displaySnapshot().getCompound("power_supplies").getString("100")),
				"client snapshot contains stable supply IDs");
		reloaded.setPowerSupply(100L, LinePowerSupply.OVERHEAD);
		check(!reloaded.save(new CompoundTag()).getCompound("power_supplies").contains("100")
				&& reloaded.powerSupply(100L) == LinePowerSupply.OVERHEAD
				&& reloaded.powerSupply(200L) == LinePowerSupply.OVERHEAD, "reset clears only the selected route");
		saved.remove("power_supplies");
		final StationCodes oldWorld = StationCodes.load(saved);
		check(oldWorld.powerSupply(100L) == LinePowerSupply.OVERHEAD
				&& "G1".equals(oldWorld.lineCode(0xCC8822)), "old worlds default to overhead while retaining their codes");
		final CompoundTag invalid = new CompoundTag();
		invalid.putString("invalid-route-id", "third_rail");
		invalid.putString("100", "unknown_supply");
		invalid.putString("200", "overhead");
		invalid.putString("300", "unset");
		saved.put("power_supplies", invalid);
		final StationCodes tolerant = StationCodes.load(saved);
		check(tolerant.powerSupply(100L) == LinePowerSupply.OVERHEAD
				&& tolerant.powerSupply(200L) == LinePowerSupply.OVERHEAD, "malformed entries do not block valid data");
		check(tolerant.powerSupply(300L) == LinePowerSupply.OVERHEAD
				&& LinePowerSupply.byId("unset").orElseThrow() == LinePowerSupply.OVERHEAD, "legacy placeholders resolve to overhead");
		check(LinePowerSupply.byId("unknown_supply").isEmpty(), "invalid update identifiers are rejected");
		final long largeId = Long.MAX_VALUE - 5;
		codes.setPowerSupply(largeId, LinePowerSupply.THIRD_RAIL);
		SharedConstants.tryDetectVersion();
		final Path directory = Files.createDirectories(Path.of("line-power-supply-world", "data"));
		final DimensionDataStorage storage = new DimensionDataStorage(directory.toFile(), DataFixers.getDataFixer());
		storage.set("hibarirail_station_codes", codes);
		storage.save();
		final CompoundTag disk = storage.readTagFromDisk("hibarirail_station_codes",
				//? if <1.18 {
				/*
				SharedConstants.getCurrentVersion().getWorldVersion());
				*/
				//? } else {
				SharedConstants.getCurrentVersion().getDataVersion().getVersion());
				//? }
		check(disk != null && StationCodes.load(disk.getCompound("data")).powerSupply(largeId) == LinePowerSupply.THIRD_RAIL,
				"large route IDs and supply choices survive actual disk writes");
		System.out.println("Hibari line power-supply regressions passed");
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
