package dev.hibari.door.waist;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import dev.hibari.station.LinePowerSupply;

import java.util.Objects;

/** Shared waist artwork and pair identity; geometry is authored in Blockbench resources. */
public final class GuangzhouDoorWaist {

	/** Reserved display modes. Their meaning and switching UI have not been assigned yet. */
	public enum Mode { MODE_1, MODE_2 }

	public enum Artwork {
		GAP("door_gap"), EQUIPMENT_LIVE("door_equipment_live"), RAIL_LIVE("door_rail_live");

		private final String texturePath;
		Artwork(String name) { texturePath = "textures/psd/guangzhou_2017/waist/" + name + ".png"; }
		public String texturePath() { return texturePath; }
	}

	/** One selection belongs to the whole door pair, never independently to a leaf. */
	public record Style(Mode mode, Artwork artwork) {
		public Style { Objects.requireNonNull(mode); Objects.requireNonNull(artwork); }
	}

	/** Both modes have independent content; switching mode never splits a door pair. */
	public record ModeContents(Artwork mode1, Artwork mode2) {
		public ModeContents {
			Objects.requireNonNull(mode1, "mode1");
			Objects.requireNonNull(mode2, "mode2");
			if (mode1 == mode2) throw new IllegalArgumentException("Waist modes must use different artwork");
		}

		public Style styleFor(Mode mode) {
			return new Style(Objects.requireNonNull(mode, "mode"), switch (mode) {
				case MODE_1 -> mode1;
				case MODE_2 -> mode2;
			});
		}
	}

	public static final Mode DEFAULT_MODE = Mode.MODE_1;
	// Mode 2's existing artwork is a placeholder, only used when explicitly selected.
	public static final ModeContents DEFAULT_CONTENTS = new ModeContents(Artwork.GAP, Artwork.EQUIPMENT_LIVE);
	public static final Style DEFAULT_STYLE = DEFAULT_CONTENTS.styleFor(DEFAULT_MODE);
	/** The index is one-based; zero means the server has not confirmed a complete row yet. */
	public record Selection(long platformId, LinePowerSupply supply, int index, long layoutVersion) {
		public Selection {
			Objects.requireNonNull(supply);
			if (index < 0 || layoutVersion < 0) throw new IllegalArgumentException("Invalid waist layout");
		}
		public Style style() {
			if (supply != LinePowerSupply.THIRD_RAIL) return DEFAULT_STYLE;
			return index > 0 && index % 2 == 0 ? new Style(Mode.MODE_2, Artwork.RAIL_LIVE)
					: new Style(Mode.MODE_1, Artwork.EQUIPMENT_LIVE);
		}
	}
	public static final Selection DEFAULT_SELECTION = new Selection(0, LinePowerSupply.DEFAULT, 0, 0);
	private GuangzhouDoorWaist() { }

	public static String geometryPath(boolean right) {
		return "psd/guangzhou_2017/waist/door_leaf_" + (right ? "right" : "left") + ".json";
	}

	public static BlockPos groupAnchor(BlockPos lower, Direction facing, boolean right) {
		return (right ? lower.relative(facing.getCounterClockWise()) : lower).immutable();
	}
}
