package dev.hibari.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Shared lamp palette and opaque lit face for platform door signs. */
final class PsdLampTexture {

	static final int LIT_RGB = 0xFFFF00;
	static final int UNLIT_RGB = 0x702500;
	private static ResourceLocation litTexture;

	private PsdLampTexture() {
	}

	/** Called on the render thread; the owning renderer supplies the lamp shape and full-bright light. */
	static ResourceLocation lit() {
		if (litTexture == null) {
			final NativeImage image = new NativeImage(1, 1, false);
			// NativeImage stores ABGR, while AWT and the shared palette use RGB.
			image.setPixelRGBA(0, 0, 0xFF000000 | (LIT_RGB & 0xFF) << 16
					| LIT_RGB & 0xFF00 | (LIT_RGB >>> 16) & 0xFF);
			litTexture = new ResourceLocation("hibarirail", "dynamic/psd_lamp_yellow");
			Minecraft.getInstance().getTextureManager().register(litTexture, new DynamicTexture(image));
		}
		return litTexture;
	}

	static void invalidate() {
		if (litTexture != null) Minecraft.getInstance().getTextureManager().release(litTexture);
		litTexture = null;
	}
}
