package dev.hibari.door;

/** A platform-door entity whose opening state can be held by a redstone input. */
public interface RedstoneControllableDoor {
	/** Called directly by YMTR or via the block ticker on MTR 3.2.2. */
	void redstoneTick();
	void setRedstoneOpen(boolean powered);
}
