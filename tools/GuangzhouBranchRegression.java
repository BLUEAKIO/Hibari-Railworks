package dev.hibari.client.render;

import dev.hibari.station.BranchTopology;
import dev.hibari.client.render.GuangzhouPsdTextureCache;

import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;

/** Checks rendered line pixels for both choices at each fork location. */
public final class GuangzhouBranchRegression {
	private static final int LINE_COLOR = 0x211747;
	private static final int GRAY = 0xAEAEAE;

	private GuangzhouBranchRegression() { }

	public static void main(String[] args) throws Exception {
		final Method compose = GuangzhouPsdTextureCache.class.getDeclaredMethod(
				"compose", GuangzhouPsdTextureCache.SignSpec.class);
		compose.setAccessible(true);
		loadFont("regular", "noto_sans_sc_regular.ttf");
		loadFont("inder", "inder_regular.ttf");
		checkLongNames(compose);
		checkLayout();
		checkTiling(compose);
		checkBlankCap(compose);
		checkTrim();
		final Path output = Path.of("build/guangzhou-branch-regression");
		Files.createDirectories(output);
		for (final boolean rightSide : new boolean[]{false, true}) {
			for (final boolean onBranch : new boolean[]{false, true}) {
				for (final boolean leftward : new boolean[]{false, true}) {
					final String caseName = (rightSide ? "right" : "left")
							+ (onBranch ? "-on-branch" : "-on-main")
							+ (leftward ? "-leftward" : "-rightward");
					final BufferedImage image = (BufferedImage) compose.invoke(null, spec(rightSide, onBranch, leftward));
					checkPixels(image);
					ImageIO.write(image, "png", output.resolve(caseName + ".png").toFile());
					if ((image.getRGB(0, 0) >>> 24) != 0) {
						throw new AssertionError(caseName + ": background is not transparent");
					}
					// Sample from the junction towards the first stop on each path, inside the badge gaps.
					final int junction = rightSide ? 5 : 3;
					final var layout = GuangzhouBranchLayout.of(77, 1778, 9, junction, 6, rightSide);
					final int fork = (int) Math.round(layout.main().get(junction).x());
					checkLine(image, fork + (rightSide ? 30 : -170), fork + (rightSide ? 170 : -30),
							rightSide ? 366 : 514, onBranch, caseName + " main");
					checkLine(image, fork + (rightSide ? 45 : -100), fork + (rightSide ? 100 : -45),
							rightSide ? 514 : 366, !onBranch, caseName + " branch");
					checkVertical(image, fork, 415, 465, !onBranch, caseName + " branch connector");
				}
			}
		}
		System.out.println("Guangzhou fork route styles passed: both paths, fork locations, and directions");
	}

