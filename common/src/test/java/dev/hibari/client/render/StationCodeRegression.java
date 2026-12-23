package dev.hibari.client.render;

import dev.hibari.client.StationCodeDisplay;
import dev.hibari.client.network.StationCodeClient;
import dev.hibari.station.StationCodes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

public final class StationCodeRegression {
	private static final int COLOR = 0xBA0012;

	public static void main(String[] args) throws Exception {
		checkCode("04", "01", "04", "01", false);
		checkCode("", "ME-09", "ME", "09", false);
		checkCode("", " 04 ｜ 001 ", "04", "001", false);
		checkCode("", "0401", "", "0401", false);
		checkCode("", "01", "", "01", false);
		checkCode("04", "", "04", "", false);
		checkCode("", "", "", "", false);
		checkCode("ME", "old-ME-09", "ME", "09", false);
		for (String value : List.of("04|", "|01", "04||01", "04|01｜02")) checkCode("", value, "", value, false);
		for (String value : List.of("04|01", "04｜01", "04-01")) {
			checkCode("", value, "04", "01", false);
			checkCode("04", value, "04", "01", false);
			checkCode("05", value, "05", "01", true);
		}
		legacyWorld();
		checkBadges(TokyuPsdTextureCache.class, "heavy", "source_han_sans_cn_heavy.otf", "badge");
		checkBadges(GuangzhouPsdTextureCache.class, "regular", "noto_sans_sc_regular.ttf", "drawStationBadge");
		System.out.println("Hibari station codes: legacy NBT, client snapshot and both badge layouts passed");
	}

	private static void checkCode(String line, String raw, String expectedLine, String number, boolean conflict) {
		var code = StationCodeDisplay.parse(line, raw);
		check(code.line().equals(expectedLine) && code.number().equals(number) && code.conflict() == conflict,
				"Unexpected display for [" + line + ", " + raw + "]: " + code);
	}

	private static void legacyWorld() throws Exception {
		var data = new CompoundTag();
		var lines = new CompoundTag();
		lines.putString("2", "ME");
		data.put("lines", lines);
		var stations = new CompoundTag();
		var first = new CompoundTag();
		first.putString(Integer.toString(COLOR), "04|01");
		first.putString("2", "ME-09");
		stations.put("101", first);
		var next = new CompoundTag();
		next.putString(Integer.toString(COLOR), "07｜002");
		stations.put("102", next);
		data.put("stations", stations);
		var root = new CompoundTag();
		root.put("data", data);
		var file = new File("legacy-station-code-fixture.dat");
		NbtIo.writeCompressed(root, file);
		var codes = StationCodes.load(NbtIo.readCompressed(file).getCompound("data"));
		StationCodeClient.apply(codes.displaySnapshot());
		checkCode(PsdDisplayCache.lineCode(COLOR), PsdDisplayCache.stationNumber(101, COLOR), "04", "01", false);
		checkCode(PsdDisplayCache.lineCode(COLOR), PsdDisplayCache.stationNumber(102, COLOR), "07", "002", false);
		checkCode(PsdDisplayCache.lineCode(2), PsdDisplayCache.stationNumber(101, 2), "ME", "09", false);
		check(!codes.isDirty() && StationCodeClient.lineCode(COLOR).isEmpty(), "Reading a code modified the shared line");
		check(StationCodeClient.stationNumber(101, COLOR).equals("04|01"), "Editor lost the original value");
		codes.setLineCode(COLOR, "05");
		StationCodeClient.apply(codes.displaySnapshot());
		checkCode(PsdDisplayCache.lineCode(COLOR), PsdDisplayCache.stationNumber(101, COLOR), "05", "01", true);
		codes.setLineCode(COLOR, "");
		root.put("data", codes.save(new CompoundTag()));
		NbtIo.writeCompressed(root, file);
		var saved = NbtIo.readCompressed(file).getCompound("data");
		check(lines.equals(saved.getCompound("lines")) && stations.equals(saved.getCompound("stations")),
				"Saving the old world rewrote the original fields");
		StationCodeClient.apply(StationCodes.load(saved).displaySnapshot());
		checkCode(PsdDisplayCache.lineCode(COLOR), PsdDisplayCache.stationNumber(101, COLOR), "04", "01", false);
		StationCodeClient.apply(null);
	}

	private static void checkBadges(Class<?> cache, String field, String font, String method) throws Exception {
		var face = cache.getDeclaredField(field);
		face.setAccessible(true);
		try (var stream = cache.getResourceAsStream("/assets/hibarirail/font/" + font)) {
			face.set(null, Font.createFont(Font.TRUETYPE_FONT, stream));
		}
		var draw = Arrays.stream(cache.getDeclaredMethods()).filter(candidate -> candidate.getName().equals(method))
				.findFirst().orElseThrow();
		draw.setAccessible(true);
		int[] separate = badge(draw, "04", "01");
		int[] manual = badge(draw, "05", "01");
		check(!Arrays.equals(separate, manual) && !Arrays.equals(separate, badge(draw, "04", "02")), "Missing text: " + method);
		for (String value : List.of("04|01", "04｜01", "04-01")) {
			check(Arrays.equals(separate, badge(draw, "", value)), "Combined code: " + method + value);
			check(Arrays.equals(manual, badge(draw, "05", value)), "Manual override: " + method + value);
		}
	}

	private static int[] badge(Method draw, String line, String number) throws Exception {
		var image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try {
			if (draw.getDeclaringClass() == TokyuPsdTextureCache.class) {
				draw.invoke(null, graphics, line, number, 2, 2, 38, new Color(COLOR));
			} else {
				draw.invoke(null, graphics, line, number, 2D, 2D, 38D, 20D, new Color(COLOR));
			}
		} finally {
			graphics.dispose();
		}
		return image.getRGB(0, 0, 80, 80, null, 0, 80);
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
