package com.kivotosrailway;

/** Source-independent opening state shared by KR's custom platform doors. */
public final class KrDoorOpeningState {
	private final int fullyOpen;
	private boolean redstoneOpen;
	private int openValue;

	public KrDoorOpeningState(int fullyOpen) {
		if (fullyOpen <= 0) throw new IllegalArgumentException("fullyOpen must be positive");
		this.fullyOpen = fullyOpen;
	}

	/** A train integration supplies its desired opening value through this path. */
	public int acceptExternalOpen(int value) {
		return accept(new KrDoorOpenCommand(value));
	}

	public int accept(KrDoorOpenCommand command) {
		final int value = command.value();
		openValue = redstoneOpen ? fullyOpen : Math.max(0, Math.min(fullyOpen, value));
		return openValue;
	}

	/** Redstone holds the door fully open; losing power closes it until an external update arrives. */
	public boolean setRedstoneOpen(boolean powered) {
		if (redstoneOpen == powered) return false;
		redstoneOpen = powered;
		openValue = powered ? fullyOpen : 0;
		return true;
	}

	public void restore(boolean powered, int savedOpenValue) {
		redstoneOpen = powered;
		openValue = Math.max(0, Math.min(fullyOpen, savedOpenValue));
	}

	public boolean isRedstoneOpen() {
		return redstoneOpen;
	}

	public int getOpenValue() {
		return openValue;
	}
}
