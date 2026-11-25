package com.kivotosrailway;

import net.minecraft.nbt.CompoundTag;

/** Checks the retained YMTR-linked line-code storage and color migration. */
public final class KrRegressionTests {
	private KrRegressionTests() {
	}

	public static void main(String[] args) {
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
		System.out.println("KR line-code storage regressions passed");
	}

	private static void check(boolean valid, String message) {
		if (!valid) throw new AssertionError(message);
	}
}
