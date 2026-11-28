package com.kivotosrailway;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.SharedConstants;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.nio.file.Files;
import java.util.List;

/** Checks the retained YMTR-linked line-code storage and color migration. */
public final class KrRegressionTests {
	private KrRegressionTests() {
	}

	public static void main(String[] args) throws Exception {
		final int oldColor = 0x2288CC;
		final int newColor = 0xCC8822;
		final KrStationCodes codes = new KrStationCodes();
		codes.setLineCode(oldColor, "A1");
		codes.setStationNumber(101L, oldColor, "01");
		codes.rememberRouteColor(501L, oldColor);
		codes.moveColor(oldColor, newColor);
		codes.rememberRouteColor(501L, newColor);
		check("A1".equals(codes.lineCode(newColor)), "line code follows route color");
		check("01".equals(codes.stationNumber(101L, newColor)), "station number follows route color");
		check(codes.previousRouteColor(501L) == newColor, "route color is remembered");
		final CompoundTag saved = codes.save(new CompoundTag());
		check("A1".equals(saved.getCompound("lines").getString(Integer.toString(newColor))),
				"line code remains in the saved data");
		check("01".equals(saved.getCompound("stations").getCompound("101").getString(Integer.toString(newColor))),
				"station number remains in the saved data");
		check(KrDoorNumbering.labels("A01", 3).equals(List.of("A01", "A02", "A03")),
				"door labels preserve prefix and zero padding");
		check(KrDoorNumbering.labels("1-09A", 2).equals(List.of("1-09A", "1-10A")),
				"door labels increment their final numeric segment");
		check(KrDoorNumbering.labels("door", 2).isEmpty(), "door labels reject missing numbers");
		final KrDoorNumbers doorNumbers = new KrDoorNumbers();
		final BlockPos anchor = new BlockPos(12, 64, -20);
		doorNumbers.setBatch(List.of(anchor), List.of("A01"));
		check("A01".equals(KrDoorNumbers.load(doorNumbers.save(new CompoundTag())).get(anchor)),
				"door group label survives world-data serialization");
		SharedConstants.tryDetectVersion();
		final var dataDir = Files.createTempDirectory("kr-door-numbers");
		final DimensionDataStorage storage = new DimensionDataStorage(dataDir.toFile(), DataFixers.getDataFixer());
		storage.set(KrDoorNumbers.DATA_NAME, doorNumbers);
		storage.save();
		final CompoundTag onDisk = storage.readTagFromDisk(KrDoorNumbers.DATA_NAME,
				SharedConstants.getCurrentVersion().getDataVersion().getVersion());
		check(onDisk != null && "A01".equals(onDisk.getCompound("data").getCompound("numbers")
				.getString(Long.toString(anchor.asLong()))), "door group label is readable from the saved file");
		System.out.println("KR storage regressions passed");
	}

	private static void check(boolean valid, String message) {
		if (!valid) throw new AssertionError(message);
	}
}
