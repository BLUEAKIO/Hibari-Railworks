package com.kivotosrailway.client;

import com.kivotosrailway.KivotosRailwayMod;
import imgui.ImGui;
import imgui.ImFontAtlas;
import imgui.ImGuiIO;
import imgui.flag.ImGuiCond;
import imgui.gl3.ImGuiImplGl3;
import imgui.glfw.ImGuiImplGlfw;
import imgui.internal.ImGuiContext;
import imgui.type.ImString;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.io.InputStream;

/** Development-only ImGui smoke test. The player-facing KR console stays a Minecraft Screen. */
final class KrImGuiProbeScreen extends Screen {
	static final Backend BACKEND = new Backend();
	static final class FontLoadException extends IllegalStateException {
		FontLoadException() { super("No usable CJK font for KR ImGui"); }
	}
	private final ImString input = new ImString(128);

	private KrImGuiProbeScreen() {
		super(Component.translatable("gui.hibarirail.imgui_probe"));
	}

	static void open(Minecraft client) {
		try {
			BACKEND.initialize(client.getWindow().getWindow());
			client.setScreen(new KrImGuiProbeScreen());
		} catch (RuntimeException | LinkageError error) {
			KivotosRailwayMod.LOGGER.error("Could not start the ImGui probe", error);
			if (client.player != null) {
				client.player.displayClientMessage(Component.translatable(error instanceof FontLoadException
						? "gui.hibarirail.imgui_font_failed" : "gui.hibarirail.imgui_probe_failed"), false);
			}
		}
	}

