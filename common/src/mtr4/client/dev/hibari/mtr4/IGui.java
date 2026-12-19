package dev.hibari.mtr4;

public interface IGui extends org.mtr.mod.data.IGui {
	int MAX_LIGHT_GLOWING = 0xF000F0;
	static boolean isCjk(String text) { return org.mtr.mod.data.IGui.isCjk(text); }
}