	private static void loadFont(String fieldName, String file) throws Exception {
		final var field = GuangzhouPsdTextureCache.class.getDeclaredField(fieldName);
		field.setAccessible(true);
		try (var font = GuangzhouBranchRegression.class.getResourceAsStream("/assets/hibarirail/font/" + file)) {
			if (font == null) throw new AssertionError("Missing sign font: " + file);
			field.set(null, java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, font));
		}
	}

	private static void checkLongNames(Method compose) throws Exception {
		// Two rows share a small map, with transfer badges below the top row and above the right fork.
		// Compare against the same layout with no lettering. Test with the actual sign fonts.
		for (boolean right : new boolean[]{false, true}) {
			final BufferedImage bare = longNameMap(compose, right, "");
			for (String english : new String[]{"South China Normal University",
					"Wellington International Convention and Exhibition Centre", "InternationalTerminalWithoutSpaces"}) {
				final BufferedImage image = longNameMap(compose, right, english);
				int top = 0, bottom = 0;
				for (int y = 0; y < image.getHeight(); y++) {
					for (int x = 0; x < image.getWidth(); x++) {
						int pixel = bare.getRGB(x, y);
						if (image.getRGB(x, y) == pixel) continue;
						if (y < 480 || (pixel >>> 24) != 0) {
							throw new AssertionError(english + " crossed artwork at " + x + "," + y + ", right=" + right);
						}
						if (y < 732) top++; else bottom++;
					}
				}
				if (top == 0 || bottom == 0) throw new AssertionError("Missing station names on a branch");
			}
		}
	}

	private static BufferedImage longNameMap(Method compose, boolean right, String english) throws Exception {
		final var title = new GuangzhouPsdTextureCache.TextPair("机场北", "Airport North");
		final var transfer = new GuangzhouPsdTextureCache.Transfer("9", new GuangzhouPsdTextureCache.TextPair("9号线", "Line 9"), 0x00A86A);
		final var name = new GuangzhouPsdTextureCache.TextPair(english.isEmpty() ? "" : english.startsWith("South") ? "华师" : "国际会展中心", english);
		final var upper = new GuangzhouPsdTextureCache.Stop(name, "12", true, false, false, List.of(transfer, transfer));
		final var lower = new GuangzhouPsdTextureCache.Stop(name, "12", true, false, false, List.of());
		final var fork = new GuangzhouPsdTextureCache.BranchSpec(Collections.nCopies(9, right ? lower : upper),
				right ? 7 : 5, right, false, title, title);
		return (BufferedImage) compose.invoke(null, new GuangzhouPsdTextureCache.SignSpec(
				GuangzhouPsdTextureCache.Kind.ROUTE, 2, 2, 0, LINE_COLOR, "3", "12", "1",
				new GuangzhouPsdTextureCache.TextPair("3号线", "Line 3"), title, title, GuangzhouPsdTextureCache.TextPair.EMPTY,
				Collections.nCopies(13, right ? upper : lower), false, fork, List.of()));
	}

	private static void checkTiling(Method compose) throws Exception {
		// The same two panels, composed together or on opposite sides of a six-panel seam.
		final var source = spec(true, false, false);
		final BufferedImage together = segment(compose, source, 5, 2);
		for (int i = 0; i < 2; i++) {
			final BufferedImage separate = segment(compose, source, 5 + i, 1);
			for (int x = 0; x < separate.getWidth(); x++) {
				for (int y = 0; y < separate.getHeight(); y++) {
					if (separate.getRGB(x, y) != together.getRGB(i * separate.getWidth() + x, y)) {
						throw new AssertionError("Route changed at tile " + (5 + i) + ": " + x + "," + y);
					}
				}
			}
		}
	}

	private static BufferedImage segment(Method compose, GuangzhouPsdTextureCache.SignSpec s,
			int start, int length) throws Exception {
		return (BufferedImage) compose.invoke(null, new GuangzhouPsdTextureCache.SignSpec(
				s.kind(), length, 7, start, s.lineColor(), s.lineCode(), s.stationCode(), s.platform(),
				s.routeName(), s.destination(), s.current(), s.next(), s.stops(), s.leftward(), s.branch(), s.branchNext()));
	}

	private static void checkLayout() {
		if (!BranchTopology.preferAsMain(17, 99, 13, 1)
				|| BranchTopology.preferAsMain(13, 1, 17, 99)
				|| !BranchTopology.preferAsMain(13, 1, 13, 99)
				|| BranchTopology.preferAsMain(13, 99, 13, 1)) {
			throw new AssertionError("Main selection must be independent of traversal order");
		}
		for (int panels : new int[]{2, 3, 7}) {
			for (int[] counts : new int[][]{{14, 15, 5}, {7, 9, 5}, {7, 5, 9}, {4, 3, 8}, {1, 2, 7},
					{3, 3, 3}, {1, 6, 1}, {1, 1, 1}, {30, 40, 37}}) {
				final int common = counts[0], main = counts[1], arm = counts[2];
				final int last = common + main;
				final double end = panels * 640 - 142;
				final var right = GuangzhouBranchLayout.of(77, end, last + 1, common, arm, true);
				final var left = GuangzhouBranchLayout.of(77, end, last + 1, main, arm, false);
				checkRows(right.main(), left.main(), last + 1, end);
				checkRows(right.branch(), left.branch(), arm, end);
				near(right.main().get(0).x(), 77);
				near(right.main().get(last).x(), end);
				if (arm <= main) {
					for (int i = 0; i < arm; i++) near(right.branch().get(i).x(), right.main().get(common + 1 + i).x());
				} else {
					near(right.branch().get(arm - 1).x(), end);
					final double fork = right.main().get(common).x();
					final double sharedPitch = (fork - 77) / common;
					// Xinhe: seven shared intervals and two arms of five and nine.
					// The last interval (Mali to Xinhe) must not absorb any layout padding.
					if (common == 7 && main == 5 && arm == 9) near(fork, (77 + end) / 2);
					for (int i = 1; i <= common; i++) near(right.main().get(i).x(), 77 + i * sharedPitch);
					for (int i = 1; i <= main; i++) near(right.main().get(common + i).x(), fork + i * (end - fork) / main);
					for (int i = 1; i <= arm; i++) near(right.branch().get(i - 1).x(), fork + i * (end - fork) / arm);
					if (right.main().get(common + 1).x() - fork <= sharedPitch
							|| right.branch().get(0).x() - fork >= sharedPitch) throw new AssertionError("Fork pitches");
				}
			}
		}
	}

	private static void checkRows(List<GuangzhouBranchLayout.Point> right,
			List<GuangzhouBranchLayout.Point> left, int count, double end) {
		if (right.size() != count || left.size() != count) throw new AssertionError("Missing stations");
		for (int i = 0; i < count; i++) {
			var point = right.get(i);
			var mirrored = left.get(count - i - 1);
			near(point.x() + mirrored.x(), 77 + end);
			near(point.scale(), mirrored.scale());
			if (point.scale() <= 0 || point.scale() > 1 || point.x() < 77 - 1e-6 || point.x() > end + 1e-6
					|| i > 0 && right.get(i - 1).x() + 22 * (right.get(i - 1).scale() + point.scale()) >= point.x()) {
				throw new AssertionError("Overlapping or out-of-bounds station " + point);
			}
		}
	}

	private static void near(double actual, double expected) {
		if (!(Math.abs(actual - expected) < 1e-6)) throw new AssertionError(actual + " != " + expected);
	}

	private static void checkTrim() {
		BufferedImage image = new BufferedImage(1280, 1280, BufferedImage.TYPE_INT_ARGB);
		for (int first : new int[]{463, 391, 140, 1, 0}) {
			image.setRGB(1279, first, 0x01000000);
			if (GuangzhouPsdTextureCache.transparentTop(image) != Math.max(0, first - 1)) {
				throw new AssertionError("Clipped antialiased edge at " + first);
			}
			checkPixels(image);
		}
	}

	private static void checkPixels(BufferedImage image) {
		int trim = GuangzhouPsdTextureCache.transparentTop(image);
		int height = image.getHeight() - trim;
		var tile = new GuangzhouPsdTextureCache.Tile(null, height);
		for (int y = 0; y < trim; y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if (image.getRGB(x, y) >>> 24 != 0) throw new AssertionError("Lost sign pixel");
			}
		}
		for (int y = trim; y < image.getHeight(); y++) {
			double v = (y - trim + 0.5) / height;
			double mapped = tile.top() + (v - tile.v()) * (1 - tile.top()) / (1 - tile.v());
			if (Math.abs(mapped * 1280 - (y + 0.5)) > 0.001) throw new AssertionError("Moved sign row " + y);
		}
	}

	private static void checkBlankCap(Method compose) throws Exception {
		for (int rgb : new int[]{LINE_COLOR, 0x00B884}) {
			BufferedImage tile = (BufferedImage) compose.invoke(null, GuangzhouPsdTextureCache.SignSpec.blank(rgb));
			checkPixels(tile);
			if (tile.getWidth() != 1 || tile.getHeight() != 1280) throw new AssertionError("Blank cap size");
			for (int y = 0; y < tile.getHeight(); y++) {
				// Original 2x artwork: 5-unit divider centred at 234, 31-unit bottom band.
				int expected = y >= 1218 ? 0xFF000000 | rgb : y >= 463 && y < 473 ? 0xFF000000 : 0;
				if (tile.getRGB(0, y) != expected) throw new AssertionError("Blank cap row " + y);
			}
		}
	}

	private static GuangzhouPsdTextureCache.SignSpec spec(
			boolean rightSide, boolean onBranch, boolean leftward) {
		final List<GuangzhouPsdTextureCache.Stop> main = new ArrayList<>();
		final List<GuangzhouPsdTextureCache.Stop> branch = new ArrayList<>();
		for (int i = 0; i < 9; i++) {
			final boolean exclusive = rightSide ? i > 5 : i < 3;
			main.add(new GuangzhouPsdTextureCache.Stop(
					new GuangzhouPsdTextureCache.TextPair("主线" + i, "Main " + i),
					String.format("%02d", i + 1), !onBranch && i == (rightSide ? 7 : 1),
					false, false, List.of(), onBranch && exclusive));
		}
		for (int i = 0; i < 6; i++) {
			branch.add(new GuangzhouPsdTextureCache.Stop(
					new GuangzhouPsdTextureCache.TextPair("支线" + i, "Branch " + i),
					String.format("%02d", i + 1), onBranch && i == 2,
					false, false, List.of(), !onBranch));
		}
		if (leftward) {
			Collections.reverse(main);
			Collections.reverse(branch);
		}
		final GuangzhouPsdTextureCache.BranchSpec fork = new GuangzhouPsdTextureCache.BranchSpec(
				branch, rightSide ? 5 : 3, rightSide, false,
				new GuangzhouPsdTextureCache.TextPair("主线终点", "Main Terminus"),
				new GuangzhouPsdTextureCache.TextPair("支线终点", "Branch Terminus"));
		return new GuangzhouPsdTextureCache.SignSpec(
				GuangzhouPsdTextureCache.Kind.ROUTE, 3, 3, 0, LINE_COLOR, "21", "04", "2",
				new GuangzhouPsdTextureCache.TextPair("21号线", "Line 21"),
				fork.mainDestination(), new GuangzhouPsdTextureCache.TextPair("测试站", "Test"),
				GuangzhouPsdTextureCache.TextPair.EMPTY, main, leftward, fork, List.of());
	}

	private static void checkLine(BufferedImage image, int from, int to, int y,
			boolean expectGray, String label) {
		int grayPixels = 0;
		int routePixels = 0;
		for (int x = from; x < to; x++) {
			final int rgb = image.getRGB(x * 2, y * 2) & 0xFFFFFF;
			if (rgb == GRAY) grayPixels++;
			if (rgb == LINE_COLOR) routePixels++;
		}
		assertColors(grayPixels, routePixels, to - from, expectGray, label);
	}

	private static void checkVertical(BufferedImage image, int x, int from, int to,
			boolean expectGray, String label) {
		int grayPixels = 0;
		int routePixels = 0;
		for (int y = from; y < to; y++) {
			final int rgb = image.getRGB(x * 2, y * 2) & 0xFFFFFF;
			if (rgb == GRAY) grayPixels++;
			if (rgb == LINE_COLOR) routePixels++;
		}
		assertColors(grayPixels, routePixels, to - from, expectGray, label);
	}

	private static void assertColors(int grayPixels, int routePixels, int length,
			boolean expectGray, String label) {
		if (expectGray ? grayPixels == 0 || routePixels != 0
				|| grayPixels >= length * 0.8 : routePixels == 0 || grayPixels != 0) {
			throw new AssertionError(label + ": expected " + (expectGray ? "gray dotted" : "route color")
					+ ", gray=" + grayPixels + ", route=" + routePixels);
		}
	}
}