	static void shutdown() {
		BACKEND.shutdown();
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		renderBackground(graphics);
		graphics.flush();
		BACKEND.beginFrame();
		boolean close = false;
		try {
			ImGui.setNextWindowSize(440, 210, ImGuiCond.FirstUseEver);
			if (ImGui.begin("KR ImGui probe")) {
				ImGui.text("Fabric 1.20.1 / imgui-java 1.90.0");
				ImGui.text("中文字体测试 / Chinese font test");
				ImGui.inputText("Input / 输入", input);
				ImGui.separator();
				close = ImGui.button("Close / 关闭");
			}
			ImGui.end();
		} finally {
			BACKEND.endFrame();
		}
		if (close) onClose();
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		BACKEND.mouseButton(button, GLFW.GLFW_PRESS);
		return true;
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		BACKEND.mouseButton(button, GLFW.GLFW_RELEASE);
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double amount) {
		BACKEND.scroll(amount);
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			onClose();
			return true;
		}
		BACKEND.key(keyCode, scanCode, GLFW.GLFW_PRESS, modifiers);
		return true;
	}

	@Override
	public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
		BACKEND.key(keyCode, scanCode, GLFW.GLFW_RELEASE, modifiers);
		return true;
	}

	@Override
	public boolean charTyped(char codePoint, int modifiers) {
		BACKEND.character(codePoint);
		return true;
	}

	@Override
	public void removed() {
		BACKEND.clearInput();
	}

	static final class Backend {
		private static final String BUNDLED_FONT = "/assets/hibarirail/font/noto_sans_sc_regular.ttf";
		private static final String[] FONT_PATHS = {
				"C:/Windows/Fonts/simhei.ttf",
				"C:/Windows/Fonts/msyh.ttc",
				"/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
				"/usr/share/fonts/truetype/noto/NotoSansCJK-Regular.ttc",
				"/System/Library/Fonts/PingFang.ttc"
		};

		private ImGuiContext context;
		private ImGuiImplGlfw glfw;
		private ImGuiImplGl3 gl3;
		private long window;
		private boolean focused;

		void initialize(long window) {
			if (context != null) return;
			this.window = window;
			focused = GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) != 0;
			context = ImGui.createContext();
			try {
				ImGuiIO io = ImGui.getIO();
				io.setIniFilename(null);
				// Minecraft does not populate GLFW's legacy key map. Keyboard navigation
				// would assert on the first frame until the backend is fully configured.
				addFont(io);
				glfw = new ImGuiImplGlfw();
				if (!glfw.init(window, false)) throw new IllegalStateException("ImGui GLFW backend failed");
				gl3 = new ImGuiImplGl3();
				withCleanPixelUnpack(() -> {
					if (!gl3.init("#version 150")) throw new IllegalStateException("ImGui GL3 backend failed");
				});
			} catch (RuntimeException | LinkageError error) {
				shutdown();
				throw error;
			}
		}

		private void addFont(ImGuiIO io) {
			final var atlas = io.getFonts();
			final short[] glyphRanges = atlas.getGlyphRangesChineseFull();
			try (InputStream stream = KrImGuiProbeScreen.class.getResourceAsStream(BUNDLED_FONT)) {
				if (stream != null) {
					Path extracted = Files.createTempFile("kr-imgui-font-", ".ttf");
					try {
						Files.copy(stream, extracted, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
						if (tryFont(atlas, glyphRanges, extracted)) return;
					} finally {
						try { Files.deleteIfExists(extracted); }
						catch (IOException error) { KivotosRailwayMod.LOGGER.warn("Could not remove temporary ImGui font", error); }
					}
				}
			} catch (IOException error) {
				KivotosRailwayMod.LOGGER.warn("Could not load bundled ImGui font", error);
			}
			for (String candidate : FONT_PATHS) {
				if (tryFont(atlas, glyphRanges, Path.of(candidate))) return;
			}
			throw new FontLoadException();
		}

		private boolean tryFont(ImFontAtlas atlas, short[] glyphRanges, Path path) {
			if (!Files.isRegularFile(path)) return false;
			try {
				final var font = atlas.addFontFromFileTTF(path.toString(), 18, glyphRanges);
				if (font.isValidPtr() && atlas.build() && font.findGlyphNoFallback('中').isValidPtr()) return true;
				KivotosRailwayMod.LOGGER.warn("ImGui font lacks usable Chinese glyphs: {}", path);
			} catch (RuntimeException error) {
				KivotosRailwayMod.LOGGER.warn("Could not use ImGui font: {}", path, error);
			}
			atlas.clear();
			return false;
		}

		void beginFrame() {
			ImGui.setCurrentContext(context);
			boolean nowFocused = GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) != 0;
			if (nowFocused != focused) {
				glfw.windowFocusCallback(window, nowFocused);
				focused = nowFocused;
			}
			withCleanPixelUnpack(gl3::newFrame);
			glfw.newFrame();
			ImGui.newFrame();
		}

		void endFrame() {
			ImGui.render();
			gl3.renderDrawData(ImGui.getDrawData());
		}

		void mouseButton(int button, int action) {
			ImGui.setCurrentContext(context);
			glfw.mouseButtonCallback(window, button, action, 0);
		}

		void scroll(double amount) {
			ImGui.setCurrentContext(context);
			glfw.scrollCallback(window, 0, amount);
		}

		void key(int keyCode, int scanCode, int action, int modifiers) {
			ImGui.setCurrentContext(context);
			glfw.keyCallback(window, keyCode, scanCode, action, modifiers);
		}

		void character(char codeUnit) {
			ImGui.setCurrentContext(context);
			// Minecraft supplies UTF-16 code units; ImGui combines surrogate pairs.
			ImGui.getIO().addInputCharacterUTF16((short) codeUnit);
		}

		void clearInput() {
			if (context == null) return;
			ImGui.setCurrentContext(context);
			ImGui.getIO().clearInputKeys();
			ImGui.getIO().clearInputMouse();
		}

		void shutdown() {
			if (context == null) return;
			ImGui.setCurrentContext(context);
			if (gl3 != null) gl3.shutdown();
			if (glfw != null) glfw.shutdown();
			ImGui.destroyContext(context);
			context = null;
			glfw = null;
			gl3 = null;
		}

		private void withCleanPixelUnpack(Runnable action) {
			int alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
			int rowLength = GL11.glGetInteger(GL12.GL_UNPACK_ROW_LENGTH);
			int skipRows = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_ROWS);
			int skipPixels = GL11.glGetInteger(GL12.GL_UNPACK_SKIP_PIXELS);
			try {
				GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
				GL11.glPixelStorei(GL12.GL_UNPACK_ROW_LENGTH, 0);
				GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, 0);
				GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, 0);
				action.run();
			} finally {
				GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment);
				GL11.glPixelStorei(GL12.GL_UNPACK_ROW_LENGTH, rowLength);
				GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_ROWS, skipRows);
				GL11.glPixelStorei(GL12.GL_UNPACK_SKIP_PIXELS, skipPixels);
			}
		}
	}
}
