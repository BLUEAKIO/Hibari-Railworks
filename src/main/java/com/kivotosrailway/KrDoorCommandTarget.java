package com.kivotosrailway;

/** Server-side KR door command boundary; callers must validate door locks and position. */
public interface KrDoorCommandTarget extends RedstoneControllableDoor {
	/** Submit an already translated KR command from any train-system adapter. */
	void submit(KrDoorOpenCommand command);

	/** Submit an opening value in the door's existing 0..fully-open units. */
	default void setExternalOpen(int open) {
		submit(new KrDoorOpenCommand(open));
	}

	/** Value selected by KR's priority rules, before the host door entity applies it. */
	int getCommandedOpen();
}
