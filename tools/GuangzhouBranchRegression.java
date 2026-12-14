package dev.hibari.client.render;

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
		final Path output = Path.of("build/guangzhou-branch-regression");
		Files.createDirectories(output);
		for (final boolean rightSide : new boolean[]{false, true}) {
			for (final boolean onBranch : new boolean[]{false, true}) {
				for (final boolean leftward : new boolean[]{false, true}) {
					final String caseName = (rightSide ? "right" : "left")
							+ (onBranch ? "-on-branch" : "-on-main")
							+ (leftward ? "-leftward" : "-rightward");
					final BufferedImage image = (BufferedImage) compose.invoke(null, spec(rightSide, onBranch, leftward));
					ImageIO.write(image, "png", output.resolve(caseName + ".png").toFile());
					if ((image.getRGB(0, 0) >>> 24) != 0) {
						throw new AssertionError(caseName + ": background is not transparent");
					}
					if (rightSide) {
						checkLine(image, 1180, 1300, 366, onBranch, caseName + " upper main");
						checkLine(image, 1260, 1300, 514, !onBranch, caseName + " lower branch");
						checkVertical(image, 1140, 390, 465, !onBranch, caseName + " branch connector");
					} else {
						checkLine(image, 545, 675, 514, onBranch, caseName + " lower main");
						checkLine(image, 325, 370, 366, !onBranch, caseName + " upper branch");
						checkVertical(image, 715, 420, 480, !onBranch, caseName + " branch connector");
					}
				}
			}
		}
		System.out.println("Guangzhou fork route styles passed: both paths, fork locations, and directions");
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
