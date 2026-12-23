package dev.hibari.door.lamp;

import dev.hibari.door.settings.DoorSettings;

/** Loader-independent meanings and eligibility. A future palette does not change the train rules. */
public final class DoorLampRules {
	public static final int DETECTION_TICKS = 2;
	public static final int CONFIRM_TICKS = 4;
	public static final int PERIOD_TICKS = 20;
	public static final int ON_TICKS = 10;
	public static final double CLEARANCE = 2;
	public static final double STOP_SPEED = 0.001; // YMTR blocks/tick, not blocks/second
	public static final int APPROACH = 1;
	public static final int PASSING = 2;

	private DoorLampRules() { }

	public enum Eligibility { UNKNOWN, LOCKED, REDSTONE, ELIGIBLE }
	public enum Meaning { OFF, MOVING, OPEN, TRAIN_WARNING }
	public enum Colour { YELLOW, GREEN_RESERVED }
	public enum Mode { OFF, STEADY, FLASH }
	public record Style(Colour colour, Mode mode, int periodTicks, int onTicks) {
		public boolean lit(long gameTime) {
			return mode == Mode.STEADY || mode == Mode.FLASH && Math.floorMod(gameTime, periodTicks) < onTicks;
		}
	}

	public static Eligibility eligibility(boolean complete, boolean locked, boolean redstone) {
		return !complete ? Eligibility.UNKNOWN : locked ? Eligibility.LOCKED :
				redstone ? Eligibility.REDSTONE : Eligibility.ELIGIBLE;
	}

	public static double approachDistance(double blocksPerTick) {
		return Math.max(50, Math.min(200, Math.abs(blocksPerTick) * 20 * 5));
	}

	/** Actual interpolated leaf positions, not YMTR's target-open integer. */
	public static Meaning meaning(Eligibility eligibility, int warnings, float first, float second) {
		if (eligibility == Eligibility.ELIGIBLE && warnings != 0) return Meaning.TRAIN_WARNING;
		// YMTR settles at (32 - 0.1) / 32, not 1. Allow only the final animation sliver.
		if (first >= 0.995F && second >= 0.995F) return Meaning.OPEN;
		if (first > 0.001F || second > 0.001F) return Meaning.MOVING;
		return Meaning.OFF;
	}

	/** Only yellow is enabled in the first profile; green has no active mapping. */
	public static Style hoshino(Meaning meaning) {
		return new Style(Colour.YELLOW, switch (meaning) {
			case OFF -> Mode.OFF;
			case OPEN -> Mode.STEADY;
			case MOVING, TRAIN_WARNING -> Mode.FLASH;
		}, PERIOD_TICKS, ON_TICKS);
	}

	public static boolean lit(Meaning meaning, DoorSettings settings, long tick) {
		return meaning == Meaning.TRAIN_WARNING ? settings.rate().lit(tick) : hoshino(meaning).lit(tick);
	}
}
