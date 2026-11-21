package com.kivotosrailway;

/** A platform-door entity whose opening state can be held by a redstone input. */
public interface RedstoneControllableDoor {
	void setRedstoneOpen(boolean powered);
}
