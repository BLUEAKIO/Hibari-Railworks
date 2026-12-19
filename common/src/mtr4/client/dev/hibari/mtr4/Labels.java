package dev.hibari.mtr4;

import net.minecraft.network.chat.Component;
import org.mtr.mapping.mapper.GraphicsHolder;

public final class Labels {
	private Labels() {}
	public static void draw(GraphicsHolder g, Component text, int x, int y, int color) {
		draw(g, text.getString(), x, y, color);
	}
	public static void draw(GraphicsHolder g, String text, int x, int y, int color) {
		g.drawText(text, x, y, color, true, 0xF000F0);
	}
}
