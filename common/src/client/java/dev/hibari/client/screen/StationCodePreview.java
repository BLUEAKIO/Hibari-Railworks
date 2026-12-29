package dev.hibari.client.screen;

import dev.hibari.client.StationCodeDisplay;
import dev.hibari.station.StationCodeEdit;
import net.minecraft.client.gui.Font;
//? if <1.20 {
/*
import com.mojang.blaze3d.vertex.PoseStack;
*/
//? } else {
import net.minecraft.client.gui.GuiGraphics;
//? }
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public final class StationCodePreview {
	private StationCodePreview() { }

	public static void configure(EditBox field, String exampleKey) {
		field.setMaxLength(StationCodeEdit.MAX_LENGTH);
		//? if <1.19 {
		/*
		final String example = new net.minecraft.network.chat.TranslatableComponent(exampleKey).getString();
		*/
		//? } else {
		final String example = Component.translatable(exampleKey).getString();
		//? }
		field.setResponder(value -> field.setSuggestion(value.isEmpty() ? example : null));
	}

	//? if <1.20 {
	/*
	public static void draw(PoseStack graphics, Font font, EditBox field, int left, String label,
	*/
	//? } else {
	public static void draw(GuiGraphics graphics, Font font, EditBox field, int left, String label,
	//? }
			String line, int mouseX, int mouseY) {
		//? if <1.19 {
		/*
		final int width = field.x - left - 6;
		final int top = field.y;
		*/
		//? } else {
		final int width = field.getX() - left - 6;
		final int top = field.getY();
		//? }
		final StationCodeDisplay code = StationCodeDisplay.parse(line, field.getValue());
		final boolean empty = code.number().isEmpty();
		//? if <1.19 {
		/*
		font.draw(graphics, font.plainSubstrByWidth(label, width), left, empty ? top + 5 : top, 0xFFFFFF);
		*/
		//? } else if 1.19.4 {
		/*
		net.minecraft.client.gui.GuiComponent.drawString(graphics, font, font.plainSubstrByWidth(label, width), left, empty ? top + 5 : top, 0xFFFFFF);
		*/
		//? } else {
		graphics.drawString(font, font.plainSubstrByWidth(label, width), left, empty ? top + 5 : top, 0xFFFFFF);
		//? }
		if (!empty) {
			final String pair = code.line().isEmpty() ? code.number() : code.line() + "-" + code.number();
			final String summary = code.conflict()
					//? if <1.19 {
					/*
					? new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_code_override", pair, code.line()).getString()
					: new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_code_preview", pair).getString();
					*/
					//? } else {
					? Component.translatable("gui.hibarirail.station_code_override", pair, code.line()).getString()
					: Component.translatable("gui.hibarirail.station_code_preview", pair).getString();
					//? }
			final String compact = (code.conflict() ? "! " : "") + pair;
			final String preview = font.width(summary) <= width ? summary : compact;
			//? if <1.19 {
			/*
			font.draw(graphics, font.width(preview) <= width ? preview
			*/
			//? } else if 1.19.4 {
			/*
			net.minecraft.client.gui.GuiComponent.drawString(graphics, font, font.width(preview) <= width ? preview
			*/
			//? } else {
			graphics.drawString(font, font.width(preview) <= width ? preview
			//? }
					: font.plainSubstrByWidth(preview, width - font.width("…")) + "…",
					left, top + 10, code.conflict() ? 0xFFBB55 : 0x88DDFF);
		}
		//? if <1.19 {
		/*
		if (mouseX >= left && mouseX < field.x && mouseY >= top && mouseY < top + 20) {
		*/
		//? } else {
		if (mouseX >= left && mouseX < field.getX() && mouseY >= top && mouseY < top + 20) {
		//? }
			final Component hint;
			if (code.conflict()) {
				//? if <1.19 {
				/*
				hint = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_code_conflict", code.prefix(), code.line(), code.number());
				*/
				//? } else {
				hint = Component.translatable("gui.hibarirail.station_code_conflict", code.prefix(), code.line(), code.number());
				//? }
			} else if (empty) {
				//? if <1.19 {
				/*
				hint = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_code_help");
				*/
				//? } else {
				hint = Component.translatable("gui.hibarirail.station_code_help");
				//? }
			} else {
				//? if <1.19 {
				/*
				hint = new net.minecraft.network.chat.TranslatableComponent("gui.hibarirail.station_code_details",
				*/
				//? } else {
				hint = Component.translatable("gui.hibarirail.station_code_details",
				//? }
						code.line().isEmpty() ? "—" : code.line(), code.number());
			}
			//? if <1.19 {
			/*
			if (net.minecraft.client.Minecraft.getInstance().screen != null) net.minecraft.client.Minecraft.getInstance().screen.renderTooltip(graphics, font.split(hint, 140), mouseX, mouseY);
			*/
			//? } else if 1.19.4 {
			/*
			net.minecraft.client.Minecraft.getInstance().screen.renderTooltip(graphics, font.split(hint, 140), mouseX, mouseY);
			*/
			//? } else {
			graphics.renderTooltip(font, font.split(hint, 140), mouseX, mouseY);
			//? }
		}
	}
}
