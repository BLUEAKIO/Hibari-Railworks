package dev.hibari.door.number;

import dev.hibari.door.number.DoorNumbering;
import dev.hibari.door.number.DoorNumbers;
import dev.hibari.station.StationCodes;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import net.minecraft.SharedConstants;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.nio.file.Files;
import java.util.List;

/** Checks the retained YMTR-linked line-code storage and color migration. */
public final class RegressionTests {
	private RegressionTests() {
	}

	public static void main(String[] args) throws Exception {
		dev.hibari.testing.LinePowerSupplyRegression.run();
		dev.hibari.client.render.PsdRouteIndexRegression.run();
		dev.hibari.door.EmergencyDoorRegression.run();
		dev.hibari.door.lamp.DoorLampRegression.run();
		dev.hibari.door.HoshinoApgRegression.run();
		dev.hibari.client.render.LanzhouGlassRegression.run();
		dev.hibari.client.render.PsdGlassRowsRegression.run();
		dev.hibari.client.render.PsdRenderRegression.run();
		dev.hibari.client.render.GuangzhouTileBudgetRegression.run();
		PacketRateLimiterRegression.run();
		dev.hibari.door.waist.GuangzhouWaistRegression.run();
		dev.hibari.door.waist.DoorWaistGeometryRegression.run();
		dev.hibari.door.waist.GlassWaistRegression.run();
		final int oldColor = 0x2288CC;
		final int newColor = 0xCC8822;
		final StationCodes codes = new StationCodes();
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
		check(DoorNumbering.labels("A01", 3).equals(List.of("A01", "A02", "A03")),
				"door labels preserve prefix and zero padding");
		check(DoorNumbering.labels("1-09A", 2).equals(List.of("1-09A", "1-10A")),
				"door labels increment their final numeric segment");
		check(DoorNumbering.labels("01", 3, true).equals(List.of("03", "02", "01")),
				"reverse numbering assigns the starting label to the last selected group");
		check(DoorNumbering.labels("A09", 2, true).equals(List.of("A10", "A09")),
				"reverse numbering retains zero padding and prefixes");
		check(DoorNumbering.outsideLabels(1, 4, 4, false, false, 5)
				.equals(List.of("1车4门", "1车3门", "1车2门", "1车1门", "2车4门")),
				"outside labels decrease door numbers and advance car at the boundary");
		check(DoorNumbering.outsideLabels(1, 3, 4, true, true, 3)
				.equals(List.of("2车1门", "1车4门", "1车3门")),
				"outside labels can fill from the last selected group");
		check(DoorNumbering.outsideLabels(1, 5, 4, true, false, 2).isEmpty(),
				"outside labels reject a door number beyond the per-car count");
		check(DoorNumbering.labels("door", 2).isEmpty(), "door labels reject missing numbers");
		check("1".equals(DoorNumbering.guangzhouDisplayNumber("01")),
				"Guangzhou signs remove numeric padding");
		check("G1-A".equals(DoorNumbering.guangzhouDisplayNumber("G001-A")),
				"Guangzhou signs preserve code prefix and suffix");
		check("0".equals(DoorNumbering.guangzhouDisplayNumber("000")),
				"zero code retains one digit");
		final DoorNumbers doorNumbers = new DoorNumbers();
		final BlockPos anchor = new BlockPos(12, 64, -20);
		doorNumbers.setBatchCodes(List.of(anchor), List.of("A01"), List.of("1车4门"));
		check("A01".equals(DoorNumbers.load(doorNumbers.save(new CompoundTag())).get(anchor)),
				"inside code survives world-data serialization");
		check("1车4门".equals(DoorNumbers.load(doorNumbers.save(new CompoundTag())).getOutside(anchor)),
				"outside code survives world-data serialization");
		final CompoundTag oldDoorData = new CompoundTag();
		final CompoundTag oldNumbers = new CompoundTag();
		oldNumbers.putString(Long.toString(anchor.asLong()), "A01");
		oldDoorData.put("numbers", oldNumbers);
		check("A01".equals(DoorNumbers.load(oldDoorData).get(anchor))
					&& DoorNumbers.load(oldDoorData).getOutside(anchor).isEmpty(),
				"old door-number worlds keep inside codes and have no outside code");
		SharedConstants.tryDetectVersion();
		DoorFileRegression.run();
		final var dataDir = Files.createTempDirectory("hibari-door-numbers");
		var snapshot = List.of(new DoorNumberService.Entry(anchor, doorNumbers.get(anchor), doorNumbers.getOutside(anchor)));
		check(doorNumbers.matches(snapshot), "original preview accepted");
		var blocked = Files.createFile(dataDir.resolve("blocked"));
		try {
			doorNumbers.commit(blocked, List.of(anchor), List.of("B01"), List.of(""));
			throw new AssertionError("invalid directory accepted");
		} catch (java.io.IOException expected) {
			check(doorNumbers.matches(snapshot), "failed write preserved both labels");
		}
		doorNumbers.commit(dataDir, List.of(anchor), List.of("B01"), List.of(""));
		check(!doorNumbers.matches(snapshot), "stale preview rejected");
		doorNumbers.commit(dataDir, List.of(anchor), List.of("A01"), List.of(snapshot.get(0).outside()));
		final DimensionDataStorage storage = new DimensionDataStorage(dataDir.toFile(), DataFixers.getDataFixer());
		storage.set(DoorNumbers.DATA_NAME, doorNumbers);
		storage.save();
		final CompoundTag onDisk = storage.readTagFromDisk(DoorNumbers.DATA_NAME,
				//? if <1.18 {
				/*
				SharedConstants.getCurrentVersion().getWorldVersion());
				*/
				//? } else {
				SharedConstants.getCurrentVersion().getDataVersion().getVersion());
				//? }
		check(onDisk != null && "A01".equals(onDisk.getCompound("data").getCompound("numbers")
				.getString(Long.toString(anchor.asLong()))), "door group label is readable from the saved file");
		check("1车4门".equals(onDisk.getCompound("data").getCompound("outside_numbers")
				.getString(Long.toString(anchor.asLong()))), "outside code is readable from the saved file");
		// A blank outside code clears only that side; the following entry must stay aligned.
		BlockPos next = anchor.east(4);
		doorNumbers.setBatchCodes(List.of(anchor, next), List.of("A01", "A02"), List.of("", "2车1门"));
		DoorNumbers reloaded = DoorNumbers.load(doorNumbers.save(new CompoundTag()));
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		try {
			for (var pos : List.of(anchor, next)) {
				new DoorNumberService.Entry(pos, reloaded.get(pos), reloaded.getOutside(pos)).write(buffer);
			}
			check(DoorNumberService.Entry.read(buffer).equals(new DoorNumberService.Entry(anchor, "A01", "")),
					"clearing outside preserves the inside code");
			check(DoorNumberService.Entry.read(buffer).equals(new DoorNumberService.Entry(next, "A02", "2车1门"))
					&& !buffer.isReadable(), "door pair codes survive batched network serialization");
		} finally {
			buffer.release();
		}
		System.out.println("Hibari storage and door-number sync regressions passed");
	}

	private static void check(boolean valid, String message) {
		if (!valid) throw new AssertionError(message);
	}
}
