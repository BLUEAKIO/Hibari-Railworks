package dev.hibari.client.render;

import com.mojang.blaze3d.platform.NativeImage;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/** Copies AWT sign pixels to Minecraft's ABGR texture without per-pixel ColorModel lookups. */
final class NativeImageTransfer {
	private NativeImageTransfer() {
	}

	static NativeImage copy(BufferedImage image) {
		return copyRegion(image, 0, image.getWidth(), 0);
	}

	static NativeImage copyRegion(BufferedImage image, int startX, int regionWidth, int startY) {
		final int width = image.getWidth();
		final int height = image.getHeight();
		if (startY < 0 || startY >= height || startX < 0 || regionWidth <= 0 || startX + regionWidth > width) {
			throw new IllegalArgumentException("Invalid image region");
		}
		final int[] pixels;
		if (image.getType() == BufferedImage.TYPE_INT_ARGB
				&& image.getRaster().getDataBuffer() instanceof DataBufferInt data
				&& data.getOffset() == 0 && data.getData().length == width * height) {
			pixels = data.getData();
		} else {
			pixels = image.getRGB(0, 0, width, height, null, 0, width);
		}
		final NativeImage result = new NativeImage(NativeImage.Format.RGBA, regionWidth, height - startY, false);
		try {
			for (int y = startY; y < height; y++) {
				final int row = y * width + startX;
				for (int x = 0; x < regionWidth; x++) {
					final int argb = pixels[row + x];
					result.setPixelRGBA(x, y - startY,
							argb & 0xFF00FF00 | (argb & 0x00FF0000) >>> 16 | (argb & 0x000000FF) << 16);
				}
			}
			return result;
		} catch (RuntimeException | Error exception) {
			result.close();
			throw exception;
		}
	}
}
