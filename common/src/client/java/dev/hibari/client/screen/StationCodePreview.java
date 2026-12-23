package dev.hibari.client.screen;

import dev.hibari.client.StationCodeDisplay;
import dev.hibari.station.StationCodeEdit;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class StationCodePreview {
	private StationCodePreview() { }

	public static void configure(EditBox field, String exampleKey) {
		field.setMaxLength(StationCodeEdit.MAX_LENGTH);
		final String example = Component.translatable(exampleKey).getString();
		field.setResponder(value -> field.setSuggestion(value.isEmpty() ? example : null));
	}

	public static void draw(GuiGraphics graphics, Font font, EditBox field, int left, String label,
			String line, int mouseX, int mouseY) {
		final int width = field.getX() - left - 6;
		final int top = field.getY();
		final StationCodeDisplay code = StationCodeDisplay.parse(line, field.getValue());
		final boolean empty = code.number().isEmpty();
		graphics.drawString(font, font.plainSubstrByWidth(label, width), left, empty ? top + 5 : top, 0xFFFFFF);
		if (!empty) {
			final String pair = code.line().isEmpty() ? code.number() : code.line() + "-" + code.number();
			final String summary = code.conflict()
					? Component.translatable("gui.hibarirail.station_code_override", pair, code.line()).getString()
					: Component.translatable("gui.hibarirail.station_code_preview", pair).getString();
			final String compact = (code.conflict() ? "! " : "") + pair;
			final String preview = font.width(summary) <= width ? summary : compact;
			graphics.drawString(font, font.width(preview) <= width ? preview
					: font.plainSubstrByWidth(preview, width - font.width("…")) + "…",
					left, top + 10, code.conflict() ? 0xFFBB55 : 0x88DDFF);
		}
		if (mouseX >= left && mouseX < field.getX() && mouseY >= top && mouseY < top + 20) {
			final Component hint;
			if (code.conflict()) {
				hint = Component.translatable("gui.hibarirail.station_code_conflict", code.prefix(), code.line(), code.number());
			} else if (empty) {
				hint = Component.translatable("gui.hibarirail.station_code_help");
			} else {
				hint = Component.translatable("gui.hibarirail.station_code_details",
						code.line().isEmpty() ? "—" : code.line(), code.number());
			}
			graphics.renderTooltip(font, font.split(hint, 140), mouseX, mouseY);
		}
	}
}
