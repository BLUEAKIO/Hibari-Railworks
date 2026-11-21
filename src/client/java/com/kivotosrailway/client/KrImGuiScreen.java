package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayMod;
import imgui.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Minecraft screen lifecycle and input bridge shared by KR's ImGui pages. */
abstract class KrImGuiScreen extends Screen {
	KrImGuiScreen(Component title) {
		super(title);
	}

	static void open(Minecraft client, KrImGuiScreen screen) {
		try {
			KrImGuiProbeScreen.BACKEND.initialize(client.getWindow().getWindow());
			client.setScreen(screen);
		} catch (RuntimeException | LinkageError error) {
			KivotosRailwayMod.LOGGER.error("Could not open the KR ImGui console", error);
			if (client.player != null) client.player.displayClientMessage(Component.translatable(
					error instanceof KrImGuiProbeScreen.FontLoadException
							? "gui.hibarirail.imgui_font_failed" : "gui.hibarirail.imgui_console_failed"), false);
			client.setScreen(null);
		}
	}

	@Override
	public final void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		renderBackground(graphics);
		graphics.flush();
		try {
			KrImGuiProbeScreen.BACKEND.beginFrame();
			renderImGui();
			KrImGuiProbeScreen.BACKEND.endFrame();
		} catch (RuntimeException | LinkageError error) {
			KivotosRailwayMod.LOGGER.error("KR ImGui console render failed", error);
			KrImGuiProbeScreen.BACKEND.shutdown();
			if (minecraft.player != null) minecraft.player.displayClientMessage(
					Component.translatable("gui.hibarirail.imgui_console_failed"), false);
			minecraft.setScreen(null);
		}
	}

	protected abstract void renderImGui();

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		KrImGuiProbeScreen.BACKEND.mouseButton(button, GLFW.GLFW_PRESS);
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		KrImGuiProbeScreen.BACKEND.mouseButton(button, GLFW.GLFW_RELEASE);
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		KrImGuiProbeScreen.BACKEND.scroll(amount);
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			onClose();
			return true;
		}
		KrImGuiProbeScreen.BACKEND.key(keyCode, scanCode, GLFW.GLFW_PRESS, modifiers);
		return true;
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		KrImGuiProbeScreen.BACKEND.key(keyCode, scanCode, GLFW.GLFW_RELEASE, modifiers);
		return true;
	}

	@Override
	public boolean charTyped(char codePoint, int modifiers) {
		KrImGuiProbeScreen.BACKEND.character(codePoint);
		return true;
	}

	@Override
	public void removed() {
		KrImGuiProbeScreen.BACKEND.clearInput();
	}
}
