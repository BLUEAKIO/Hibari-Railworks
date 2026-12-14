package dev.hibari.door.waist;

/** Mirrors the existing Guangzhou end-glass multipart model selection. */
public enum GlassEndWaistShape {
	LEFT("glass_end_left"), RIGHT("glass_end_right"), STRAIGHT("glass_end_straight");

	private final String resource;

	GlassEndWaistShape(String name) {
		resource = "psd/guangzhou_2017/waist/" + name + ".json";
	}

	public String resource() { return resource; }

	public static GlassEndWaistShape select(boolean leftAir, boolean rightAir) {
		return leftAir == rightAir ? STRAIGHT : leftAir ? LEFT : RIGHT;
	}
}
