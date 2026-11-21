package com.kivotosrailway.client;

/** Target texel density for KR-drawn PSD lettering at normal sign sizes. */
final class KrPsdTextureQuality {
	static final int TEXELS_PER_BLOCK = 768;
	static final int MAX_TEXTURE_WIDTH = 4096;
	static final int MAX_TEXTURE_HEIGHT = 1024;

	private KrPsdTextureQuality() {
	}

	static int scale(int artworkWidth, int physicalBlocks) {
		return Math.max(1, (TEXELS_PER_BLOCK * physicalBlocks + artworkWidth - 1) / artworkWidth);
	}
}
